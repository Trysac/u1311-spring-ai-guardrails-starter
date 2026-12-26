# Framework-neutral guardrail advisor SPI

Status: superseded by [0003](0003-real-spring-boot-starter.md)

## Context

The specification asks for Spring AI advisors auto-configured from Spring Boot application properties. This repository's contract forbids writing the Spring Boot auto-configuration registration file (META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports is not an allowed file type) and the build file (pom.xml) is factory-owned, so Spring Boot and Spring AI cannot be wired end-to-end inside the factory.

## Decision

Implement a zero-runtime-dependency advisor SPI (Advisor, AdvisorChain, ChatModel, AdvisedRequest) that mirrors Spring AI's advisor chain, model the application properties as the GuardrailsProperties record, and provide GuardrailsAutoConfiguration.createAdvisors as the auto-configuration that adds no advisor for a disabled guardrail. Each guardrail (PII redaction, length limits, blocked topics, per-user token budget) is an advisor with its own properties record, tested with fake chat models.

## Consequences

The jar has no runtime dependencies and is trivially testable offline with fake chat models. Adopting Spring AI later requires a thin adapter mapping the SPI onto spring-ai-core advisors plus the auto-configuration registration file, both added by a human; the deviation is documented in docs/ARCHITECTURE.md. Maven Central publishing stays prepared-but-not-uploaded because the build file is factory-owned.
