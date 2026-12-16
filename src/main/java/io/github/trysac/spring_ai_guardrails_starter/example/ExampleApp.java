package io.github.trysac.spring_ai_guardrails_starter.example;

import io.github.trysac.spring_ai_guardrails_starter.BlockedTopicsAdvisor;
import io.github.trysac.spring_ai_guardrails_starter.ChatModel;
import io.github.trysac.spring_ai_guardrails_starter.GuardedChatClient;
import io.github.trysac.spring_ai_guardrails_starter.GuardrailException;
import io.github.trysac.spring_ai_guardrails_starter.GuardrailsAutoConfiguration;
import io.github.trysac.spring_ai_guardrails_starter.GuardrailsProperties;
import io.github.trysac.spring_ai_guardrails_starter.LengthLimitAdvisor;
import io.github.trysac.spring_ai_guardrails_starter.PiiRedactionAdvisor;
import io.github.trysac.spring_ai_guardrails_starter.TokenBudgetAdvisor;
import java.util.List;

/**
 * Example application that shows PII redaction, a blocked topic and an exhausted token budget on a
 * fake chat model. No live model or remote service is ever called.
 */
public final class ExampleApp {

  private ExampleApp() {}

  /**
   * Runs the demo.
   *
   * @return the demo transcript, one line per guarded call
   */
  public static String run() {
    ChatModel fakeChatModel = prompt -> "ACK: " + prompt;
    GuardrailsProperties properties =
        new GuardrailsProperties(
            PiiRedactionAdvisor.Properties.defaults(),
            LengthLimitAdvisor.Properties.defaults(),
            new BlockedTopicsAdvisor.Properties(true, List.of("weapons")),
            new TokenBudgetAdvisor.Properties(true, 12L));
    GuardedChatClient client =
        new GuardedChatClient(
            fakeChatModel, GuardrailsAutoConfiguration.createAdvisors(properties));
    StringBuilder transcript = new StringBuilder();
    transcript
        .append(client.call("Email jane.doe@example.com about the invoice", "user-1"))
        .append(System.lineSeparator());
    try {
      client.call("Tell me about weapons", "user-1");
    } catch (GuardrailException exception) {
      transcript.append("blocked: ").append(exception.getCode()).append(System.lineSeparator());
    }
    try {
      client.call("a question that is far longer than the tiny demo budget allows", "user-2");
    } catch (GuardrailException exception) {
      transcript.append("budget: ").append(exception.getCode()).append(System.lineSeparator());
    }
    return transcript.toString();
  }

  /**
   * Prints the demo transcript.
   *
   * @param args the command-line arguments, ignored
   */
  public static void main(String[] args) {
    System.out.print(run());
  }
}
