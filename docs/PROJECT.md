# Project record

## Objective

Spring Boot starter that adds guardrails to every Spring AI ChatClient: PII redaction, length limits, blocked topics and a token budget per user, for calls and streams.

## Scope

- In scope: the public API documented in [README.md](../README.md), documented and tested.
- Out of scope: anything that needs dependencies or I/O without an accepted ADR.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |
| 2026-12-26 | Made a real Spring Boot starter ([ADR 0003](decisions/0003-real-spring-boot-starter.md)). |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 2668023 / 192407 |
| Hours (human) | pending measurement |
| Cost (USD) | 1.5175 |

## Factory run u1311 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-16 | generation | glm-5.3 | yes | 5632 | 59352 | 0 | 0 | 0.2690 |
| 2026-12-16 | fix-1 | glm-5.3 | no | 69860 | 24908 | 0 | 172928 | 0.2524 |
| 2026-12-16 | fix-2 | glm-5.3 | no | 262873 | 56841 | 0 | 650432 | 0.7872 |
| 2026-12-16 | audit | deepseek-v4.1-flash-1017 | no | 237511 | 27961 | 0 | 842112 | 0.1099 |
| 2026-12-16 | threat-model | deepseek-v4.1-flash-1017 | no | 210384 | 7345 | 0 | 193792 | 0.0731 |
| 2026-12-16 | docs | deepseek-v4.1-flash-1017 | no | 22499 | 16000 | 0 | 0 | 0.0260 |

Total: $1.5175. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-2 |
| Generation model | glm-5.3 |
| Generation effort | low |
| Fix rounds | 0 |
| Elapsed (queue to ready) | 600.5 min |

| Round | Gate results |
|---|---|
| 0 | format ok, lint failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 1 | format ok, lint failed |
| 2 | format ok, lint failed |
| 3 | run by hand on 2026-12-26, on Linux: every gate ok |
