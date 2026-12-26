package io.github.trysac.spring_ai_guardrails_starter;

import java.util.Map;

/** Tells which user sends a request, so that each one has its own token budget. */
@FunctionalInterface
public interface UserIdResolver {

  /**
   * Returns the user of a request.
   *
   * @param context the advisor parameters of the request
   * @return the user identifier; null or blank for an anonymous one
   */
  String resolve(Map<String, Object> context);
}
