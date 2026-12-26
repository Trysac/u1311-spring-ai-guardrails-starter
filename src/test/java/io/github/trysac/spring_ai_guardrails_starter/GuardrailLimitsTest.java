package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GuardrailLimitsTest {

  /** A clock moved by hand. */
  private static final class ManualClock extends Clock {
    private Instant now = Instant.EPOCH;

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @Test
  void aBudgetStartsAgainWhenItsPeriodEnds() {
    ManualClock clock = new ManualClock();
    InMemoryBudgetStore store = new InMemoryBudgetStore(10, Duration.ofDays(1), clock);
    assertTrue(store.tryAdd("ada", 10, 10));
    clock.now = clock.now.plus(Duration.ofHours(23));
    assertFalse(store.tryAdd("ada", 1, 10));
    clock.now = clock.now.plus(Duration.ofHours(1));
    assertEquals(0, store.used("ada"));
    assertTrue(store.tryAdd("ada", 1, 10));
    assertEquals(1, store.used("ada"));
  }

  @Test
  void aNegativePeriodIsRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new InMemoryBudgetStore(10, Duration.ofSeconds(-1), Clock.systemUTC()));
  }

  @Test
  void simultaneousRequestsCannotSpendTheSameTokens() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    GuardedChatClient client =
        new GuardedChatClient(
            prompt -> "",
            List.of(new TokenBudgetAdvisor(new TokenBudgetAdvisor.Properties(true, 100), store)));
    try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
      IntStream.range(0, 1000).forEach(i -> threads.execute(() -> attempt(client)));
    }
    assertEquals(100, store.used("ada"));
  }

  private static void attempt(GuardedChatClient client) {
    try {
      client.call("four", "ada");
    } catch (GuardrailException expected) {
      assertEquals("budget_exceeded", expected.getCode());
    }
  }

  @Test
  void truncationNeverSplitsAnEmoji() {
    LengthLimitAdvisor limit =
        new LengthLimitAdvisor(new LengthLimitAdvisor.Properties(true, 10, 3));
    AdvisedRequest request = AdvisedRequest.of("hi");
    assertEquals("ab", limit.advise(request, next -> "ab\uD83D\uDE00c"));
    AnswerFilter filter = limit.answerFilter(request);
    assertEquals("ab", filter.next("ab"));
    assertEquals("", filter.next("\uD83D\uDE00"));
    assertEquals("", filter.next("c"));
  }

  @Test
  void theReplacementIsTakenLiterally() {
    PiiRedactionAdvisor advisor =
        new PiiRedactionAdvisor(new PiiRedactionAdvisor.Properties(true, true, true, true, "$1"));
    assertEquals(
        "$1", advisor.advise(AdvisedRequest.of("ada@example.test"), AdvisedRequest::userText));
  }
}
