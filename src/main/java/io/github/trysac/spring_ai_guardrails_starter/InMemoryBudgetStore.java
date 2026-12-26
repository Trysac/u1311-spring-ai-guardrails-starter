package io.github.trysac.spring_ai_guardrails_starter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe in-memory budget store with least-recently-used eviction, so a burst of distinct user
 * identifiers cannot grow the store without bound.
 */
public final class InMemoryBudgetStore implements BudgetStore {

  /** Default maximum number of tracked users. */
  public static final int DEFAULT_MAX_ENTRIES = 10_000;

  private final LruMap usages;
  private final Duration period;
  private final Clock clock;

  /** Creates a store tracking at most {@link #DEFAULT_MAX_ENTRIES} users, for ever. */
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
    this(maxEntries, Duration.ZERO, Clock.systemUTC());
  }

  /**
   * Creates a store that forgets what a user consumed once a period has passed since their first
   * request.
   *
   * @param maxEntries the maximum number of tracked users
   * @param period how long a budget lasts; zero for ever
   * @param clock tells the time
   * @throws IllegalArgumentException when {@code maxEntries} is not positive or {@code period} is
   *     negative
   */
  public InMemoryBudgetStore(int maxEntries, Duration period, Clock clock) {
    if (maxEntries <= 0) {
      throw new IllegalArgumentException("maxEntries must be positive");
    }
    if (period.isNegative()) {
      throw new IllegalArgumentException("period must not be negative");
    }
    this.usages = new LruMap(maxEntries);
    this.period = period;
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  @Override
  public synchronized long used(String userId) {
    requireUserId(userId);
    Usage usage = current(userId);
    return usage == null ? 0L : usage.tokens();
  }

  @Override
  public synchronized void add(String userId, long tokens) {
    requireUserId(userId);
    if (tokens < 0L) {
      throw new IllegalArgumentException("tokens must not be negative");
    }
    Usage usage = current(userId);
    usages.put(
        userId,
        usage == null
            ? new Usage(tokens, clock.instant())
            : new Usage(usage.tokens() + tokens, usage.since()));
  }

  @Override
  public synchronized boolean tryAdd(String userId, long tokens, long limit) {
    return BudgetStore.super.tryAdd(userId, tokens, limit);
  }

  @Override
  public synchronized void reset(String userId) {
    requireUserId(userId);
    usages.remove(userId);
  }

  private Usage current(String userId) {
    Usage usage = usages.get(userId);
    boolean over =
        usage != null && !period.isZero() && !clock.instant().isBefore(usage.since().plus(period));
    return over ? null : usage;
  }

  /**
   * Returns the number of tracked users.
   *
   * @return the number of tracked users
   */
  public synchronized int size() {
    return usages.size();
  }

  private static void requireUserId(String userId) {
    if (userId == null || userId.isBlank()) {
      throw new IllegalArgumentException("userId must not be blank");
    }
  }

  private record Usage(long tokens, Instant since) {}

  private static final class LruMap extends LinkedHashMap<String, Usage> {

    private static final long serialVersionUID = 1L;

    private final int maxEntries;

    LruMap(int maxEntries) {
      super(16, 0.75f, true);
      this.maxEntries = maxEntries;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Usage> eldest) {
      return size() > maxEntries;
    }
  }
}
