package io.github.trysac.spring_ai_guardrails_starter;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Guardrail that enforces a per-user token budget. Tokens are estimated as a quarter of the
 * character count, rounded up; the input is recorded before the model is called, so simultaneous
 * requests cannot spend the same tokens, and the output as it arrives.
 */
public final class TokenBudgetAdvisor implements Advisor {

  /** Stable advisor name. */
  public static final String NAME = "token-budget";

  private final Properties properties;
  private final BudgetStore budgetStore;
  private final GuardrailMetrics metrics;

  /**
   * Configuration of the token budget guardrail.
   *
   * @param enabled whether the guardrail is enabled
   * @param budgetTokens the per-user token budget
   * @param period how long the budget lasts, counted from the first request of the user; zero for
   *     ever. The in-memory store applies it
   */
  public record Properties(
      @DefaultValue("false") boolean enabled,
      @DefaultValue("10000") long budgetTokens,
      @DefaultValue("1d") Duration period) {

    /**
     * Creates a budget that lasts for ever.
     *
     * @param enabled whether the guardrail is enabled
     * @param budgetTokens the per-user token budget
     */
    public Properties(boolean enabled, long budgetTokens) {
      this(enabled, budgetTokens, Duration.ZERO);
    }

    /**
     * Returns the default configuration: enabled with a budget of 10 000 tokens per user.
     *
     * @return the default configuration
     */
    public static Properties defaults() {
      return new Properties(true, 10_000L);
    }

    /** Validates the settings and fills defaults. */
    @ConstructorBinding
    public Properties {
      Objects.requireNonNull(period, "period");
      if (budgetTokens <= 0L) {
        throw new IllegalArgumentException("budgetTokens must be positive");
      }
    }
  }

  /**
   * Creates the advisor with a no-op metrics sink.
   *
   * @param properties the configuration
   * @param budgetStore the per-user budget storage
   * @throws NullPointerException when {@code properties} or {@code budgetStore} is null
   */
  public TokenBudgetAdvisor(Properties properties, BudgetStore budgetStore) {
    this(properties, budgetStore, GuardrailMetrics.NOOP);
  }

  /**
   * Creates the advisor.
   *
   * @param properties the configuration
   * @param budgetStore the per-user budget storage
   * @param metrics the violation metrics sink
   * @throws NullPointerException when any argument is null
   */
  public TokenBudgetAdvisor(
      Properties properties, BudgetStore budgetStore, GuardrailMetrics metrics) {
    this.properties = Objects.requireNonNull(properties, "properties");
    this.budgetStore = Objects.requireNonNull(budgetStore, "budgetStore");
    this.metrics = Objects.requireNonNull(metrics, "metrics");
  }

  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String advise(AdvisedRequest request, AdvisorChain chain) {
    Objects.requireNonNull(request, "request");
    Objects.requireNonNull(chain, "chain");
    long inputTokens = estimateTokens(request.userText());
    if (!budgetStore.tryAdd(request.userId(), inputTokens, properties.budgetTokens())) {
      metrics.recordViolation(NAME, "budget_exceeded");
      throw new GuardrailException(
          NAME,
          "budget_exceeded",
          "request would need "
              + (budgetStore.used(request.userId()) + inputTokens)
              + " tokens, exceeding the per-user budget of "
              + properties.budgetTokens()
              + " tokens");
    }
    String output = chain.next(request);
    budgetStore.add(request.userId(), estimateTokens(output));
    return output;
  }

  @Override
  public AnswerFilter answerFilter(AdvisedRequest request) {
    AtomicLong characters = new AtomicLong();
    return piece -> {
      long before = characters.getAndAdd(piece.length());
      budgetStore.add(request.userId(), tokens(before + piece.length()) - tokens(before));
      return piece;
    };
  }

  private static long tokens(long characters) {
    return (characters + 3L) / 4L;
  }

  /**
   * Estimates the tokens of a text as a quarter of its character count, rounded up.
   *
   * @param text the text
   * @return the estimated tokens, never negative
   * @throws NullPointerException when {@code text} is null
   */
  public static long estimateTokens(String text) {
    Objects.requireNonNull(text, "text");
    return tokens(text.length());
  }
}
