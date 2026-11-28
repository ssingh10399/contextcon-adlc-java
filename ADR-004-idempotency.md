# ADR-004: Payment & Refund Mutation Idempotency

## Status
Accepted

## Context
Network retries on payment and refund POST requests can cause duplicate financial charges or double refunds if requests are not deduplicated.

## Decision
Every mutating `POST` endpoint in the `billing` and `refunds` domains MUST require an `Idempotency-Key` HTTP header (`@RequestHeader("Idempotency-Key") String idempotencyKey`).

## Consequences
- Requests missing `Idempotency-Key` must be rejected before processing.
- All coding agents (Claude Code, Cursor, Codex) and PR review agents must enforce this header on every new payment/refund POST endpoint.
