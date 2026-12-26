package io.github.trysac.spring_ai_guardrails_starter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of all guardrails: the properties that start with {@code guardrails} in a Spring
 * Boot application, where the token budget is off until it is enabled. Absent sections fall back to
 * the guardrail defaults.
 *
 * @param pii the PII redaction configuration
 * @param length the length limit configuration
 * @param blockedTopics the blocked topics configuration
 * @param budget the per-user token budget configuration
 */
@ConfigurationProperties("guardrails")
public record GuardrailsProperties(
    @NestedConfigurationProperty @DefaultValue PiiRedactionAdvisor.Properties pii,
    @NestedConfigurationProperty @DefaultValue LengthLimitAdvisor.Properties length,
    @NestedConfigurationProperty @DefaultValue BlockedTopicsAdvisor.Properties blockedTopics,
    @NestedConfigurationProperty @DefaultValue TokenBudgetAdvisor.Properties budget) {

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
