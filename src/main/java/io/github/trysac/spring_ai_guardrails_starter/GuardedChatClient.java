package io.github.trysac.spring_ai_guardrails_starter;

import java.util.List;
import java.util.Objects;

/**
 * A chat client that runs every configured guardrail advisor around a chat model. Advisors are
 * applied in the given order; the last advisor finally reaches the model.
 */
public final class GuardedChatClient {

  /** Maximum number of advisors per client, bounding the recursion depth of the chain. */
  public static final int MAX_ADVISORS = 32;

  private final ChatModel model;
  private final List<Advisor> advisors;

  /**
   * Creates a guarded client.
   *
   * @param model the chat model called after every advisor passed the request
   * @param advisors the guardrail advisors, applied in the given order
   * @throws NullPointerException when {@code model} or {@code advisors} is null or an advisor is
   *     null
   * @throws IllegalArgumentException when more than {@link #MAX_ADVISORS} advisors are given
   */
  public GuardedChatClient(ChatModel model, List<Advisor> advisors) {
    this.model = Objects.requireNonNull(model, "model");
    Objects.requireNonNull(advisors, "advisors");
    if (advisors.size() > MAX_ADVISORS) {
      throw new IllegalArgumentException("at most " + MAX_ADVISORS + " advisors are allowed");
    }
    for (Advisor advisor : advisors) {
      Objects.requireNonNull(advisor, "advisors must not contain null");
    }
    this.advisors = List.copyOf(advisors);
  }

  /**
   * Calls the model as the anonymous user.
   *
   * @param userText the user text
   * @return the model answer
   */
  public String call(String userText) {
    return call(AdvisedRequest.of(userText));
  }

  /**
   * Calls the model as the given user.
   *
   * @param userText the user text
   * @param userId the user identifier, normalized when null or blank
   * @return the model answer
   */
  public String call(String userText, String userId) {
    return call(new AdvisedRequest(userText, userId));
  }

  /**
   * Calls the model with the given request.
   *
   * @param request the request
   * @return the model answer
   * @throws NullPointerException when {@code request} is null
   * @throws GuardrailException when a guardrail rejects the request
   */
  public String call(AdvisedRequest request) {
    Objects.requireNonNull(request, "request");
    return advise(0, request);
  }

  /**
   * Returns the advisors of this client.
   *
   * @return an unmodifiable copy of the advisors
   */
  public List<Advisor> advisors() {
    return advisors;
  }

  private String advise(int index, AdvisedRequest request) {
    if (index >= advisors.size()) {
      return Objects.requireNonNull(model.generate(request.userText()), "chat model returned null");
    }
    Advisor advisor = advisors.get(index);
    return advisor.advise(request, next -> advise(index + 1, next));
  }
}
