package io.github.trysac.spring_ai_guardrails_starter;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientBuilderCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Adds the configured guardrails to the {@code ChatClient.Builder} that Spring AI configures. A
 * disabled guardrail adds nothing. They are applied in the order PII redaction, length limit,
 * blocked topics, the {@link Advisor} beans of the application, token budget.
 *
 * <p>Every bean gives way to one of the same type declared by the application. {@code
 * guardrails.enabled=false} turns everything off.
 */
@AutoConfiguration(
    beforeName =
        "org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration")
@ConditionalOnClass(ChatClient.class)
@ConditionalOnBooleanProperty(name = "guardrails.enabled", matchIfMissing = true)
@EnableConfigurationProperties(GuardrailsProperties.class)
public class GuardrailsAutoConfiguration {

  /** Created by Spring. */
  public GuardrailsAutoConfiguration() {}

  /**
   * Keeps the budgets in memory.
   *
   * @param properties the guardrail configuration
   * @return the store
   */
  @Bean
  @ConditionalOnMissingBean
  public BudgetStore guardrailsBudgetStore(GuardrailsProperties properties) {
    return new InMemoryBudgetStore(
        InMemoryBudgetStore.DEFAULT_MAX_ENTRIES, properties.budget().period(), Clock.systemUTC());
  }

  /**
   * Takes the user from the advisor parameter {@link GuardrailsChatAdvisor#USER_ID}.
   *
   * @return the resolver
   */
  @Bean
  @ConditionalOnMissingBean
  public UserIdResolver guardrailsUserIdResolver() {
    return context -> Objects.toString(context.get(GuardrailsChatAdvisor.USER_ID), null);
  }

  /**
   * Creates the advisor that runs the guardrails.
   *
   * @param properties the guardrail configuration
   * @param budgetStore the per-user budget storage
   * @param metrics the violation metrics sink
   * @param userIds tells the user of each request
   * @param custom the guardrails of the application
   * @return the advisor
   */
  @Bean
  @ConditionalOnMissingBean
  public GuardrailsChatAdvisor guardrailsChatAdvisor(
      GuardrailsProperties properties,
      BudgetStore budgetStore,
      ObjectProvider<GuardrailMetrics> metrics,
      UserIdResolver userIds,
      ObjectProvider<Advisor> custom) {
    List<Advisor> guardrails =
        new ArrayList<>(
            createAdvisors(
                properties, budgetStore, metrics.getIfAvailable(() -> GuardrailMetrics.NOOP)));
    int beforeBudget = properties.budget().enabled() ? guardrails.size() - 1 : guardrails.size();
    guardrails.addAll(beforeBudget, custom.orderedStream().toList());
    return new GuardrailsChatAdvisor(guardrails, userIds);
  }

  /**
   * Adds the advisor to every client built with the {@code ChatClient.Builder} of Spring AI.
   *
   * @param advisor the advisor that runs the guardrails
   * @return the customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "guardrailsChatClientCustomizer")
  public ChatClientBuilderCustomizer guardrailsChatClientCustomizer(GuardrailsChatAdvisor advisor) {
    return builder -> builder.defaultAdvisors(advisor);
  }

  /** Counts the violations when Micrometer is present. */
  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(MeterRegistry.class)
  static class MicrometerConfiguration {

    /** Name of the counter, with the tags {@code guardrail} and {@code code}. */
    static final String COUNTER = "guardrails.violations";

    @Bean
    @ConditionalOnMissingBean
    GuardrailMetrics guardrailMetrics(ObjectProvider<MeterRegistry> registry) {
      return (guardrail, code) ->
          registry.ifAvailable(
              meters -> meters.counter(COUNTER, "guardrail", guardrail, "code", code).increment());
    }
  }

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
