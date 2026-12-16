package io.github.trysac.spring_ai_guardrails_starter;

/**
 * The rest of the advisor chain; calling {@link #next} continues towards the chat model. A chain
 * must never return null.
 */
@FunctionalInterface
public interface AdvisorChain {

  /**
   * Continues the chain with a possibly rewritten request.
   *
   * @param request the request to pass on
   * @return the model answer, never null
   */
  String next(AdvisedRequest request);
}
