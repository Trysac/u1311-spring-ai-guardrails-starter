package io.github.trysac.spring_ai_guardrails_starter;

/**
 * Storage for the per-user token budget. Implementations must be safe for concurrent use by the
 * token budget guardrail.
 */
public interface BudgetStore {

  /**
   * Returns the tokens already consumed by the user.
   *
   * @param userId the user identifier
   * @return the consumed tokens, never negative
   * @throws IllegalArgumentException when {@code userId} is null or blank
   */
  long used(String userId);

  /**
   * Records tokens consumed by the user.
   *
   * @param userId the user identifier
   * @param tokens the consumed tokens, never negative
   * @throws IllegalArgumentException when {@code userId} is null or blank or {@code tokens} is
   *     negative
   */
  void add(String userId, long tokens);

  /**
   * Resets the budget of the user.
   *
   * @param userId the user identifier
   * @throws IllegalArgumentException when {@code userId} is null or blank
   */
  void reset(String userId);
}
