package io.github.trysac.spring_ai_guardrails_starter;

/**
 * A guardrail advisor: it may rewrite the request, reject it with a {@link GuardrailException} or
 * call the rest of the chain. The shape mirrors Spring AI's advisor chain so a Spring AI adapter is
 * a thin mapping.
 */
public interface Advisor {

  /**
   * Returns the advisor name used in metrics and errors.
   *
   * @return the advisor name
   */
  default String getName() {
    return getClass().getSimpleName();
  }

  /**
   * Advises the request.
   *
   * @param request the incoming request
   * @param chain the rest of the advisor chain, ending at the chat model
   * @return the model answer
   * @throws GuardrailException when the guardrail rejects the request
   * @throws NullPointerException when {@code request} or {@code chain} is null
   */
  String advise(AdvisedRequest request, AdvisorChain chain);
}
