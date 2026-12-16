package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tests of the PII redaction guardrail, including adversarial digit neighbours. */
class PiiRedactionAdvisorTest {

  private static final AdvisorChain ECHO = request -> request.userText();

  @Test
  void exposesItsName() {
    assertEquals(
        "pii-redaction",
        new PiiRedactionAdvisor(PiiRedactionAdvisor.Properties.defaults()).getName());
  }

  @Test
  void leavesTextWithoutPiiUnchanged() {
    assertEquals("no pii here", redact("no pii here", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void redactsEmailAddresses() {
    assertEquals(
        "mail [REDACTED] now",
        redact("mail jane.doe@example.com now", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void redactsPhoneNumbersWithSeparators() {
    assertEquals(
        "call [REDACTED] today",
        redact("call (555) 123-4567 today", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void redactsTenDigitPhoneNumbers() {
    assertEquals(
        "call [REDACTED] today",
        redact("call 5551234567 today", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void keepsShortDigitRunsNextToWords() {
    String input = "order 1002345 and room 12, ref 7";
    assertEquals(input, redact(input, PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void redactsValidCardNumbers() {
    assertEquals(
        "card [REDACTED] on file",
        redact("card 4111111111111111 on file", PiiRedactionAdvisor.Properties.defaults()));
    assertEquals(
        "card [REDACTED] on file",
        redact("card 4111 1111 1111 1111 on file", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void keepsInvalidOrShortCardNumbers() {
    assertEquals(
        "card 4111111111111112 on file",
        redact("card 4111111111111112 on file", PiiRedactionAdvisor.Properties.defaults()));
    assertEquals(
        "card 411111111111 on file",
        redact("card 411111111111 on file", PiiRedactionAdvisor.Properties.defaults()));
  }

  @Test
  void honoursTheReplacementAndDisabledDetectors() {
    PiiRedactionAdvisor.Properties allOff =
        new PiiRedactionAdvisor.Properties(true, false, false, false, "[X]");
    assertEquals("a@b.co stays", redact("a@b.co stays", allOff));
    PiiRedactionAdvisor.Properties emailsOnly =
        new PiiRedactionAdvisor.Properties(true, true, false, false, "[X]");
    assertEquals("[X] or 5551234567", redact("a@b.co or 5551234567", emailsOnly));
  }

  @Test
  void rejectsABlankReplacement() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new PiiRedactionAdvisor.Properties(true, true, true, true, " "));
  }

  @Test
  void rejectsNullArguments() {
    assertThrows(NullPointerException.class, () -> new PiiRedactionAdvisor(null));
    PiiRedactionAdvisor advisor =
        new PiiRedactionAdvisor(PiiRedactionAdvisor.Properties.defaults());
    assertThrows(NullPointerException.class, () -> advisor.advise(AdvisedRequest.of("x"), null));
    assertThrows(NullPointerException.class, () -> advisor.advise(null, ECHO));
  }

  private static String redact(String input, PiiRedactionAdvisor.Properties properties) {
    return new PiiRedactionAdvisor(properties).advise(AdvisedRequest.of(input), ECHO);
  }
}
