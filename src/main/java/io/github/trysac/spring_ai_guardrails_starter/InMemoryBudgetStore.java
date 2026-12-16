package io.github.trysac.spring_ai_guardrails_starter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thread-safe in-memory budget store with least-recently-used eviction, so a burst of distinct user
 * identifiers cannot grow the store without bound.
 */
public final class InMemoryBudgetStore implements BudgetStore {

  /** Default maximum number of tracked users. */
  public static final int DEFAULT_MAX_ENTRIES = 10_000;

  private final LruMap used;

  /** Creates a store tracking at most {@link #DEFAULT_MAX_ENTRIES} users. */
  public InMemoryBudgetStore() {
    this(DEFAULT_MAX_ENTRIES);
  }

  /**
   * Creates a store tracking at most {@code maxEntries} users, evicting the least recently used one
   * when the cap is exceeded.
   *
   * @param maxEntries the maximum number of tracked users
   * @throws IllegalArgumentException when {@code maxEntries} is not positive
   */
  public InMemoryBudgetStore(int maxEntries) {
    if (maxEntries <= 0) {
      throw new IllegalArgumentException("maxEntries must be positive");
    }
    this.used = new LruMap(maxEntries);
  }

  @Override
  public synchronized long used(String userId) {
    requireUserId(userId);
    return used.getOrDefault(userId, 0L);
  }

  @Override
  public synchronized void add(String userId, long tokens) {
    requireUserId(userId);
    if (tokens < 0L) {
      throw new IllegalArgumentException("tokens must not be negative");
    }
    used.merge(userId, tokens, Long::sum);
  }

  @Override
  public synchronized void reset(String userId) {
    requireUserId(userId);
    used.remove(userId);
  }

  /**
   * Returns the number of tracked users.
   *
   * @return the number of tracked users
   */
  public synchronized int size() {
    return used.size();
  }

  private static void requireUserId(String userId) {
    if (userId == null || userId.isBlank()) {
      throw new IllegalArgumentException("userId must not be blank");
    }
  }

  private static final class LruMap extends LinkedHashMap<String, Long> {

    private static final long serialVersionUID = 1L;

    private final int maxEntries;

    LruMap(int maxEntries) {
      super(16, 0.75f, true);
      this.maxEntries = maxEntries;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
      return size() > maxEntries;
    }
  }
}
