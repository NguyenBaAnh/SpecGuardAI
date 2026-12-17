# SpecGuard AI - Phase 13 (implementation candidate)

## Installation (Windows)
Merge this ZIP into the existing SpecGuardAI root. Preserve .env and database volumes. The patch includes the V11 startup hotfix. Run `docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build` or use the existing local frontend workflow. V6 creates the daily request counter; V1-V5 remain unchanged. Do not use down -v.

First verify `/health` and complete SMOKE_API.ps1. The earlier HTTP 422 remains unresolved until its response body is inspected. Then sign in as administrator, open AI Configuration (SCR-21), select provider GEMINI, enter a Gemini model available to your API key (for example gemini-2.5-flash if available), API key, timeoutSeconds=90, quota=20, enabled=true, promptVersion=gemini-v13. The quota counts attempts per configuration per UTC day, not provider billing. Creating a new configuration creates a new quota bucket. Never commit the key. Private repository content is transmitted to Gemini; use public or authorized data only.

Create an approved spec with criteria and Java contracts, sync a GitHub PR, link spec, select HYBRID or LLM_ONLY in PR workspace, poll job. RULE_BASED requires no key. Inspect summary, findings, compliance and Test Laboratory. Review every generated test and expected result, then use existing approval/export workflow. No code is executed or merged automatically.

## Design
AnalysisService freezes snapshot, spec versions, risk policy and configuration; RabbitMQ worker claims a lease; GeminiEngine reserves quota in a separate transaction, builds bounded context and calls Gemini outside the result transaction; WorkerTransactions checks lease and freshness, then persists results atomically. Failures retry up to three attempts via existing outbox. No fabricated fallback results. Context over 120000 characters fails rather than truncating. Findings require a real diff location; compliance evidence is an unverified model claim. Missing criteria remain UNKNOWN; incomplete snapshots force UNKNOWN. Tests start PENDING with needs_confirmation=true. Basic lexical screening is not a sandbox or proof of safe code.

Risk: rule-based uses existing normalized weighted features; hybrid adds LLM score using configured weight; LLM-only uses the LLM score with policy thresholds. Missing features are excluded. Scores are not probabilities. No actual coverage inference: changed test detection remains heuristic.

## Limitations
JavaParser AST, formal JML verification, impact labels, calibrated risk evaluation and live provider tests are not implemented. No automatic compilation/execution of candidate tests. Gemini output is JSON-mode plus application checks, not a guaranteed schema. Prompt injection mitigations are partial. Provider response, database transaction and frontend production build must be verified locally. The API contract remains V09; health version remains backend V11. The implementation is an additive phase 13 patch, not a fully certified release.
