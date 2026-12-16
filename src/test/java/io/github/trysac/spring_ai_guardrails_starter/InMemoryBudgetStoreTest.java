package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tests of the in-memory budget store. */
class InMemoryBudgetStoreTest {

  @Test
  void startsAtZeroMergesAddsAndResets() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    assertEquals(0L, store.used("u1"));
    store.add("u1", 5L);
    store.add("u1", 7L);
    assertEquals(12L, store.used("u1"));
    store.reset("u1");
    assertEquals(0L, store.used("u1"));
  }

  @Test
  void evictsTheLeastRecentlyUsedUser() {
    InMemoryBudgetStore store = new InMemoryBudgetStore(2);
    store.add("u1", 1L);
    store.add("u2", 2L);
    assertEquals(1L, store.used("u1"));
    store.add("u3", 3L);
    assertEquals(2, store.size());
    assertEquals(0L, store.used("u2"));
    assertEquals(1L, store.used("u1"));
    assertEquals(3L, store.used("u3"));
  }

  @Test
  void rejectsInvalidArguments() {
    InMemoryBudgetStore store = new InMemoryBudgetStore();
    assertThrows(IllegalArgumentException.class, () -> store.used(null));
    assertThrows(IllegalArgumentException.class, () -> store.used(" "));
    assertThrows(IllegalArgumentException.class, () -> store.add("u1", -1L));
    assertThrows(IllegalArgumentException.class, () -> store.add(" ", 1L));
    assertThrows(IllegalArgumentException.class, () -> store.reset(null));
    assertThrows(IllegalArgumentException.class, () -> new InMemoryBudgetStore(0));
  }
}
