# One Memory, Every Coding Agent — Meko ADLC Pipeline (Java 17)

**ContextCon Hackathon | Challenge 01: Coding Agents and ADLC**

## Problem Solved
Engineering teams use multiple coding agents (Claude Code, Cursor, Codex, and CI review bots) that start from zero, causing architectural drift and repeated mistakes. This project connects multiple coding agents and an end-to-end Java ADLC pipeline to **one shared Meko Datapack** (`7436a9f9-1c39-4925-b423-20d416a52e45`).

## Architecture & Workflow
1. **Codify Project (`memory_add` & Knowledge Base):** Project conventions (`CODING_STANDARDS.md`) and decision records (`ADR-004-idempotency.md`) are stored in Meko.
2. **Cross-Tool Connection:** Both **Cursor** (`~/.cursor/mcp.json`) and **Claude Code / Desktop** (`~/.claude.json`) are connected to the exact same Meko MCP endpoint (`https://mekodata.ai`).
3. **Agentic Lifecycle (`AdlcPipeline.java`):**
   - **Architect Agent:** Publishes API versioning, UUID, `ApiEnvelope<T>`, and `Idempotency-Key` rules to Meko.
   - **Baseline Coder (Without Meko):** Generates Spring Boot code with **4/4 architectural rule violations**.
   - **Meko-Connected Coder (`context_search`):** Automatically recalls team rules and generates compliant code with **0/4 violations**.
   - **Automated PR Review Agent:** Audits the generated code against Meko memory and issues an `APPROVED` verdict.

## Before vs. After Benchmark Results

| Metric | Before Meko (Isolated Agent) | After Meko (Shared Datapack) | Improvement |
| :--- | :---: | :---: | :---: |
| **Rule Violations** | 4 / 4 | 0 / 4 | **100% Reduction** |
| **API Prefix (`/api/v1/`)** | Missing | Enforced | Compliant |
| **Resource ID (`java.util.UUID`)** | Raw `Long` | `UUID` | Compliant |
| **Response Wrapper (`ApiEnvelope<T>`)** | Missing | Enforced | Compliant |
| **ADR-004 (`Idempotency-Key`)*

* | Missing | Enforced | Compliant |

## How to Run
```powershell
\$env:MEKO_API_KEY="your_meko_api_key"
\$env:GROQ_API_KEY="your_groq_api_key"
java AdlcPipeline.java
```
