# spring-ai-guardrails-starter

Spring Boot starter that adds guardrails to every Spring AI ChatClient: PII redaction, length limits, blocked topics and a token budget per user, for calls and streams.

Add it next to any Spring AI model starter and set properties; the code that uses `ChatClient` does
not change. Needs Java 21, Spring Boot 4 and Spring AI 2 (built with 4.2.1 and 2.1.1).

## Features

| Guardrail | Advisor | Behaviour |
|---|---|---|
| PII redaction (e-mails, phone numbers, Luhn-checked card numbers) | `PiiRedactionAdvisor` | rewrites the request, never rejects it |
| Length limits | `LengthLimitAdvisor` | rejects overlong input (`input_too_long`), truncates overlong answers |
| Blocked topics | `BlockedTopicsAdvisor` | rejects requests mentioning a topic (`blocked_topic`) |
| Per-user token budget | `TokenBudgetAdvisor` | rejects requests over budget (`budget_exceeded`) |

A rejected request throws `GuardrailException`, with a machine-readable `code`, before the model is
called. With Micrometer present, every rejection and redaction adds one to the counter
`guardrails.violations`, with the tags `guardrail` and `code`.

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

```properties
guardrails.blocked-topics.topics=weapons,drugs
guardrails.length.max-output-chars=2000
guardrails.budget.enabled=true
guardrails.budget.budget-tokens=10000
```

```java
@RestController
class ChatController {
  private final ChatClient chat;

  ChatController(ChatClient.Builder builder) { // the builder that Spring AI configures
    chat = builder.build();
  }

  @PostMapping("/chat")
  String chat(@RequestBody String question, Principal user) {
    return chat.prompt()
        .user(question)
        .advisors(a -> a.param(GuardrailsChatAdvisor.USER_ID, user.getName()))
        .call()
        .content();
  }

  @ExceptionHandler
  ResponseEntity<String> rejected(GuardrailException e) {
    return ResponseEntity.unprocessableEntity().body(e.getCode());
  }
}
```

| Property | Default | |
|---|---|---|
| `guardrails.enabled` | `true` | turns everything off |
| `guardrails.pii.enabled`, `.emails`, `.phone-numbers`, `.card-numbers` | `true` | |
| `guardrails.pii.replacement` | `[REDACTED]` | |
| `guardrails.length.enabled`, `.max-input-chars`, `.max-output-chars` | `true`, `8000`, `4000` | |
| `guardrails.blocked-topics.enabled`, `.topics` | `true`, empty | case-insensitive substrings |
| `guardrails.budget.enabled`, `.budget-tokens` | `false`, `10000` | per user |
| `guardrails.budget.period` | `1d` | counted from the first request of the user; `0` for ever |

An invalid value stops the start of the application. The jar has the metadata that lets an editor
complete these names.

### Replace or extend

- **Your own guardrail:** declare a bean of type `Advisor` (the one in this package). It runs after
  the blocked topics and before the budget, and may rewrite the request, reject it or answer it. If it
  changes answers, implement `answerFilter` too, which is what a stream uses.
- **Budgets shared by several instances:** declare a `BudgetStore` bean with an atomic `tryAdd`. The
  one included keeps up to 10,000 users in memory and forgets them on restart.
- **The user:** pass `GuardrailsChatAdvisor.USER_ID` as above, or declare a `UserIdResolver` bean.
  Requests without a user share the budget of `anonymous`.

Without Spring, `new GuardedChatClient(model, GuardrailsAutoConfiguration.createAdvisors(properties))`
runs the same guardrails around any function that answers a text.

## Limits

- Only user messages are checked. Documents added by a retrieval advisor, tool results and the system
  message are not.
- Only a `ChatClient` built with the injected `ChatClient.Builder` is guarded. `ChatClient.create(model)`
  and direct calls to `ChatModel` are not.
- The answer is shortened, but it is not searched for personal data.
- Names, addresses and identity numbers are not detected: the redaction finds e-mails, phone numbers
  and card numbers by their form. It reduces what is sent; it does not make a text anonymous.
- A blocked topic is a list of words, easy to avoid by writing differently. It is not a defence against
  prompt injection.
- Tokens are estimated as a quarter of the characters. They will not match the bill of the provider.

## Example app

`io.github.trysac.spring_ai_guardrails_starter.example.ExampleApp` shows PII redaction, a blocked
topic and an exhausted budget on a fake chat model, without Spring; run `ExampleApp.main` from your IDE or see
`ExampleAppTest`.

## How to verify

```bash
mvn test
java scripts/Check.java
```

`mvn test` runs the unit and property tests, and starts a Spring Boot application with a fake model,
offline; `java
scripts/Check.java` runs every quality gate, including coverage.

## Development

- Java 21, Spring Boot 4, Spring AI 2.
- Package: `io.github.trysac.spring_ai_guardrails_starter`.
- See `docs/ARCHITECTURE.md` for the design and the documented deviations.

## License

MIT
