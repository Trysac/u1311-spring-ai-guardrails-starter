package io.github.trysac.spring_ai_guardrails_starter;

/**
 * A guardrail advisor: it may rewrite the request, reject it with a {@link GuardrailException} or
 * call the rest of the chain. {@link GuardrailsChatAdvisor} runs it inside Spring AI; declare a
 * bean of this type to add your own.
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

  /**
   * Creates the filter of one streamed answer. In a stream, {@link #advise} runs first with an
   * empty answer, so a guardrail that changes or counts answers must do it here too.
   *
   * @param request the request being answered
   * @return the filter; by default, one that changes nothing
   */
  default AnswerFilter answerFilter(AdvisedRequest request) {
    return piece -> piece;
  }
}
