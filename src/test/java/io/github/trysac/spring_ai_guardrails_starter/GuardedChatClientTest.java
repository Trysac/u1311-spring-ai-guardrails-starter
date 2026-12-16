package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the guarded chat client, using a fake chat model. */
class GuardedChatClientTest {

  @Test
  void runsAdvisorsInOrderAndReachesTheModel() {
    List<String> trace = new ArrayList<>();
    Advisor first =
        (request, chain) -> {
          trace.add("first:" + request.userText());
          return chain.next(request.withUserText(request.userText() + "+a"));
        };
    Advisor second =
        (request, chain) -> {
          trace.add("second:" + request.userText());
          return chain.next(request);
        };
    GuardedChatClient client =
        new GuardedChatClient(prompt -> "model:" + prompt, List.of(first, second));
    assertEquals("model:hi+a", client.call("hi"));
    assertEquals(List.of("first:hi", "second:hi+a"), trace);
  }

  @Test
  void callsTheModelDirectlyWithoutAdvisors() {
    GuardedChatClient client = new GuardedChatClient(prompt -> "answer", List.of());
    assertEquals("answer", client.call("question", "user-7"));
  }

  @Test
  void propagatesTheUserIdToAdvisors() {
    List<String> users = new ArrayList<>();
    Advisor advisor =
        (request, chain) -> {
          users.add(request.userId());
          return chain.next(request);
        };
    GuardedChatClient client = new GuardedChatClient(prompt -> "ok", List.of(advisor));
    client.call("q", "user-42");
    client.call("q", " ");
    assertEquals(List.of("user-42", "anonymous"), users);
  }

  @Test
  void redactsPiiBeforeTheFakeChatModelSeesIt() {
    List<String> modelInputs = new ArrayList<>();
    ChatModel fakeChatModel =
        prompt -> {
          modelInputs.add(prompt);
          return "ok";
        };
    GuardedChatClient client =
        new GuardedChatClient(
            fakeChatModel,
            GuardrailsAutoConfiguration.createAdvisors(GuardrailsProperties.defaults()));
    assertEquals("ok", client.call("reach me at jane@example.com or 555-123-4567"));
    assertEquals("reach me at [REDACTED] or [REDACTED]", modelInputs.get(0));
  }

  @Test
  void exposesAnUnmodifiableAdvisorList() {
    Advisor advisor = (request, chain) -> chain.next(request);
    GuardedChatClient client = new GuardedChatClient(prompt -> "ok", List.of(advisor));
    assertEquals(1, client.advisors().size());
    assertThrows(UnsupportedOperationException.class, () -> client.advisors().add(advisor));
  }

  @Test
  void rejectsInvalidConstruction() {
    Advisor advisor = (request, chain) -> chain.next(request);
    assertThrows(NullPointerException.class, () -> new GuardedChatClient(null, List.of(advisor)));
    assertThrows(NullPointerException.class, () -> new GuardedChatClient(prompt -> "ok", null));
    assertThrows(
        NullPointerException.class,
        () -> new GuardedChatClient(prompt -> "ok", Arrays.asList(advisor, null)));
    List<Advisor> tooMany = Collections.nCopies(GuardedChatClient.MAX_ADVISORS + 1, advisor);
    assertThrows(
        IllegalArgumentException.class, () -> new GuardedChatClient(prompt -> "ok", tooMany));
  }

  @Test
  void rejectsNullRequestsAndNullModelAnswers() {
    GuardedChatClient client = new GuardedChatClient(prompt -> "ok", List.of());
    assertThrows(NullPointerException.class, () -> client.call((AdvisedRequest) null));
    GuardedChatClient broken = new GuardedChatClient(prompt -> null, List.of());
    assertThrows(NullPointerException.class, () -> broken.call("q"));
  }
}
