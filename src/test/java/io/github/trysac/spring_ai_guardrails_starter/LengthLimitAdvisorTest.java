package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the length guardrail. */
class LengthLimitAdvisorTest {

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
        "length-limit", new LengthLimitAdvisor(LengthLimitAdvisor.Properties.defaults()).getName());
  }

  @Test
  void rejectsInputAboveTheLimit() {
    RecordingMetrics metrics = new RecordingMetrics();
    LengthLimitAdvisor advisor =
        new LengthLimitAdvisor(new LengthLimitAdvisor.Properties(true, 5, 10), metrics);
    GuardrailException exception =
        assertThrows(
            GuardrailException.class,
            () -> advisor.advise(AdvisedRequest.of("abcdefgh"), request -> "x"));
    assertEquals("input_too_long", exception.getCode());
    assertEquals("length-limit", exception.getGuardrail());
    assertEquals(List.of("length-limit:input_too_long"), metrics.recorded);
  }

  @Test
  void truncatesOutputAboveTheLimit() {
    LengthLimitAdvisor advisor =
        new LengthLimitAdvisor(new LengthLimitAdvisor.Properties(true, 10, 4));
    assertEquals("abcd", advisor.advise(AdvisedRequest.of("hi"), request -> "abcdefgh"));
  }

  @Test
  void passesShortInputAndOutputThrough() {
    LengthLimitAdvisor advisor =
        new LengthLimitAdvisor(new LengthLimitAdvisor.Properties(true, 10, 10));
    assertEquals("fine", advisor.advise(AdvisedRequest.of("hi"), request -> "fine"));
  }

  @Test
  void rejectsNonPositiveLimits() {
    assertThrows(
        IllegalArgumentException.class, () -> new LengthLimitAdvisor.Properties(true, 0, 10));
    assertThrows(
        IllegalArgumentException.class, () -> new LengthLimitAdvisor.Properties(true, 10, 0));
  }
}
