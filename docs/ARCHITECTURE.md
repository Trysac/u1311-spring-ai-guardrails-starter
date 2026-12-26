# Architecture

## Overview

The library turns four recurring LLM safety checks into reusable advisors:

| Component | Role |
|---|---|
| `GuardrailsAutoConfiguration` | registered in `AutoConfiguration.imports`; creates the beans and customizes `ChatClient.Builder` |
| `GuardrailsChatAdvisor` | the Spring AI advisor that runs the guardrails, for calls and streams |
| `AnswerFilter` | what a guardrail does with a streamed answer |
| `UserIdResolver` | tells the user of a request |
| `ChatModel` | the guarded model abstraction; tests use fake chat models |
| `Advisor` / `AdvisorChain` | the guardrail SPI, independent of Spring |
| `AdvisedRequest` | the immutable request (user text + user id) travelling through the chain |
| `GuardedChatClient` | chains the advisors around the model, depth capped at 32 advisors |
| `GuardrailsProperties` | the properties that start with `guardrails` |
| `GuardrailsAutoConfiguration` | builds the advisor list; a disabled guardrail adds no advisor |
| `GuardrailException` / `GuardrailMetrics` | typed violations and their metrics sink |

## Inside Spring AI

`GuardrailsChatAdvisor` runs just before the position of the chat memory. For each request it:

1. passes every user message but the last through the guardrails, which may rewrite or reject it;
2. in a call, passes the last one with the rest of the Spring AI chain as the model;
3. in a stream, passes the last one with an empty answer, and then every piece that arrives through one
   `AnswerFilter` per guardrail, from the closest to the model to the farthest, as in a call.

The other messages, the options and the metadata of the answer are kept. Every message sent counts in
the budget, so a request rejected by its last message has already spent the earlier ones.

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
  `maxOutputChars`, without splitting an emoji.
- **Blocked topics** reject requests containing a configured topic, matched case-insensitively.
- **Token budget** estimates tokens as `ceil(chars / 4)` for input and output, records the
  input in one step if it fits in the budget, before the call, and the output as it arrives. The output
  can therefore pass the budget; the next request is the one rejected. Usage
  lives in a `BudgetStore`; the built-in `InMemoryBudgetStore` is thread-safe and evicts the least
  recently used user beyond 10 000 entries.

## Errors and metrics

Every violation throws `GuardrailException` (an `IllegalArgumentException` subclass) carrying the
machine-readable `code` (e.g. `input_too_long`, `blocked_topic`, `budget_exceeded`) and the
guardrail name, and records a metric through `GuardrailMetrics` (Micrometer when present). Messages never
contain user input; `GuardrailException.sanitize` truncates any detail to 200 characters.

## Size limits

`AdvisedRequest` caps the user text at 1 000 000 characters, `GuardedChatClient` caps the chain at
32 advisors, blocked topics are capped at 1000 entries, and the in-memory budget store caps its
user map with LRU eviction.

## Not done

Maven Central publishing (POM metadata, sources and javadoc jars, signing) is prepared but not
uploaded.

## Testing

- Unit tests cover every advisor, the client, the store and the auto-configuration, including
  error paths and adversarial digit neighbours for the PII detector.
- `StarterTest` starts a Spring Boot application with this starter and a fake Spring AI model: the
  properties, the history, a stream, an own guardrail, the metric, switching it off and a wrong value.
- jqwik property tests cover the output clamp, the token estimate and exact blocked-topic
  matching.
- `ExampleApp` (with `ExampleAppTest`) demonstrates all guardrails on a fake chat model.
