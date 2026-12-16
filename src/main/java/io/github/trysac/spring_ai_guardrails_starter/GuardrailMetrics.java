package io.github.trysac.spring_ai_guardrails_starter;

/**
 * Sink for guardrail violation metrics. Every guardrail violation produces a metric and a typed
 * {@link GuardrailException}; implementations decide where the metric goes.
 */
@FunctionalInterface
public interface GuardrailMetrics {

  /** A metrics sink that records nothing. */
  GuardrailMetrics NOOP = (guardrail, code) -> {};

  /**
   * Records a violation.
   *
   * @param guardrail the guardrail name, e.g. "length-limit"
   * @param code the machine-readable violation code, e.g. "input_too_long"
   */
  void recordViolation(String guardrail, String code);
}
