package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tests of the advised request. */
class AdvisedRequestTest {

  @Test
  void normalizesTheUser() {
    assertEquals("anonymous", AdvisedRequest.of("hi").userId());
    assertEquals("anonymous", new AdvisedRequest("hi", " ").userId());
    assertEquals("user-42", new AdvisedRequest("hi", "user-42").userId());
  }

  @Test
  void rewritesTextAndUser() {
    AdvisedRequest request = AdvisedRequest.of("hi");
    assertEquals("ho", request.withUserText("ho").userText());
    assertEquals("user-7", request.withUserId("user-7").userId());
  }

  @Test
  void rejectsInvalidText() {
    assertThrows(NullPointerException.class, () -> AdvisedRequest.of(null));
    assertThrows(
        IllegalArgumentException.class,
        () -> AdvisedRequest.of("x".repeat(AdvisedRequest.MAX_TEXT_LENGTH + 1)));
  }
}
