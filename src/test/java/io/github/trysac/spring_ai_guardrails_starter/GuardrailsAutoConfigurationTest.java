package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the auto-configuration and the aggregate properties. */
class GuardrailsAutoConfigurationTest {

  @Test
  void enablesEveryGuardrailByDefault() {
    List<String> names =
        GuardrailsAutoConfiguration.createAdvisors(GuardrailsProperties.defaults()).stream()
            .map(Advisor::getName)
            .toList();
    assertEquals(List.of("pii-redaction", "length-limit", "blocked-topics", "token-budget"), names);
  }

  @Test
  void disabledGuardrailsAddNoAdvisor() {
    GuardrailsProperties none =
        new GuardrailsProperties(
            new PiiRedactionAdvisor.Properties(false, true, true, true, "[REDACTED]"),
            new LengthLimitAdvisor.Properties(false, 8000, 4000),
            new BlockedTopicsAdvisor.Properties(false, List.of()),
            new TokenBudgetAdvisor.Properties(false, 10_000L));
    assertTrue(GuardrailsAutoConfiguration.createAdvisors(none).isEmpty());

    GuardrailsProperties withoutPii =
        new GuardrailsProperties(
            new PiiRedactionAdvisor.Properties(false, true, true, true, "[REDACTED]"),
            LengthLimitAdvisor.Properties.defaults(),
            BlockedTopicsAdvisor.Properties.defaults(),
            TokenBudgetAdvisor.Properties.defaults());
    assertFalse(
        GuardrailsAutoConfiguration.createAdvisors(withoutPii).stream()
            .anyMatch(advisor -> advisor.getName().equals("pii-redaction")));
  }

  @Test
  void substitutesDefaultsForAbsentSections() {
    GuardrailsProperties properties = new GuardrailsProperties(null, null, null, null);
    assertTrue(properties.pii().enabled());
    assertTrue(properties.length().enabled());
    assertTrue(properties.blockedTopics().enabled());
    assertTrue(properties.budget().enabled());
    assertEquals(4, GuardrailsAutoConfiguration.createAdvisors(properties).size());
  }

  @Test
  void rejectsNullArguments() {
    GuardrailsProperties properties = GuardrailsProperties.defaults();
    assertThrows(
        NullPointerException.class, () -> GuardrailsAutoConfiguration.createAdvisors(null));
    assertThrows(
        NullPointerException.class,
        () -> GuardrailsAutoConfiguration.createAdvisors(properties, null, GuardrailMetrics.NOOP));
    assertThrows(
        NullPointerException.class,
        () ->
            GuardrailsAutoConfiguration.createAdvisors(
                properties, new InMemoryBudgetStore(), null));
  }
}
