package io.github.trysac.spring_ai_guardrails_starter;

/**
 * Aggregate configuration of all guardrails, mirroring an application-properties block. Absent
 * sections fall back to the guardrail defaults.
 *
 * @param pii the PII redaction configuration
 * @param length the length limit configuration
 * @param blockedTopics the blocked topics configuration
 * @param budget the per-user token budget configuration
 */
public record GuardrailsProperties(
    PiiRedactionAdvisor.Properties pii,
    LengthLimitAdvisor.Properties length,
    BlockedTopicsAdvisor.Properties blockedTopics,
    TokenBudgetAdvisor.Properties budget) {

  /**
   * Returns the default configuration with every guardrail enabled.
   *
   * @return the default configuration
   */
  public static GuardrailsProperties defaults() {
    return new GuardrailsProperties(
        PiiRedactionAdvisor.Properties.defaults(),
        LengthLimitAdvisor.Properties.defaults(),
        BlockedTopicsAdvisor.Properties.defaults(),
        TokenBudgetAdvisor.Properties.defaults());
  }

  /** Fills a default for every guardrail that is not configured. */
  public GuardrailsProperties {
    pii = pii == null ? PiiRedactionAdvisor.Properties.defaults() : pii;
    length = length == null ? LengthLimitAdvisor.Properties.defaults() : length;
    blockedTopics =
        blockedTopics == null ? BlockedTopicsAdvisor.Properties.defaults() : blockedTopics;
    budget = budget == null ? TokenBudgetAdvisor.Properties.defaults() : budget;
  }
}
