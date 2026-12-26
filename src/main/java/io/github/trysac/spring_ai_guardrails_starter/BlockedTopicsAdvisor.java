package io.github.trysac.spring_ai_guardrails_starter;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Guardrail that rejects requests mentioning a blocked topic. Topics are matched case-insensitively
 * as substrings of the user text.
 */
public final class BlockedTopicsAdvisor implements Advisor {

  /** Stable advisor name. */
  public static final String NAME = "blocked-topics";

  /** Maximum number of blocked topics. */
  public static final int MAX_TOPICS = 1000;

  private final List<String> loweredTopics;
  private final GuardrailMetrics metrics;

  /**
   * Configuration of the blocked-topics guardrail.
   *
   * @param enabled whether the guardrail is enabled
   * @param topics the blocked topics, matched case-insensitively as substrings
   */
  public record Properties(
      @DefaultValue("true") boolean enabled, @DefaultValue List<String> topics) {

    /**
     * Returns the default configuration: enabled with no blocked topics.
     *
     * @return the default configuration
     */
    public static Properties defaults() {
      return new Properties(true, List.of());
    }

    /** Validates the settings and fills defaults. */
    public Properties {
      Objects.requireNonNull(topics, "topics");
      if (topics.size() > MAX_TOPICS) {
        throw new IllegalArgumentException("at most " + MAX_TOPICS + " topics are allowed");
      }
      for (String topic : topics) {
        if (topic == null || topic.isBlank()) {
          throw new IllegalArgumentException("topics must not contain null or blank entries");
        }
      }
      topics = List.copyOf(topics);
    }
  }

  /**
   * Creates the advisor with a no-op metrics sink.
   *
   * @param properties the configuration
   * @throws NullPointerException when {@code properties} is null
   */
  public BlockedTopicsAdvisor(Properties properties) {
    this(properties, GuardrailMetrics.NOOP);
  }

  /**
   * Creates the advisor.
   *
   * @param properties the configuration
   * @param metrics the violation metrics sink
   * @throws NullPointerException when {@code properties} or {@code metrics} is null
   */
  public BlockedTopicsAdvisor(Properties properties, GuardrailMetrics metrics) {
    Objects.requireNonNull(properties, "properties");
    this.metrics = Objects.requireNonNull(metrics, "metrics");
    this.loweredTopics =
        properties.topics().stream().map(topic -> topic.toLowerCase(Locale.ROOT)).toList();
  }

  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String advise(AdvisedRequest request, AdvisorChain chain) {
    Objects.requireNonNull(request, "request");
    Objects.requireNonNull(chain, "chain");
    String haystack = request.userText().toLowerCase(Locale.ROOT);
    for (String topic : loweredTopics) {
      if (haystack.contains(topic)) {
        metrics.recordViolation(NAME, "blocked_topic");
        throw new GuardrailException(
            NAME, "blocked_topic", "input matches the blocked topic of this guardrail");
      }
    }
    return chain.next(request);
  }
}
