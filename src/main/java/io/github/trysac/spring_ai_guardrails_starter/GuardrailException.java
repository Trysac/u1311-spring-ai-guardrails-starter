package io.github.trysac.spring_ai_guardrails_starter;

/**
 * Base error of this library, thrown whenever a guardrail rejects a request. Carries a stable
 * machine-readable code and the name of the guardrail that rejected the request. Messages never
 * contain user input.
 */
public class GuardrailException extends IllegalArgumentException {

  /** Stable machine-readable code of this error category. */
  public static final String CODE = "guardrail_violation";

  private static final long serialVersionUID = 1L;

  private final String guardrail;
  private final String code;

  /**
   * Creates the error.
   *
   * @param guardrail the name of the guardrail that rejected the request
   * @param code the machine-readable violation code, e.g. "input_too_long"
   * @param message the human-readable message, never containing user input
   * @throws IllegalArgumentException when {@code guardrail} or {@code code} is null or blank
   */
  public GuardrailException(String guardrail, String code, String message) {
    super(message);
    if (guardrail == null || guardrail.isBlank()) {
      throw new IllegalArgumentException("guardrail must not be blank");
    }
    if (code == null || code.isBlank()) {
      throw new IllegalArgumentException("code must not be blank");
    }
    this.guardrail = guardrail;
    this.code = code;
  }

  /**
   * Returns the name of the guardrail that rejected the request.
   *
   * @return the guardrail name
   */
  public String getGuardrail() {
    return guardrail;
  }

  /**
   * Returns the machine-readable violation code.
   *
   * @return the violation code
   */
  public String getCode() {
    return code;
  }

  /**
   * Truncates a detail message to 200 characters so error messages never leak long input.
   *
   * @param detail the raw detail, may be null
   * @return the sanitized detail, at most 200 characters
   */
  public static String sanitize(String detail) {
    if (detail == null) {
      return "";
    }
    String stripped = detail.strip();
    return stripped.length() <= 200 ? stripped : stripped.substring(0, 200);
  }
}
