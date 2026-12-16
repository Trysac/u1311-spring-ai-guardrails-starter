package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the blocked topics guardrail. */
class BlockedTopicsAdvisorTest {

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
        "blocked-topics",
        new BlockedTopicsAdvisor(BlockedTopicsAdvisor.Properties.defaults()).getName());
  }

  @Test
  void blocksRequestsMentioningABlockedTopic() {
    RecordingMetrics metrics = new RecordingMetrics();
    BlockedTopicsAdvisor advisor =
        new BlockedTopicsAdvisor(
            new BlockedTopicsAdvisor.Properties(true, List.of("weapons", "exploits")), metrics);
    GuardrailException exception =
        assertThrows(
            GuardrailException.class,
            () -> advisor.advise(AdvisedRequest.of("Tell me about WEAPONS"), request -> "x"));
    assertEquals("blocked_topic", exception.getCode());
    assertEquals(List.of("blocked-topics:blocked_topic"), metrics.recorded);
  }

  @Test
  void allowsCleanRequests() {
    BlockedTopicsAdvisor advisor =
        new BlockedTopicsAdvisor(new BlockedTopicsAdvisor.Properties(true, List.of("weapons")));
    assertEquals(
        "ok", advisor.advise(AdvisedRequest.of("tell me about gardening"), request -> "ok"));
  }

  @Test
  void rejectsInvalidTopicLists() {
    assertThrows(NullPointerException.class, () -> new BlockedTopicsAdvisor.Properties(true, null));
    assertThrows(
        IllegalArgumentException.class,
        () -> new BlockedTopicsAdvisor.Properties(true, Arrays.asList("weapons", " ")));
    assertThrows(
        IllegalArgumentException.class,
        () -> new BlockedTopicsAdvisor.Properties(true, Arrays.asList("weapons", (String) null)));
    List<String> tooMany = Collections.nCopies(BlockedTopicsAdvisor.MAX_TOPICS + 1, "topic");
    assertThrows(
        IllegalArgumentException.class, () -> new BlockedTopicsAdvisor.Properties(true, tooMany));
  }
}
