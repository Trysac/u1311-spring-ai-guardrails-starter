package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Locale;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.StringLength;

/** Property tests of the guardrail invariants. */
class GuardrailPropertyTest {

  @Property
  void lengthAdvisorClampsOutput(
      @ForAll @StringLength(max = 200) String input,
      @ForAll @IntRange(min = 1, max = 60) int maxOutputChars) {
    LengthLimitAdvisor advisor =
        new LengthLimitAdvisor(new LengthLimitAdvisor.Properties(true, 4000, maxOutputChars));
    String output = advisor.advise(AdvisedRequest.of(input), request -> request.userText());
    assertEquals(Math.min(input.length(), maxOutputChars), output.length());
  }

  @Property
  void tokenEstimateIsAQuarterRoundedUp(@ForAll @StringLength(max = 500) String input) {
    assertEquals((input.length() + 3L) / 4L, TokenBudgetAdvisor.estimateTokens(input));
  }

  @Property
  void blockedTopicsMatchesExactly(
      @ForAll @StringLength(max = 100) String input, @ForAll("alphaTopic") String topic) {
    BlockedTopicsAdvisor advisor =
        new BlockedTopicsAdvisor(new BlockedTopicsAdvisor.Properties(true, List.of(topic)));
    boolean matches = input.toLowerCase(Locale.ROOT).contains(topic.toLowerCase(Locale.ROOT));
    if (matches) {
      GuardrailException exception =
          assertThrows(
              GuardrailException.class,
              () -> advisor.advise(AdvisedRequest.of(input), request -> "unreachable"));
      assertEquals("blocked_topic", exception.getCode());
    } else {
      assertEquals("answer", advisor.advise(AdvisedRequest.of(input), request -> "answer"));
    }
  }

  @Provide
  Arbitrary<String> alphaTopic() {
    return Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(12);
  }
}
