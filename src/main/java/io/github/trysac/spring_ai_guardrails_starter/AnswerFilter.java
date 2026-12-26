package io.github.trysac.spring_ai_guardrails_starter;

/** Sees a streamed answer piece by piece, in order, and may shorten or rewrite each one. */
@FunctionalInterface
public interface AnswerFilter {

  /**
   * Filters the next piece.
   *
   * @param piece the text that arrived, never null
   * @return the text to deliver, never null
   */
  String next(String piece);
}
