package io.github.trysac.spring_ai_guardrails_starter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Flux;

/** Starts a Spring Boot application that has only this starter and a fake model. */
class StarterTest {

  /** Answers what it is told and remembers what it received. */
  static final class FakeModel implements org.springframework.ai.chat.model.ChatModel {
    private final List<Prompt> prompts = new CopyOnWriteArrayList<>();
    private final List<String> pieces;

    FakeModel(String... pieces) {
      this.pieces = List.of(pieces);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
      prompts.add(prompt);
      return answer(String.join("", pieces));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
      prompts.add(prompt);
      return Flux.fromIterable(pieces).map(FakeModel::answer);
    }

    private static ChatResponse answer(String text) {
      return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    String received() {
      return prompts.getLast().getUserMessages().stream().map(Message::getText).toList().toString();
    }
  }

  @Configuration(proxyBeanMethods = false)
  @EnableAutoConfiguration
  static class App {
    @Bean
    FakeModel model() {
      return new FakeModel("0123", "456789");
    }

    @Bean
    SimpleMeterRegistry meters() {
      return new SimpleMeterRegistry();
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class OwnGuardrail {
    @Bean
    Advisor greeting() {
      return (request, chain) -> request.userText().equals("hello") ? "hi" : chain.next(request);
    }
  }

  private static ConfigurableApplicationContext start(String... properties) {
    return builder(App.class).properties(properties).run();
  }

  private static SpringApplicationBuilder builder(Class<?>... sources) {
    return new SpringApplicationBuilder(sources)
        .web(WebApplicationType.NONE)
        .logStartupInfo(false)
        .bannerMode(org.springframework.boot.Banner.Mode.OFF);
  }

  private static ChatClient client(ConfigurableApplicationContext context) {
    return context.getBean(ChatClient.Builder.class).build();
  }

  @Test
  void redactsWhatReachesTheModelWithNoConfiguration() {
    try (var context = start()) {
      client(context)
          .prompt()
          .system("Be brief")
          .user("Write to ada@example.test")
          .call()
          .content();
      FakeModel model = context.getBean(FakeModel.class);
      assertThat(model.received()).isEqualTo("[Write to [REDACTED]]");
      assertThat(model.prompts.getLast().getSystemMessage().getText()).isEqualTo("Be brief");
    }
  }

  @Test
  void checksEveryUserMessageOfTheHistory() {
    try (var context = start("guardrails.blocked-topics.topics=weapons,drugs")) {
      ChatClient client = client(context);
      List<Message> history =
          List.of(
              new UserMessage("I am ada@example.test"),
              new AssistantMessage("Hello"),
              new UserMessage("Call 555-123-4567"));
      client.prompt().messages(history).call().content();
      assertThat(context.getBean(FakeModel.class).received())
          .isEqualTo("[I am [REDACTED], Call [REDACTED]]");
      assertThatThrownBy(
              () ->
                  client
                      .prompt()
                      .messages(new UserMessage("Weapons"), new UserMessage("Go on"))
                      .call()
                      .content())
          .isInstanceOfSatisfying(
              GuardrailException.class, e -> assertThat(e.getCode()).isEqualTo("blocked_topic"));
      assertThat(context.getBean(FakeModel.class).prompts).hasSize(1);
      assertThat(
              context
                  .getBean(SimpleMeterRegistry.class)
                  .get("guardrails.violations")
                  .tags("guardrail", "blocked-topics", "code", "blocked_topic")
                  .counter()
                  .count())
          .isEqualTo(1.0);
    }
  }

  /** Stands where the chat memory goes, to see what a memory would store. */
  private record Recorder(List<String> seen) implements CallAdvisor {
    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
      seen.add(request.prompt().getUserMessage().getText());
      return chain.nextCall(request);
    }

    @Override
    public String getName() {
      return "recorder";
    }

    @Override
    public int getOrder() {
      return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER;
    }
  }

  @Test
  void anAdvisorInTheMemoryPositionSeesTheRedactedText() {
    try (var context = start()) {
      Recorder recorder = new Recorder(new CopyOnWriteArrayList<>());
      client(context).prompt().user("I am ada@example.test").advisors(recorder).call().content();
      assertThat(recorder.seen()).containsExactly("I am [REDACTED]");
    }
  }

  @Test
  void aStreamHasTheSameLimitsAsACall() {
    try (var context =
        start(
            "guardrails.length.max-output-chars=6",
            "guardrails.budget.enabled=true",
            "guardrails.budget.budget-tokens=8")) {
      ChatClient client = client(context);
      assertThat(client.prompt().user("ada@example.test").call().content()).isEqualTo("012345");
      // Spring AI does not let the same stream be subscribed twice, so each call builds its own.
      Supplier<Flux<String>> stream =
          () ->
              client
                  .prompt()
                  .user("ada@example.test")
                  .advisors(advisor -> advisor.param(GuardrailsChatAdvisor.USER_ID, "ada"))
                  .stream()
                  .content();
      assertThat(String.join("", stream.get().collectList().block())).isEqualTo("012345");
      assertThat(context.getBean(FakeModel.class).received()).isEqualTo("[[REDACTED]]");
      BudgetStore budgets = context.getBean(BudgetStore.class);
      assertThat(budgets.used("ada")).isEqualTo(budgets.used("anonymous")).isEqualTo(6);
      assertThatThrownBy(() -> stream.get().collectList().block())
          .isInstanceOfSatisfying(
              GuardrailException.class, e -> assertThat(e.getCode()).isEqualTo("budget_exceeded"));
    }
  }

  @Test
  void aGuardrailOfTheApplicationCanAnswerByItself() {
    try (var context = builder(App.class, OwnGuardrail.class).run()) {
      ChatClient client = client(context);
      assertThat(client.prompt().user("hello").call().content()).isEqualTo("hi");
      assertThat(client.prompt().user("hello").stream().content().collectList().block())
          .containsExactly("hi");
      assertThat(context.getBean(FakeModel.class).prompts).isEmpty();
    }
  }

  @Test
  void canBeTurnedOff() {
    try (var context = start("guardrails.enabled=false")) {
      assertThat(context.getBeansOfType(GuardrailsChatAdvisor.class)).isEmpty();
      client(context).prompt().user("ada@example.test").call().content();
      assertThat(context.getBean(FakeModel.class).received()).isEqualTo("[ada@example.test]");
    }
  }

  @Test
  void aWrongValueStopsTheStart() {
    SpringApplication application = builder(App.class).application();
    assertThatThrownBy(() -> application.run("--guardrails.length.max-input-chars=0"))
        .hasStackTraceContaining("limits must be positive");
  }
}
