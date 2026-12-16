package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the per-user token budget guardrail. */
class TokenBudgetAdvisorTest {

  private static final class RecordingMetrics implements GuardrailMetrics {
    final List<String> recorded = new ArrayList<>();

    @Override
    public void recordViolation(String guardrail, String code) {
      recorded.add(guardrail + ":" + code);
    }
  }

  @Test
  void exposesItsName() {
    assertEquals(
        "token-budget",
        new TokenBudgetAdvisor(
                new TokenBudgetAdvisor.Properties(true, 100L), new InMemoryBudgetStore())
            .getName());
  }

  @Test
  void allowsRequestsWithinBudgetAndRecordsUsage() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    TokenBudgetAdvisor advisor =
        new TokenBudgetAdvisor(new TokenBudgetAdvisor.Properties(true, 100L), store);
    assertEquals("hi", advisor.advise(new AdvisedRequest("hello", "u1"), request -> "hi"));
    assertEquals(
        TokenBudgetAdvisor.estimateTokens("hello") + TokenBudgetAdvisor.estimateTokens("hi"),
        store.used("u1"));
  }

  @Test
  void rejectsRequestsOverBudget() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    RecordingMetrics metrics = new RecordingMetrics();
    TokenBudgetAdvisor advisor =
        new TokenBudgetAdvisor(new TokenBudgetAdvisor.Properties(true, 1L), store, metrics);
    GuardrailException exception =
        assertThrows(
            GuardrailException.class,
            () -> advisor.advise(new AdvisedRequest("hello", "u1"), request -> "x"));
    assertEquals("budget_exceeded", exception.getCode());
    assertEquals(List.of("token-budget:budget_exceeded"), metrics.recorded);
    assertEquals(0L, store.used("u1"));
  }

  @Test
  void budgetsArePerUser() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    TokenBudgetAdvisor advisor =
        new TokenBudgetAdvisor(new TokenBudgetAdvisor.Properties(true, 4L), store);
    assertEquals("hi", advisor.advise(new AdvisedRequest("hello", "u1"), request -> "hi"));
    assertEquals("hi", advisor.advise(new AdvisedRequest("hello", "u2"), request -> "hi"));
    assertThrows(
        GuardrailException.class,
        () -> advisor.advise(new AdvisedRequest("hello", "u1"), request -> "x"));
  }

  @Test
  void estimatesTokensAsAQuarterRoundedUp() {
    assertEquals(0L, TokenBudgetAdvisor.estimateTokens(""));
    assertEquals(1L, TokenBudgetAdvisor.estimateTokens("abcd"));
    assertEquals(2L, TokenBudgetAdvisor.estimateTokens("abcde"));
    assertThrows(NullPointerException.class, () -> TokenBudgetAdvisor.estimateTokens(null));
  }

  @Test
  void rejectsInvalidArguments() {
    assertThrows(IllegalArgumentException.class, () -> new TokenBudgetAdvisor.Properties(true, 0L));
    assertThrows(
        NullPointerException.class,
        () -> new TokenBudgetAdvisor(new TokenBudgetAdvisor.Properties(true, 1L), null));
    assertThrows(
        NullPointerException.class, () -> new TokenBudgetAdvisor(null, new InMemoryBudgetStore()));
  }
}
