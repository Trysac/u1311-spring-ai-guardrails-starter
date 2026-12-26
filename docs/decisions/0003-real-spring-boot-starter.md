# Real Spring Boot starter

Status: accepted. Replaces the deviation recorded in
[0002](0002-framework-neutral-guardrail-advisor-spi.md).

## Context

The library was announced as a Spring Boot starter and did not use Spring: nothing registered it, no
property was read, and no Spring AI client ever passed through the guardrails. The limit came from
the environment that generated it, not from the design.

## Decision

- `GuardrailsAutoConfiguration` is registered in `AutoConfiguration.imports`, binds the properties
  that start with `guardrails` and customizes the `ChatClient.Builder` of Spring AI.
- One Spring AI advisor, `GuardrailsChatAdvisor`, runs the guardrails for calls and for streams. The
  guardrails keep their own small interface, so they are tested without Spring and still work without
  it through `GuardedChatClient`.
- It checks every user message of the prompt and stands before the chat memory, which stores the
  redacted text.
- A streamed answer passes through an `AnswerFilter` per guardrail, created for each request.
- The budget is reserved in one step (`BudgetStore.tryAdd`) before the model is called.
- The token budget is off by default in Spring Boot. With no user identifier everyone would share one
  budget, and a starter must not stop an application that has not asked for it.
- `spring-ai-client-chat` and `spring-boot-starter` are dependencies. The auto-configuration of the
  chat client is not, because every Spring AI model starter already brings it.

## Consequences

The jar is no longer free of dependencies. It needs Spring Boot 4 and Spring AI 2; the versions are
in `pom.xml`. Content added after this advisor (retrieved documents, tool results) is not checked.
