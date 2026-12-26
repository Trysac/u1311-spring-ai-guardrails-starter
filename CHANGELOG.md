# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- It is now a real Spring Boot starter: registered auto-configuration, `guardrails.*` properties and an
  advisor added to the `ChatClient.Builder` of Spring AI, for calls and streams.
- The token budget reserves the input before calling the model, so simultaneous requests cannot spend
  the same tokens, and can start again after a period.

### Fixed

- A truncated answer no longer ends in half an emoji.
- A replacement with `$` or `\` is written as it is.

### Added

- Added LLM guardrails (PII redaction, length limits, blocked topics, per-user token budget) as auto-configured advisors with a guarded chat client, typed violations with metrics, and an example app on a fake chat model.
- Initial project structure from the factory utility template.
