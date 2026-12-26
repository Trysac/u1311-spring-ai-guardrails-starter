package io.github.trysac.spring_ai_guardrails_starter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import reactor.core.publisher.Flux;

/**
 * Runs the guardrails inside a Spring AI {@code ChatClient}, for calls and for streams.
 *
 * <p>Every user message of the prompt goes through them, so a history sent by the application is
 * checked too. It runs before the chat memory advisor, which therefore stores the redacted text.
 * What other advisors add later, such as retrieved documents or tool results, is not checked.
 */
public final class GuardrailsChatAdvisor implements CallAdvisor, StreamAdvisor {

  /** Advisor parameter with the identifier of the user. */
  public static final String USER_ID = "guardrails.userId";

  /** Position in the chain: before the chat memory. */
  public static final int ORDER = DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER - 100;

  private final List<Advisor> guardrails;
  private final UserIdResolver userIds;

  /**
   * Creates the advisor.
   *
   * @param guardrails the guardrails, applied in the given order
   * @param userIds tells the user of each request
   * @throws NullPointerException when an argument is null
   */
  public GuardrailsChatAdvisor(List<Advisor> guardrails, UserIdResolver userIds) {
    this.guardrails = List.copyOf(guardrails);
    this.userIds = Objects.requireNonNull(userIds, "userIds");
  }

  @Override
  public String getName() {
    return "guardrails";
  }

  @Override
  public int getOrder() {
    return ORDER;
  }

  @Override
  public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
    Vetted vetted = vetHistory(request);
    AtomicReference<ChatClientResponse> response = new AtomicReference<>();
    String answer =
        run(
            vetted.last(),
            text -> {
              response.set(chain.nextCall(vetted.withLast(text)));
              return textOf(response.get());
            });
    if (response.get() == null) {
      return answeredByGuardrail(request, answer);
    }
    return withText(response.get(), answer);
  }

  @Override
  public Flux<ChatClientResponse> adviseStream(
      ChatClientRequest request, StreamAdvisorChain chain) {
    return Flux.defer(
        () -> {
          Vetted vetted = vetHistory(request);
          AtomicReference<String> accepted = new AtomicReference<>();
          String answer = run(vetted.last(), text -> captured(accepted, text));
          if (accepted.get() == null) {
            return Flux.just(answeredByGuardrail(request, answer));
          }
          AnswerFilter filter = answerFilter(vetted.last());
          return chain
              .nextStream(vetted.withLast(accepted.get()))
              .map(piece -> withText(piece, filter.next(textOf(piece))));
        });
  }

  /**
   * The filters of every guardrail, from the closest to the model to the farthest, as in a call.
   */
  private AnswerFilter answerFilter(AdvisedRequest request) {
    List<AnswerFilter> filters =
        guardrails.reversed().stream().map(guardrail -> guardrail.answerFilter(request)).toList();
    return piece -> {
      String text = piece;
      for (AnswerFilter filter : filters) {
        text = filter.next(text);
      }
      return text;
    };
  }

  private String run(AdvisedRequest request, ChatModel model) {
    return new GuardedChatClient(model, guardrails).call(request);
  }

  private static String captured(AtomicReference<String> target, String text) {
    target.set(text);
    return "";
  }

  /** Passes every user message but the last through the guardrails, without calling the model. */
  private Vetted vetHistory(ChatClientRequest request) {
    String userId = userIds.resolve(request.context());
    List<Message> messages = new ArrayList<>(request.prompt().getInstructions());
    int last = -1;
    for (int i = 0; i < messages.size(); i++) {
      if (messages.get(i) instanceof UserMessage) {
        if (last >= 0) {
          vet(messages, last, userId);
        }
        last = i;
      }
    }
    String text = last < 0 ? "" : textOf(messages.get(last));
    return new Vetted(request, messages, last, new AdvisedRequest(text, userId));
  }

  private void vet(List<Message> messages, int index, String userId) {
    AtomicReference<String> accepted = new AtomicReference<>();
    String answer =
        run(
            new AdvisedRequest(textOf(messages.get(index)), userId),
            text -> captured(accepted, text));
    replaceText(messages, index, accepted.get() == null ? answer : accepted.get());
  }

  private static void replaceText(List<Message> messages, int index, String text) {
    if (messages.get(index) instanceof UserMessage message && !textOf(message).equals(text)) {
      messages.set(index, message.mutate().text(text).build());
    }
  }

  private static String textOf(Message message) {
    return Objects.requireNonNullElse(message.getText(), "");
  }

  private static String textOf(ChatClientResponse response) {
    ChatResponse chat = response.chatResponse();
    return chat == null || chat.getResults().isEmpty()
        ? ""
        : textOf(chat.getResults().getFirst().getOutput());
  }

  private static ChatClientResponse withText(ChatClientResponse response, String text) {
    ChatResponse chat = response.chatResponse();
    if (chat == null || chat.getResults().isEmpty() || textOf(response).equals(text)) {
      return response;
    }
    List<Generation> results = new ArrayList<>(chat.getResults());
    Generation first = results.getFirst();
    results.set(
        0, new Generation(first.getOutput().mutate().content(text).build(), first.getMetadata()));
    return response
        .mutate()
        .chatResponse(ChatResponse.builder().from(chat).generations(results).build())
        .build();
  }

  private static ChatClientResponse answeredByGuardrail(ChatClientRequest request, String text) {
    ChatResponse chat = new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    return new ChatClientResponse(chat, request.context());
  }

  /** A request whose earlier messages have been checked, waiting for the last one. */
  private record Vetted(
      ChatClientRequest request, List<Message> messages, int index, AdvisedRequest last) {

    ChatClientRequest withLast(String text) {
      if (index >= 0) {
        replaceText(messages, index, text);
      }
      return request
          .mutate()
          .prompt(request.prompt().mutate().messages(List.copyOf(messages)).build())
          .build();
    }
  }
}
