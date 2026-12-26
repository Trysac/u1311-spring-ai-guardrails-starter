package io.github.trysac.spring_ai_guardrails_starter;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Guardrail that rejects input above the configured limit and truncates overlong model answers. */
public final class LengthLimitAdvisor implements Advisor {

  /** Stable advisor name. */
  public static final String NAME = "length-limit";

  private final Properties properties;
  private final GuardrailMetrics metrics;

  /**
   * Configuration of the length guardrail.
   *
   * @param enabled whether the guardrail is enabled
   * @param maxInputChars the maximum length of the user text
   * @param maxOutputChars the maximum length of the model answer, longer answers are truncated
   */
  public record Properties(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("8000") int maxInputChars,
      @DefaultValue("4000") int maxOutputChars) {

    /**
     * Returns the default configuration: enabled with 8000 input and 4000 output characters.
     *
     * @return the default configuration
     */
    public static Properties defaults() {
      return new Properties(true, 8000, 4000);
    }

    /** Validates the settings and fills defaults. */
    public Properties {
      if (maxInputChars <= 0 || maxOutputChars <= 0) {
        throw new IllegalArgumentException("limits must be positive");
      }
    }
  }

  /**
   * Creates the advisor with a no-op metrics sink.
   *
   * @param properties the configuration
   * @throws NullPointerException when {@code properties} is null
   */
  public LengthLimitAdvisor(Properties properties) {
    this(properties, GuardrailMetrics.NOOP);
  }

  /**
   * Creates the advisor.
   *
   * @param properties the configuration
   * @param metrics the violation metrics sink
   * @throws NullPointerException when {@code properties} or {@code metrics} is null
   */
  public LengthLimitAdvisor(Properties properties, GuardrailMetrics metrics) {
    this.properties = Objects.requireNonNull(properties, "properties");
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
    if (request.userText().length() > properties.maxInputChars()) {
      metrics.recordViolation(NAME, "input_too_long");
      throw new GuardrailException(
          NAME,
          "input_too_long",
          "input of "
              + request.userText().length()
              + " characters exceeds the maximum of "
              + properties.maxInputChars());
    }
    String output = chain.next(request);
    return truncate(output, properties.maxOutputChars());
  }

  @Override
  public AnswerFilter answerFilter(AdvisedRequest request) {
    AtomicInteger left = new AtomicInteger(properties.maxOutputChars());
    return piece -> {
      String text = truncate(piece, left.get());
      left.set(text.length() < piece.length() ? 0 : left.get() - text.length());
      return text;
    };
  }

  /** Cuts a text without splitting a character that takes two {@code char}s, such as an emoji. */
  private static String truncate(String text, int limit) {
    if (text.length() <= limit) {
      return text;
    }
    boolean splits = limit > 0 && Character.isHighSurrogate(text.charAt(limit - 1));
    return text.substring(0, splits ? limit - 1 : limit);
  }
}
