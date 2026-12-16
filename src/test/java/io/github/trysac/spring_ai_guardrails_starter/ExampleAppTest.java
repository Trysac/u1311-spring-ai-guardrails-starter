package io.github.trysac.spring_ai_guardrails_starter;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.spring_ai_guardrails_starter.example.ExampleApp;
import org.junit.jupiter.api.Test;

/** Tests of the example app, which runs entirely on a fake chat model. */
class ExampleAppTest {

  @Test
  void showsPiiRedactionBlockedTopicsAndBudget() {
    String transcript = ExampleApp.run();
    assertTrue(transcript.contains("ACK: Email [REDACTED] about the invoice"));
    assertTrue(transcript.contains("blocked: blocked_topic"));
    assertTrue(transcript.contains("budget: budget_exceeded"));
  }

  @Test
  void mainPrintsTheTranscript() {
    ExampleApp.main(new String[0]);
  }
}
