package io.github.trysac.spring_ai_guardrails_starter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Framework-neutral auto-configuration: builds the advisor list from the properties, adding no
 * advisor for a disabled guardrail. Advisors are applied in the order PII redaction, length limit,
 * blocked topics, token budget.
 */
public final class GuardrailsAutoConfiguration {

  private GuardrailsAutoConfiguration() {}

  /**
   * Creates the enabled advisors with an in-memory budget store and a no-op metrics sink.
   *
   * @param properties the guardrail configuration
   * @return the enabled advisors in application order
   * @throws NullPointerException when {@code properties} is null
   */
  public static List<Advisor> createAdvisors(GuardrailsProperties properties) {
    return createAdvisors(properties, new InMemoryBudgetStore(), GuardrailMetrics.NOOP);
  }

  /**
   * Creates the enabled advisors.
   *
   * @param properties the guardrail configuration
   * @param budgetStore the per-user budget storage used by the token budget guardrail
   * @param metrics the violation metrics sink used by every enabled guardrail
   * @return the enabled advisors in application order, empty when every guardrail is disabled
   * @throws NullPointerException when any argument is null
   */
  public static List<Advisor> createAdvisors(
      GuardrailsProperties properties, BudgetStore budgetStore, GuardrailMetrics metrics) {
    Objects.requireNonNull(properties, "properties");
    Objects.requireNonNull(budgetStore, "budgetStore");
    Objects.requireNonNull(metrics, "metrics");
    List<Advisor> advisors = new ArrayList<>(4);
    if (properties.pii().enabled()) {
      advisors.add(new PiiRedactionAdvisor(properties.pii(), metrics));
    }
    if (properties.length().enabled()) {
      advisors.add(new LengthLimitAdvisor(properties.length(), metrics));
    }
    if (properties.blockedTopics().enabled()) {
      advisors.add(new BlockedTopicsAdvisor(properties.blockedTopics(), metrics));
    }
    if (properties.budget().enabled()) {
      advisors.add(new TokenBudgetAdvisor(properties.budget(), budgetStore, metrics));
    }
    return List.copyOf(advisors);
  }
}
