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
   * Records tokens only if the user stays within the limit. Override it with an atomic operation;
   * this version lets two simultaneous calls through.
   *
   * @param userId the user identifier
   * @param tokens the tokens to record, never negative
   * @param limit the most tokens the user may have consumed afterwards
   * @return whether they were recorded
   * @throws IllegalArgumentException when {@code userId} is null or blank or {@code tokens} is
   *     negative
   */
  default boolean tryAdd(String userId, long tokens, long limit) {
    if (used(userId) + tokens > limit) {
      return false;
    }
    add(userId, tokens);
    return true;
  }

  /**
   * Resets the budget of the user.
   *
   * @param userId the user identifier
   * @throws IllegalArgumentException when {@code userId} is null or blank
   */
  void reset(String userId);
}
