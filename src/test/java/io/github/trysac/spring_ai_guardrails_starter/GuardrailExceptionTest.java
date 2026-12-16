package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tests of the typed guardrail error. */
class GuardrailExceptionTest {

  @Test
  void carriesGuardrailAndCode() {
    GuardrailException exception =
        new GuardrailException("length-limit", "input_too_long", "input is too long");
    assertEquals("length-limit", exception.getGuardrail());
    assertEquals("input_too_long", exception.getCode());
    assertEquals("input is too long", exception.getMessage());
    assertEquals("guardrail_violation", GuardrailException.CODE);
  }

  @Test
  void rejectsBlankGuardrailOrCode() {
    assertThrows(IllegalArgumentException.class, () -> new GuardrailException(" ", "code", "m"));
    assertThrows(IllegalArgumentException.class, () -> new GuardrailException("g", null, "m"));
  }

  @Test
  void sanitizesLongDetails() {
    assertEquals("", GuardrailException.sanitize(null));
    assertEquals("abc", GuardrailException.sanitize("  abc  "));
    assertEquals(200, GuardrailException.sanitize("x".repeat(500)).length());
  }
}
