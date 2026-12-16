# spring-ai-guardrails-starter

Spring Boot starter with LLM guardrails for PII redaction, length limits, blocked topics and a
per-user token budget, implemented as auto-configured advisors around a chat model. Tests run
fully offline: every model answer comes from a fake chat model, never a live service.

## Features

| Guardrail | Advisor | Behaviour |
|---|---|---|
| PII redaction (e-mails, phone numbers, Luhn-checked card numbers) | `PiiRedactionAdvisor` | rewrites the request, never rejects it |
| Length limits | `LengthLimitAdvisor` | rejects overlong input (`input_too_long`), truncates overlong answers |
| Blocked topics | `BlockedTopicsAdvisor` | rejects requests mentioning a topic (`blocked_topic`) |
| Per-user token budget | `TokenBudgetAdvisor` | rejects requests over budget (`budget_exceeded`) |

Violations produce a typed exception (`GuardrailException`, machine-readable `code`) and a
metric (`GuardrailMetrics`).

## Install

Publishing to Maven Central is prepared (POM metadata, sources and javadoc jars, signing) but not
uploaded yet; until then install locally:

```bash
mvn install
```

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>spring-ai-guardrails-starter</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Usage

```java
ChatModel fakeModel = prompt -> "echo: " + prompt;
GuardedChatClient client =
    new GuardedChatClient(
        fakeModel, GuardrailsAutoConfiguration.createAdvisors(GuardrailsProperties.defaults()));
String answer = client.call("Email jane.doe@example.com", "user-42");
// "echo: Email [REDACTED]"
```

`GuardrailsAutoConfiguration.createAdvisors` enables exactly the guardrails configured in
`GuardrailsProperties`; a disabled guardrail adds no advisor. Each guardrail has its own
properties record (see the Javadoc) and can also be instantiated directly.

## Example app

`io.github.trysac.spring_ai_guardrails_starter.example.ExampleApp` shows PII redaction, a blocked
topic and an exhausted budget on a fake chat model; run `ExampleApp.main` from your IDE or see
`ExampleAppTest`.

## How to verify

```bash
mvn test
java scripts/Check.java
```

`mvn test` runs the unit and property tests offline (no network, no live model); `java
scripts/Check.java` runs every quality gate, including coverage.

## Development

- Java 21, standard library only, no runtime dependencies.
- Package: `io.github.trysac.spring_ai_guardrails_starter`.
- See `docs/ARCHITECTURE.md` for the design and the documented deviations.

## License

MIT
