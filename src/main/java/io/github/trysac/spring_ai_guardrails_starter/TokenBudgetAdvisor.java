package io.github.trysac.spring_ai_guardrails_starter;

import java.util.Objects;

/**
 * Guardrail that enforces a per-user token budget. Tokens are estimated as a quarter of the
 * character count, rounded up; the input estimate is checked before the model is called and the
 * combined input and output estimate is recorded afterwards.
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
   */
  public record Properties(boolean enabled, long budgetTokens) {

    /**
     * Returns the default configuration: enabled with a budget of 10 000 tokens per user.
     *
     * @return the default configuration
     */
    public static Properties defaults() {
      return new Properties(true, 10_000L);
    }

    /** Validates the settings and fills defaults. */
    public Properties {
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
    long used = budgetStore.used(request.userId());
    if (used + inputTokens > properties.budgetTokens()) {
      metrics.recordViolation(NAME, "budget_exceeded");
      throw new GuardrailException(
          NAME,
          "budget_exceeded",
          "request would need "
              + (used + inputTokens)
              + " tokens, exceeding the per-user budget of "
              + properties.budgetTokens()
              + " tokens");
    }
    String output = chain.next(request);
    budgetStore.add(request.userId(), inputTokens + estimateTokens(output));
    return output;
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
    return (text.length() + 3L) / 4L;
  }
}
