package io.github.trysac.spring_ai_guardrails_starter;

/**
 * The chat model abstraction guarded by this library. Implementations must never return null and
 * must never call a remote service from tests; tests use fake chat models.
 */
@FunctionalInterface
public interface ChatModel {

  /**
   * Generates an answer for the user text.
   *
   * @param userText the (possibly redacted) user text
   * @return the model answer, never null
   */
  String generate(String userText);
}
