# Architecture

## Overview

The library turns four recurring LLM safety checks into reusable advisors:

| Component | Role |
|---|---|
| `ChatModel` | the guarded model abstraction; tests use fake chat models |
| `Advisor` / `AdvisorChain` | the guardrail SPI, mirroring Spring AI's advisor chain |
| `AdvisedRequest` | the immutable request (user text + user id) travelling through the chain |
| `GuardedChatClient` | chains the advisors around the model, depth capped at 32 advisors |
| `GuardrailsProperties` | the aggregate configuration, mirroring an application-properties block |
| `GuardrailsAutoConfiguration` | builds the advisor list; a disabled guardrail adds no advisor |
| `GuardrailException` / `GuardrailMetrics` | typed violations and their metrics sink |

## Advisor chain

`GuardedChatClient.call` walks the advisors in order. Each advisor may rewrite the request
(`withUserText`), reject it with a `GuardrailException` (after recording a metric), or call
`chain.next` to continue. The last advisor reaches the chat model; a null model answer is
rejected. The application order is PII redaction, length limit, blocked topics, token budget, so
the budget counts redacted text and cheap rejections happen before the model is called.

## Guardrails

- **PII redaction** rewrites the request: e-mails by pattern, phone numbers (7-15 digits with a
  separator or at least 10 digits, so short digit runs next to words survive) and card numbers
  (13-19 digits that pass the Luhn checksum). It never rejects a request.
- **Length limits** reject input above `maxInputChars` and truncate answers above
  `maxOutputChars`.
- **Blocked topics** reject requests containing a configured topic, matched case-insensitively.
- **Token budget** estimates tokens as `ceil(chars / 4)` for input and output, checks the per-user
  total against the budget before the call and records the combined estimate afterwards. Usage
  lives in a `BudgetStore`; the built-in `InMemoryBudgetStore` is thread-safe and evicts the least
  recently used user beyond 10 000 entries.

## Errors and metrics

Every violation throws `GuardrailException` (an `IllegalArgumentException` subclass) carrying the
machine-readable `code` (e.g. `input_too_long`, `blocked_topic`, `budget_exceeded`) and the
guardrail name, and records a metric through `GuardrailMetrics` (default: no-op). Messages never
contain user input; `GuardrailException.sanitize` truncates any detail to 200 characters.

## Size limits

`AdvisedRequest` caps the user text at 1 000 000 characters, `GuardedChatClient` caps the chain at
32 advisors, blocked topics are capped at 1000 entries, and the in-memory budget store caps its
user map with LRU eviction.

## Deviations from the original plan

- The Spring Boot auto-configuration registration file
  (`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`) is not an
  allowed file type in this repository, and `pom.xml` is factory-owned, so Spring Boot and Spring
  AI cannot be wired end-to-end here. The advisor SPI deliberately mirrors Spring AI's advisor
  chain and the auto-configuration is a framework-neutral factory over `GuardrailsProperties`;
  adopting `spring-ai-core` later is a thin adapter plus the registration file, added by a human.
- Maven Central publishing (POM metadata, sources and javadoc jars, signing) is prepared but not
  uploaded; the build file is factory-owned and the upload is a human step.
- Tests never call a live model or a remote service: every model answer comes from a fake chat
  model, so the whole gate suite passes offline. No Redis, Kafka or PostgreSQL is needed.

## Testing

- Unit tests cover every advisor, the client, the store and the auto-configuration, including
  error paths and adversarial digit neighbours for the PII detector.
- jqwik property tests cover the output clamp, the token estimate and exact blocked-topic
  matching.
- `ExampleApp` (with `ExampleAppTest`) demonstrates all guardrails on a fake chat model.
