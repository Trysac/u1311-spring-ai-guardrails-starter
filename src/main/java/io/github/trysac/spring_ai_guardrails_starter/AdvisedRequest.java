package io.github.trysac.spring_ai_guardrails_starter;

import java.util.Objects;

/**
 * The request travelling through the advisor chain.
 *
 * @param userText the user text, never null and at most {@link #MAX_TEXT_LENGTH} characters
 * @param userId the user identifier, never null or blank
 */
public record AdvisedRequest(String userText, String userId) {

  /** Maximum length of the user text, bounding the memory a single request can consume. */
  public static final int MAX_TEXT_LENGTH = 1_000_000;

  /** User identifier used when a request carries no user. */
  public static final String ANONYMOUS_USER = "anonymous";

  /**
   * Creates the request.
   *
   * @param userText the user text
   * @param userId the user identifier, normalized to {@link #ANONYMOUS_USER} when null or blank
   * @throws NullPointerException when {@code userText} is null
   * @throws IllegalArgumentException when {@code userText} is longer than {@link #MAX_TEXT_LENGTH}
   *     characters
   */
  public AdvisedRequest {
    Objects.requireNonNull(userText, "userText");
    if (userText.length() > MAX_TEXT_LENGTH) {
      throw new IllegalArgumentException(
          "user text exceeds the maximum of " + MAX_TEXT_LENGTH + " characters");
    }
    if (userId == null || userId.isBlank()) {
      userId = ANONYMOUS_USER;
    }
  }

  /**
   * Creates a request for the anonymous user.
   *
   * @param userText the user text
   * @return the request
   */
  public static AdvisedRequest of(String userText) {
    return new AdvisedRequest(userText, ANONYMOUS_USER);
  }

  /**
   * Returns a copy with a different user text.
   *
   * @param userText the new user text
   * @return the copied request
   */
  public AdvisedRequest withUserText(String userText) {
    return new AdvisedRequest(userText, userId);
  }

  /**
   * Returns a copy with a different user identifier.
   *
   * @param userId the new user identifier
   * @return the copied request
   */
  public AdvisedRequest withUserId(String userId) {
    return new AdvisedRequest(userText, userId);
  }
}
