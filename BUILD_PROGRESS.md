# JobLens Build Progress

## Project

**JobLens**

JobLens is a production SaaS product for explainable job-market intelligence. V1 is the first release
line; `1.0.0-SNAPSHOT` is the current development artifact version.
Spring Batch is retained for durable ingestion and reprocessing; it is not the product boundary.

The mandatory engineering lifecycle and review gates are defined in
`ENGINEERING_STANDARDS.md`. V1 identifies the release line; it does not claim launch readiness.

## APP-AGENT-SCOPE-01 — application-page containment (2026-11-30)

- The owner observed the Finish Form control on Netflix because version 0.1.3 declared content
  scripts for every HTTP and HTTPS page and treated any supported editable control as sufficient.
- Version 0.1.4 limits manifest matches to Workable, Apple Jobs, Greenhouse, Lever, Ashby,
  SmartRecruiters, and Workday. A runtime gate exits before installing an observer on ordinary
  pages, and a second gate mounts the control only for an application route or strong
  resume-and-contact form evidence. Delayed/SPA form support remains active on eligible pages.
- Eight extension tests pass, including an application-route delayed-field test, a Netflix-style
  search-page test proving no control and no observer, a resume/contact evidence test, and a
  manifest test proving the broad `http://*/*` and `https://*/*` matches are absent. JavaScript
  syntax checks and `git diff --check` also pass.
- PR #11 merged as `60e7d87`. GitHub Actions run `46379721193` passed its full Java/frontend gate
  and Render trigger. This extension-only change does not require the Render deployment to expose
  its browser behavior.
- Published public prerelease `finish-form-v0.1.4`. The runtime-only ZIP was downloaded
  independently, passed archive validation, and has SHA-256
  `581b53f2002b6b52b098f9bb87a2388d75ee9c67fb9f09a77174c58540c3b6c1`, matching GitHub's
  artifact digest.
- Live Netflix/Chrome acceptance is not claimed because browser access was declined. Existing
  unpacked 0.1.3 installations must download 0.1.4, replace the folder, and explicitly reload the
  extension; custom career domains require a reviewed allowlist addition.

## APP-AGENT-DIST-01 — Finish Form developer download (2026-11-30)

- Published Manifest V3 extension version 0.1.2 as the public GitHub prerelease
  `finish-form-v0.1.2`. Its ZIP contains only eight runtime/installation files under one loadable
  directory; tests, package metadata, repository files, and credentials are excluded.
- The release asset was downloaded independently after publication. ZIP integrity passed and its
  SHA-256 is `4acdf60068c29e4c43c519b5bbd8905d2d5a20f6c04e4683aa4285a48b36c174`, matching GitHub's
  recorded artifact digest.
- Added installation, update, removal, profile-preparation, troubleshooting, and safety-boundary
  instructions. The README now links directly to the release and makes the Developer mode / Load
  unpacked requirement visible.
- PR #9 merged as `26977f4`. Focused verification passed with four extension tests, JavaScript syntax
  checks, and `git diff --check`. GitHub Actions run `46303086065` then passed its full Java and
  frontend jobs and successfully triggered the Render deployment; public health returned HTTP 200
  `UP` after the trigger.
- This is a developer preview, not a Chrome Web Store listing. Live extension cookie/page execution
  remains unverified because browser access was declined. One-click general-user distribution still
  requires store/privacy/security review and production listing assets.

## APP-AGENT-ROLLOUT-01 — independent Finish Form rollout gate (2026-11-30)

- Owner requested enabling form autofill only; cover-letter generation, PayPal, Contract Mode, final
  submission, CAPTCHA handling, and protected/legal-answer automation remain outside this rollout.
- Split the application assistant runtime authorization so `JOBLENS_APPLICATION_AGENT_ENABLED`
  controls only the bounded Finish Form planner and `JOBLENS_COVER_LETTER_ENABLED` independently
  controls new cover-letter generation. Both retain safe false defaults; the Render blueprint pins
  cover letters false.
- A negative provider test proves that when only Finish Form is enabled, cover-letter generation
  fails before issuing a provider request. The existing planner tests execute successfully with the
  cover-letter flag false.
- Local verification passed: 237 Java tests against PostgreSQL 17/Flyway V38, 31 React tests, four
  extension tests and JavaScript syntax checks, Spotless, and `git diff --check`.
- PR #6 merged as `cfc67bd`; GitHub Actions run `46283000566` passed before Render deployment
  `dep-dc650h6q1p3s73cqce7g` reached `live`. The subsequent configuration deployment
  `dep-dc652uuc6qcc73b4f0jg` loaded Finish Form enabled and cover letters disabled on the same tested
  commit. Contract Mode and PayPal retain their false defaults, and public health remained `UP`.
- One bounded production Nebius acceptance used a synthetic anonymous profile and two synthetic
  form fields. The planner returned HTTP 200 with validated location/skill actions, 464 input tokens,
  and 142 output tokens. The cover-letter endpoint returned HTTP 503 `NOT_CONFIGURED`, proving the
  separate production gate stayed off. No form was submitted.
- Development-extension version 0.1.2 defaults to the reviewed public demo backend instead of
  localhost and exposes only **Finish Form**; its disabled cover-letter control and background
  messages are absent. Chrome page/cookie execution remains unverified because browser access was
  declined; users must reload the unpacked extension before the new default is active.
- PR #7 merged the extension default as `901e69b`. GitHub Actions run `46284488150` passed and
  Render deployment `dep-dc657oeq1p3s73cr18g0` reached `live`. A later health request woke the
  scale-to-zero free service and returned `UP`; the initial wake request timed out during the normal
  roughly two-minute cold start. The final live flags remain Finish Form true and cover letters
  false; `GET /api/contract-mode` still reports Contract Mode disabled and PayPal unconfigured.
- PR #8 removed every cover-letter UI/background path from extension 0.1.2 and merged as `fff48f3`.
  GitHub Actions run `46302134113` passed; Render deployment `dep-dc67vop5efls73aqei40` reached
  `live`, public health returned `UP`, and the runtime flags remained Finish Form true / cover
  letters false.

## APP-AGENT-02 — cached evidence-backed cover letters (2026-11-29)

- Added explicit cover-letter detection and generation to the default-off Manifest V3 development
  extension. The user receives a preview and downloads a verified PDF for manual attachment; no file
  is silently selected and no application is submitted.
- A PostgreSQL V38 cache reserves one workspace/profile/page/model/prompt identity before the Nebius
  call. Duplicate active reservations cannot spend another call, completed drafts are reused, and
  failed or stale reservations can be reclaimed. Full job text is hashed rather than retained.
- Every generated paragraph must cite exact confirmed candidate facts and exact excerpts from the
  bounded job text. Unknown evidence and malformed or oversized output fail closed. PDF generation
  is dependency-free and the resulting file is parsed back with Tika before download.
- Verification passed: focused provider, controller, PDF, PostgreSQL cache/ownership, and migration
  tests; 4 extension tests plus JavaScript syntax checks; and the full regression with 236 Java and
  31 React tests. A synthetic local HTTP acceptance run verified provider validation, cache reuse,
  workspace-authorized download, and a one-page A4 PDF parsed back successfully. Vite 8.4.0 and
  Vitest 5.1.2 clear the prior development-tool advisories; the complete npm audit reports zero
  vulnerabilities. Real Nebius/browser-store acceptance is still blocked because no Nebius
  application-agent model acceptance or distributable extension is configured. PR #5 merged and
  Render deployed the backend/schema default-off; production enablement and application submission
  are not claimed. See `APPLICATION_AGENT_02.md`.

## APP-AGENT-01 — bounded Finish Form foundation (2026-11-29)

- Added a default-off, local-development Chrome Manifest V3 extension and an isolated
  `applicationagent` backend module. One explicit **Finish Form** click inventories a bounded set of
  editable controls, requests one guarded Nebius plan, and applies only validated text, selection,
  and checkbox actions. It never submits, navigates, uploads a file, enters a password, or handles a
  CAPTCHA.
- The backend requires an active JobLens workspace profile and sends bounded page/form data plus
  structured confirmed candidate facts—not resume bytes or browser credentials. Strict response
  validation rejects unknown fields, unsupported actions, invalid options, protected/legal answers,
  and over-limit values. Demographic, disability, criminal, salary, visa, sponsorship,
  work-authorization, consent, and declaration questions remain explicit user decisions.
- Verification passed: 7 focused application-agent Java tests, 3 extension unit tests, and the full
  regression with 228 Java and 31 React tests. Live Nebius/browser acceptance, cookie continuity,
  production enablement, submission, cover letters, durable sessions, and token reservation are not
  claimed. See `APPLICATION_AGENT_01.md`.

## CONTRACT-PAYPAL-01 — modular Contract Mode (2026-10-27)

- Owner-approved outcome: turn one saved freelance/contract opportunity into an explainable
  AI-assisted proposal, a separately created and sent PayPal sandbox invoice, and verified payment
  status. The module must not disrupt existing search, ranking, applications, or follow-ups.
- Added an isolated `contracting` backend package, `ContractMode.jsx`, internal `/api` endpoints, and
  Flyway V36/V37 tables. Both feature flags default to false; existing application/reminder loading is
  independent of optional Contract Mode configuration. No existing lifecycle state or table was
  changed.
- AI structures only evidence-backed deliverables. The user owns total/currency and must persist an
  explicit proposal review before invoice creation. Invoice creation and send are separate actions.
- The adapter accepts only PayPal's sandbox host (plus loopback tests), caches OAuth tokens, supplies
  stable request IDs, sanitizes provider errors, verifies webhook signatures, records hashed
  idempotent event evidence, and prevents late events from regressing `PAID` state.
- Focused verification passed against PostgreSQL 17/Flyway V37 and mock AI/PayPal servers. The full
  regression passed 222 Java and 31 React tests with zero failures/errors/skips; the production Vite
  build passed. Desktop Chrome verified the enabled entry panel and safe unavailable states with no
  provider call. PR #5 merged and deployed the module default-off. The live configuration reports
  Contract Mode disabled, AI configured, PayPal unconfigured, and sandbox-only behavior. No PayPal
  credential or live sandbox request is claimed. See `PAYPAL_CONTRACT_MODE.md`.

## APP-AGENT/CONTRACT production release evidence (2026-11-29)

- PR #5 merged as `6ad5bfc`. GitHub Actions run `46273575483` passed its Linux/PostgreSQL test job
  and only then triggered Render deployment `dep-dc63gtuc6qcc73avqi6g`.
- Render checked out the merge commit, built the production image, and reached `live`. Aiven
  PostgreSQL 18.7 validated 38 migrations and applied forward-only V36, V37, and V38 from the
  previous V35 baseline. The public readiness/liveness endpoint returned `UP`.
- `GET /api/contract-mode` returned `enabled=false`, `paypalConfigured=false`, and `sandbox=true`.
  The application assistant also retains its default `enabled=false`; no runtime flag was changed.
  Deployment therefore proves compatibility and migration health, not real-provider acceptance.

## D3-QUOTA-01 — free demo compute-quota outage (2026-10-24)

- The public demo failed to start because Neon rejected PostgreSQL authentication with SQL state
  `53000`: the account or project had exceeded its quota. Render then exited the application during
  Flyway initialization and repeated instance restarts; the GitHub keep-warm runs timed out because
  no healthy application could answer.
- Neon usage supplied by the owner showed 110.46 CU-hours, 0.08 GB storage, 0 GB history, and
  0.02 GB network transfer. Compute, not storage, exhausted the free allowance.
- Root cause: recurring `/actuator/health` probes wake the Render process and open the PostgreSQL
  datasource. The GitHub ten-minute schedule, plus the separately configured five-minute
  UptimeRobot monitor, attempted to keep both free services continuously active. That operating
  model contradicts scale-to-zero free-tier capacity.
- The GitHub workflow was disabled remotely, and its scheduled workflow definition was removed from
  the repository. UptimeRobot monitor 804111686 was paused and verified through its dashboard. The
  runbook now requires allowing the free web and database services to sleep; both recurring
  health-probe sources are off.
- Recovery completed on Aiven Free PostgreSQL 18.6 in Bangalore. Render now uses the new TLS JDBC
  endpoint with its existing five-connection/zero-minimum pool; the exhausted Neon project remains
  intact but disconnected. The fresh Aiven database validated and applied all 35 Flyway migrations,
  Render deployment `dep-dbed0f8m7kps73dgal50` reached `Live`, and the public health endpoint returned
  `UP`. No payment method or paid plan was added.

## HACKATHON-UI-02 — focused submission polish (2026-10-24)

- Reframed the setup hero and first-visit guide around JobLens's differentiators: resume evidence,
  user correction, multi-market discovery, and explainable ranking. The featured-result copy now
  describes the strongest qualifying result instead of calling a low numeric score high-ranking.
- Reduced the most compressed display typography, added restrained surface depth and gradients,
  clarified active navigation, and softened card hover motion without changing the information
  architecture, API behavior, profile workflow, or stored data.
- All 27 frontend tests and the production Vite build passed. A clean Docker image built successfully,
  the PostgreSQL-backed local application reported `UP`, and Chrome visual checks passed for the
  first-visit guide, profile setup hero, and populated dashboard at the desktop viewport.
- Commit `5b8dacf` passed the GitHub test/deploy gate and is live on Render. The polished first-visit
  setup page was verified in desktop Chrome against the new Aiven-backed deployment.

## HACKATHON-01 — submission preparation and live verification (2026-09-29)

- HACKATHON-UI-01 subsequently approved and locally completed: added `AiEvidence.jsx` and six
  rendering tests, integrated evidence into featured/ranked/source cards, and styled disclosures.
  All 27 frontend tests and Vite build passed. Chrome production-bundle preview verified labels,
  displayed explanations, query rationale, keyboard operation and focus. Public deployment remains
  pending; see `HACKATHON_AI_EVIDENCE_UI.md` for acceptance and review details.
- One synthetic-workspace Find Jobs run (50) returned HTTP 200 / COMPLETED after 92.094 seconds.
  Adzuna and Jooble each fetched one page and 20 records; both sources completed normalization and
  scoring without a reported failure.
- Adzuna source evidence reports `LLM_NEBIUS` planning with a rationale retaining the existing
  query. Jooble reports deterministic planning. The post-run dashboard includes an additional
  NVIDIA-scored job (3418, score 78). This is live integration evidence, not relevance evaluation.
- `HACKATHON_ACCEPTANCE_2026_09_29.md` records the evidence and limitations. The request is still
  synchronous, so no asynchronous-response or latency SLO completion is claimed.
- Prepared `HACKATHON_SUBMISSION.md`, `HACKATHON_DEMO.md`, and README judge/inference guidance.
  License publication, video recording/upload, final Devpost completion, and final submission remain
  pending. The existing Devpost JobLens draft was located (2/5 steps); no saved field update has
  yet been verified.
- Source review found that React cards omit the API's score provenance/summary and query-plan
  provenance/rationale fields. Drafts distinguish API evidence from what the UI currently shows.
  No UI fix was bundled into submission documentation.
- Owner selected Apache 2.0. Added canonical Apache license text as `LICENSE`, README attribution
  and third-party scope clarification, and Maven license metadata. GitHub publication/detection
  remains pending; this does not claim a third-party dependency license audit.
- The September 18 acceptance record remains owner-created/untracked and unchanged. Its cache and
  fuzzy-step evidence supersedes older historical statements that those live checks were pending.

## INTRO-01 — brief welcome popup (2026-09-17)

- Completion recheck on 2026-09-17: current implementation `7b65be8` passed full
  `./mvnw clean verify` (215 Java tests, 21 frontend tests, zero failures/errors/skips), including
  PostgreSQL 17/Flyway V35, production frontend build and executable `target/joblens.jar` packaging.
  Spotless and diff checks passed. The initial sandbox run lacked Docker access; the authorized
  rerun passed. PR #2 is merged as `4f2b436`; GitHub workflow `35120060483` passed its tests and
  Render deployment submission. This does not establish the older AI/provider live acceptance.
- Owner request: a short, smooth introduction explaining the steps to follow. Acceptance:
  three concise steps, dismissible on first visit, remembered dismissal, and manual reopening.
- Added `QuickGuide.jsx`, mounted once in the SPA shell, with matching dark/lime styling in
  `styles.css`. The native dialog supplies modal focus containment; Escape, close and the primary
  button dismiss it, returning focus to Quick guide. Entry/exit animations take 240/180 ms;
  reduced-motion preferences disable animation. The layout is width- and height-constrained.
- Only a versioned seen flag is stored in browser localStorage, with a storage-unavailable fallback.
  No profile activation, backend, provider, API, database or consent behavior changes. Rollback is
  removal of the component mount and its styles; no migration required.
- Verified production frontend build, all 21 existing frontend tests, all 3 dashboard controller
  tests, and diff whitespace check. Initial Maven sandbox run could not write the dependency cache;
  the authorized rerun passed (existing JVM class-sharing notice only).
- Chrome preview verified appearance, initial opening, primary-button dismissal, persistence after
  reload, reopening, keyboard navigation, Escape dismissal and focus restoration. Preview has no API backend, so its underlying dashboard
  correctly shows the existing unavailable state; this is not end-to-end discovery acceptance.
- Local UI change only; deployment and full backend regression are outside this change's evidence.

## Current Environment

| Item           | Status      | Evidence                                                            |
| -------------- | ----------- | ------------------------------------------------------------------- |
| macOS          | COMPLETE    | Development machine verified                                        |
| Apple Silicon  | COMPLETE    | Architecture reported as `aarch64`                                  |
| Java 21        | COMPLETE    | Temurin 21.0.12.1 verified for the shell and Maven                  |
| Maven          | COMPLETE    | Maven Wrapper 3.9.16 verified on Java 21.0.12.1                     |
| Maven Wrapper  | COMPLETE    | `mvnw`, `mvnw.cmd`, and `.mvn/` present                             |
| Git            | COMPLETE    | Repository initialized on `main`; baseline commit exists            |
| IntelliJ IDEA  | COMPLETE    | Repository opened and accessible to Codex                           |
| Docker Desktop | COMPLETE    | Docker 29.7.2 server verified on `desktop-linux`                    |
| PostgreSQL     | COMPLETE    | PostgreSQL 17.11 container healthy; readiness and SQL verified      |

## Framework Baseline

* Java: 21
* Spring Boot: 4.1.1
* Build tool: Maven
* Packaging: Jar

### Spring Boot Version Deviation

The original JobLens specification requested a stable Spring Boot 3.x release.

The generated project currently uses:

`Spring Boot 4.1.1`

This is a deliberate recorded deviation.

Compatibility must be validated incrementally.

Do not change the Spring Boot version unless explicitly requested.

## Current Dependencies

The generated project currently contains:

* Spring Boot Actuator
* Spring Batch
* Flyway
* Spring JDBC
* Thymeleaf
* Validation
* Spring Web MVC
* PostgreSQL JDBC driver
* Spring Boot DevTools
* Spring Boot test starters for the selected components

## ADZUNA-502-01 and PR1-REVIEW-01 follow-up (2026-09-16)

- Owner reported deployed Adzuna 502 being classified as non-retryable and authorized PR merge.
  Added 502/504 to the existing bounded retry policy; credentials/client errors remain terminal.
  Mock HTTP tests verify recovery for both statuses and exhaustion after exactly two 502 attempts.
- SonarCloud reanalysis confirmed all seven original issues were cleared, then found three in the
  newly pushed fuzzy fix. Widened company-score addition to long, extracted the nested employment
  ternary, and isolated the rollback test's throwing call. Existing fuzzy parity tests remain green.
- Full verification passed: 215 Java tests, 21 React tests, zero failures/errors/skips, PostgreSQL 17
  and Flyway V35. Formatting applied and diff check passed. Remote recheck/merge tracked separately.

## PR1-REVIEW-01 — review findings and test warnings (2026-09-16)

- Read PR #1: no human reviews or inline threads; SonarCloud reported seven open findings.
- Resolved four S1192 duplicated-literal findings with constants in `QueryPlanningRepository`
  and `NebiusChatCompletionClient`, and three S5778 findings by constructing test inputs outside
  exception-assertion lambdas in `QueryPlanningClientTests`. SQL bindings and HTTP payloads retain
  their existing values; no schema or runtime behavior change is intended.
- Closed each real ONNX test model in `OnnxTextEmbeddingModelTests` using `@AfterEach`, removing
  leaked-model warnings. Configured Surefire to attach the managed Mockito agent at JVM startup,
  removing self-attachment warnings while preserving additional `argLine` options.
- Verification: full `./mvnw clean test` passed 212 Java and 21 React tests against PostgreSQL 17,
  Flyway V35; Spotless and `git diff --check` passed. Initial sandboxed verification failed because
  Docker access and agent attachment were restricted; the authorized full rerun passed.
- No compiler warnings appeared in the successful run. Expected negative-test warnings, SpringDoc
  endpoint notices, ONNX CUDA availability notice on the CPU host, and JVM class-sharing notice
  remain; these are not hidden or used to disable required infrastructure.
- SonarCloud remote reanalysis remains to be checked after updating the feature branch. This work
  does not merge PR #1 or resume deployment/live acceptance. No coverage instrumentation was added;
  SonarCloud's reported 0% new-code coverage remains a reporting gap despite passing tests.

## Current Verification Summary

- Implementation baseline: AI-RANK-01, QUERY-PLAN-01 and FUZZY-DEDUP-01 on the feature branch.
- Latest full behavioral suite: `./mvnw clean test`, 212 Java tests and 21 React tests, 0 failures,
  0 errors, 0 skipped, recorded on 2026-09-16 (Singapore).
- Database baseline: PostgreSQL 17 with Flyway V35 verified from clean Testcontainers.
- Release metadata: JobLens V1 development artifact `1.0.0-SNAPSHOT`; Maven packaging and Docker
  image construction verified on 2026-09-04.
- R1.1 React surface completion, S0.1 Discovery Execution Safety, and the assisted multi-market
  onboarding follow-up are verified. This does not pass the authenticated private-beta or
  public-launch gates.

### FUZZY-DEDUP-01 local verification (2026-09-16)

- Owner approved the fuzzy fix, live NVIDIA acceptance and query-planning merge/deployment together.
- Prepared text features and exact inverted candidate indexes preserve fuzzy-v1 semantics. An
  independent copy of the original calculator verifies pair/score parity across diverse fixtures.
- CPU comparison no longer holds a database transaction. Groups of 25 left jobs reconcile in
  short, row-locked transactions with a persisted restart cursor and chunk-scoped stale cleanup.
- PostgreSQL tests cover rollback, retained prior chunks, restart, stale cleanup and idempotence.
  The sparse 5,000-job synthetic candidate-index test satisfies its 10-second bound; the two index
  tests together took 0.643 seconds in the focused run. Dense corpora can still yield quadratic output.
- Full Maven build passed in 42.403 seconds: 212 Java and 21 React tests, no failures/errors/skips;
  Spotless formatting and `git diff --check` passed. Live acceptance remains pending deployment.
- Added `CODEBASE_INDEX.md` and read-first instructions for subsequent sessions. No secrets indexed.
- Shipping paused at the owner's request: implementation committed locally as `69df31c`, not pushed.
  GitHub PR #1 remains open at `e51cab2`; main remains `ca6f6b1`. No new deployment or live acceptance
  is claimed. `SESSION_HANDOFF.md` records the exact resume point and outstanding checks.

### AI-RANK-01 NVIDIA-on-Nebius primary scoring (2026-09-14)

- Added a seventh, non-transactional `nvidiaScoringStep` after deterministic scoring in both
  `jobIntelligenceJob` and `findJobsJob`.
- Added an OpenAI-compatible Nebius Token Factory client with bearer authentication, timeout and
  output-token limits, untrusted-job-text instructions, bounded input, and strict output validation.
- Added Flyway V34 persistence for versioned successful scores and sanitized provider attempts.
  Successful results are cached by candidate facts/profile version, normalized content hash, model,
  and prompt version.
- Kept `universal-v2` mandatory as shortlist input and fallback. The dashboard prefers a current
  NVIDIA score only when one exists and exposes `scoring_source`, confidence, and score summary.
- The feature is disabled by default and starts safely without credentials. Live activation still
  requires `NEBIUS_API_KEY`, a current NVIDIA `NEBIUS_MODEL`, and explicit enablement.
- Verified with provider-stub tests, pipeline integration tests, dashboard fallback/primary-score
  tests, clean PostgreSQL migration, and the full Maven/frontend suite. No live Nebius request was
  made because credentials and a current model ID have not been supplied.
- Committed as `316a1e3`; warning cleanup followed as `65604e1`. GitHub Actions run
  `34865930435` passed its full test gate and triggered Render deployment
  `dep-dak1lf8jo6nc73b5evpg`. That deploy became live and `/actuator/health` returned `UP` on
  2026-09-15.
- Deployment proves the default-off/fallback runtime starts safely; it does not prove live NVIDIA
  inference. Live acceptance remains open until runtime-only Render values are supplied and one
  bounded request, persisted score, cache reuse, dashboard source, and fallback are inspected.

## Required Build Milestones

| #  | Milestone                                        | Status      |
| -- | ------------------------------------------------ | ----------- |
| 1  | Environment verified                             | COMPLETE    |
| 2  | Spring Initializr project generated manually     | COMPLETE    |
| 3  | Generated application compiles and starts        | COMPLETE    |
| 4  | PostgreSQL starts through Docker Compose         | COMPLETE    |
| 5  | Flyway and Spring Batch metadata tables verified | COMPLETE    |
| 6  | CSV search-profile import job works              | COMPLETE    |
| 7  | Failed CSV import and restart demonstrated       | COMPLETE    |
| 8  | One real internet job source works               | COMPLETE    |
| 9  | Raw postings stored idempotently                 | COMPLETE    |
| 10 | API pagination and restart work                  | COMPLETE    |
| 11 | Normalization works                              | COMPLETE    |
| 12 | Skill extraction works                           | COMPLETE    |
| 13 | Duplicate detection works                        | COMPLETE    |
| 14 | Candidate scoring works                          | COMPLETE    |
| 15 | Lifecycle and follow-up generation work          | COMPLETE    |
| 16 | Weekly market insight works                      | COMPLETE    |
| 17 | Dashboard works                                  | COMPLETE    |
| 18 | Integration tests pass                           | COMPLETE    |
| 19 | Dockerized application works                     | COMPLETE    |
| 20 | README and interview demonstration complete      | COMPLETE    |
| 21 | Anonymous workspace onboarding works             | COMPLETE    |
| 22 | UI-managed source definitions work               | COMPLETE    |
| 23 | Adzuna, optional Jooble, and automatic Greenhouse enrichment work | COMPLETE    |
| 24 | One-click restartable Find jobs workflow works   | COMPLETE    |
| 25 | Workspace ownership and isolation work           | COMPLETE    |
| 26 | Workspace resume skill review works              | COMPLETE    |
| 27 | Lifecycle and follow-up Thymeleaf controls work  | COMPLETE    |
| 28 | Source health and run observability works       | COMPLETE    |
| 29 | Public Lever posting source works               | COMPLETE    |
| 30 | Normalized multi-market preferences work        | COMPLETE    |
| 31 | Resume validation and simplified setup work     | COMPLETE    |
| 32 | Inclusive profile intelligence works            | COMPLETE    |

## Verified Evidence

### Java

Java 21 is installed and active for repository commands.

Verified shell runtime:

`Temurin 21.0.12.1`

Verified Maven runtime:

`Java version: 21.0.12.1, vendor: Eclipse Adoptium`

### Maven Compilation

The following command was executed during the configuration-baseline milestone:

```bash
./mvnw clean compile
```

Observed result:

Compilation completed successfully before the test application context started.

The compiler reported `release 21` and compiled the main and test sources.

### Configuration Baseline

The application configuration now externalizes PostgreSQL datasource settings through environment variables:

```properties
spring.datasource.url=${JOBLENS_DB_URL:jdbc:postgresql://localhost:5432/joblens}
spring.datasource.username=${JOBLENS_DB_USERNAME:joblens}
spring.datasource.password=${JOBLENS_DB_PASSWORD:}
spring.batch.job.enabled=false
```

`.env` is ignored by Git.

Verified with:

```bash
git check-ignore .env
```

Observed output:

```text
.env
```

`.env.example` exists with safe local PostgreSQL placeholder values.

`compose.yaml` defines PostgreSQL 17 with a named volume and readiness healthcheck. An ignored `.env` supplies local development settings.

Docker 29.7.2 and Compose v5.4.0 are installed. `docker info` verified the Docker Desktop server, and `docker compose ps` reported the PostgreSQL container healthy.

`pg_isready` reported accepting connections. A real `psql` query returned database `joblens`, user `joblens`, and PostgreSQL 17.11.

Flyway is the single schema owner. Migration `V1__create_spring_batch_metadata.sql` uses the Spring Batch 6.0.5 PostgreSQL schema. This is required because Spring Boot 4.1 no longer exposes the former `spring.batch.jdbc.initialize-schema` configuration.

Direct PostgreSQL inspection verified Flyway history version 1 and all six Spring Batch metadata tables.

### Git Diff Check

The following command was executed after the configuration-baseline edits:

```bash
git diff --check
```

Observed result: command completed successfully with no output.

### Git Baseline

The repository has been initialized with Git on branch:

`main`

Initial baseline commit:

`d5c013c - Initialize JobLens project`

This commit represents the generated application plus `AGENTS.md` before application configuration work begins.

## Early CSV Milestone Test Evidence

The following command was executed against the local PostgreSQL container:

```bash
./mvnw test
```

Observed result after the CSV import milestone: `BUILD SUCCESS`; 12 tests run, 0 failures, 0 errors.

The context test verified HikariCP connection creation, Flyway validation/migration, Batch repository bean creation, and application-context startup against PostgreSQL.

The application was also started with `./mvnw spring-boot:run`. Tomcat listened on port 8080 and `GET /actuator/health` returned:

```json
{"groups":["liveness","readiness"],"status":"UP"}
```

## Early Repository State Snapshot

Files present at that checkpoint included:

```text
AGENTS.md
BUILD_PROGRESS.md
.env.example
compose.yaml
pom.xml
mvnw
mvnw.cmd
.mvn/
src/main/java/com/ankit/joblens/JoblensApplication.java
src/main/resources/application.properties
src/test/java/com/ankit/joblens/JoblensApplicationTests.java
```

At that checkpoint, `application.properties` contained:

```properties
spring.application.name=joblens
spring.datasource.url=${JOBLENS_DB_URL:jdbc:postgresql://localhost:5432/joblens}
spring.datasource.username=${JOBLENS_DB_USERNAME:joblens}
spring.datasource.password=${JOBLENS_DB_PASSWORD:}
spring.batch.job.enabled=false
```

The application then contained `searchProfileImportJob` and `searchProfileImportStep`.

Flyway migrations V1 and V2 were applied. V2 owned the `search_profile` and
`search_profile_rejection` business tables.

No external job-source integration had been implemented at that early checkpoint.

## Current Milestone

The owner selected **D3 Free Demo Deployment** on 2026-09-10 and directed that it complete before
further product work. Requirement `D3-DEMO-DEPLOY-01` is bounded in
`D3_FREE_DEMO_DEPLOYMENT.md`: build the existing modular monolith reproducibly, deploy one free
Singapore Render web service backed by one free Singapore Neon PostgreSQL 17 database, verify remote
health/UI/database behavior, and document rollback and migration seams. The environment is explicitly
limited to synthetic or redacted data and does not pass the authenticated private-beta or S6 gates.

D3 local release evidence on 2026-09-10: `./mvnw clean test` passed **138 Java tests plus
12 React/Vitest tests**, with 0 failures, 0 errors, and 0 skipped; fresh PostgreSQL 17
Testcontainers applied Flyway V1–V26. `spotless:check` and `git diff --check` passed. A clean
multi-stage Docker build produced a 167,668,389-byte image whose runtime is the non-root `joblens`
user and contains Java 21 and `/app/app.jar`, but no Maven, Node, or build workspace. Under the exact
Render Free limits of 512 MB and 0.1 CPU, the container applied the existing schema, reached `UP`,
served `/setup` and both hashed assets with HTTP 200, emitted a `Secure; HttpOnly; SameSite=Lax`
workspace cookie, and used approximately 240 MB at idle. The measured cold start was 193 seconds.
The Render CLI v2.22.0 download matched its published SHA-256 and parsed the Blueprint command, but
Render requires an authenticated workspace for schema, semantic, and conflict validation. D3 remains
open pending that workspace validation, a fresh Neon deployment, and externally observed HTTP and
database evidence.

D3 remote smoke evidence on 2026-09-10: the authenticated Render workspace created service
`joblens-demo` (`srv-dahcds6q1p3s73ec8i5g`, Singapore, Docker runtime, Free plan, manual promotion,
`/actuator/health` health check, `autoDeploy=false`) from `github.com/2309ankit/joblens` branch
`main`, wired to a fresh owner-created Neon Free PostgreSQL 17 database in
`ap-southeast-1`/Singapore over a TLS JDBC URL supplied only as Render environment variables. Deploy
`dep-dahcdsuq1p3s73ec8kv0` of commit `c1fd772` reached `live` status. Remote Flyway logs show
`Successfully validated 26 migrations` followed by `Successfully applied 26 migrations` against the
fresh Neon schema, with no manual schema edits or seed data. `https://joblens-demo.onrender.com/actuator/health`
returned HTTP 200 `{"status":"UP"}`; `/setup` returned HTTP 200 and served both content-hashed assets
(`index-DnzkfvgI.js`, `index-BLcOZmRq.css`, matching the local build); the response issued the
anonymous workspace cookie with `Secure; HttpOnly; SameSite=Lax`. `/api/source-boards` and
`/v3/api-docs` each returned HTTP 200, confirming live database read connectivity end to end. Render
application logs for the deploy window show no `ERROR`-level entries; the only warnings are the
expected SpringDoc default-enablement notices. D3 acceptance criteria 1–5 are now satisfied by this
remote evidence; criteria 6 (operator runbook) and 7 (local test/build evidence) were already
recorded above. D3 is complete.

D3 post-deployment incident fixes on 2026-09-10: the live Render service was missing
`ADZUNA_APP_ID`, `ADZUNA_APP_KEY`, and `JOOBLE_API_KEY` (never declared in `render.yaml`, omitted from
the original creation script), causing immediate `MissingJobSourceCredentialsException` failures.
Fixed by setting all three via the Render API; a plain `restart` did not apply them (confirmed by two
failed retries against the running container), so a full `render deploys create` of the already-live
commit was required. Separately, Adzuna/Jooble queries generated as role name plus up to two
AND-joined skills (e.g. `"Backend Engineer Apache Camel IBM MQ"`) can legitimately return zero live
results; this was reproduced identically in the local Testcontainers database before any code change,
ruling out a Render-specific defect. Fixed in commit `45391a6`: `JobDiscoveryTasklet` now retries an
empty first-page search with progressively fewer trailing terms (up to two extra attempts), gated by a
new `JobSourceClient.supportsQueryBroadening()` flag (`true` for Adzuna/Jooble only; Greenhouse/Lever
already OR-match locally and are unaffected). The clean suite passed with 145 Java tests (138 baseline
plus 4 `QueryBroadeningTests` and 3 new `JobDiscoveryIntegrationTests` cases) and 12 React tests, 0
failures; `spotless:check` and `git diff --check` passed. Fixing this uncovered that
`FindJobsIntegrationTests`'s shared static `MockWebServer` is not per-test-isolated: one test's missed
mock-response enqueue for the new retry cascaded into 5 unrelated test failures and 1 timeout
elsewhere in that file until its enqueue count was corrected. The local Docker image was rebuilt on
this commit and re-verified against a live local workspace with real Adzuna credentials: three
previously-`EMPTY` queries all broadened successfully and returned 17–20 real records each. Pushed to
`origin/main` and redeployed; Render deploy `dep-dahdeklg1s2s73c5n2h0` of commit `45391a6` is `live`
with `/actuator/health` reporting `UP` and no error-level logs since redeploy. A workspace-private
skill row literally named `AWS (S3` (unclosed parenthesis, `USER_DEFINED`) was also found in the local
database — left unfixed as likely bad manual test data; flagged for a future onboarding-data-quality
pass rather than fixed silently.

S0.2 Onboarding Correctness remains acceptance-open and is paused at its verified implementation
checkpoint. Before the pause, its bounded requirement set was
`BUG-M3-002`, `UX-M3-003`, `BUG-M3-004`, `BUG-ONBOARDING-03`, and `UX-ONBOARDING-04`: correct
evidence-backed résumé role suggestions, restore live role-catalogue search, add normalized optional
sector assistance, allow country-only search markets, and provide a progressively disclosed résumé
upload/review experience with measured deterministic keyword quality. S0.3 ranking semantics and
S1–S6 launch work remain excluded. Design and implementation evidence is in progress; no S0.2
completion claim has been made.

S0.2 implementation evidence on 2026-09-09: Flyway V26 adds the versioned
`joblens-sector-v1` catalogue, aliases, workspace-private additions, and an explicit country-wide
market representation. Catalogue input now resolves skill/role/sector aliases to canonical values;
React provides three debounced accessible catalogue editors with explicit custom paths and undo;
résumé evidence is progressively disclosed; and same-session review edits survive refresh without
storing file bytes or résumé text. Extractor `esco-deterministic-v4` rejects URL/contact noise,
records professional-summary evidence accurately, and restores hyphenated Front-end experience.
Adzuna omits its optional city filter for country-wide searches, while Jooble receives the required
country name derived from the validated source key.

Observed verification: the focused suite passed with **38 Java tests plus 11 React tests**. The clean
full suite passed on 2026-09-10 with **136 Java tests plus 12 React/Vitest tests**, 0 failures, 0
errors, and 0 skipped; fresh PostgreSQL 17 Testcontainers applied Flyway V1–V26. The four-profession redacted
engineering fixture measured 100% recall and 100% precision for its 14 expected explicit taxonomy
skills after first exposing and then correcting a contact-host false positive. Headless Chrome at
1440×1000 and 390×844 observed functional alias-backed role search, three labelled comboboxes,
collapsed evidence, optional country-wide location, same-session draft persistence, in-viewport
cards, and no horizontal overflow. The browser check changed temporary browser state only. The
packaged Compose app started against schema V26, reported `UP`, and exposed the sector endpoint in
OpenAPI.

Final self-review also corrected the catalogue combobox's Escape and custom-entry keyboard path:
Escape now removes the popup from the accessibility tree, and a private addition participates in the
same Arrow/Enter option sequence as catalogue matches. A focused React regression protects both
states. The owner follow-up caps long suggestion lists at 18rem with contained vertical scrolling;
Arrow-key navigation keeps the active option scrolled into view.

S0.2 is not yet marked complete and is not being extended by D3. Product-owner review of the redacted fixture expectations, a
representative PDF/DOC/DOCX parsing benchmark through the 5 MB boundary to set p95, and final
assistive-technology review remain required evidence. No ranking, identity, storage, or launch gap
was silently added.

The owner-approved **assisted multi-market onboarding follow-up** is complete for
`BUG-ONBOARDING-01` (the React setup submitted only the first configured country) and
`BUG-ONBOARDING-02` (hard-coded current location and unclear/incomplete advanced preferences).
`/setup` now loads, renders, adds, edits, removes, validates, and submits every normalized
`searchMarkets` row up to the existing ten-market limit. Blank, unsupported, and case-insensitive
duplicate rows receive product-safe messages; the backend no longer silently deduplicates a malformed
request. Saved preferences remain authoritative.

For a new profile, current location and the first editable search market use a visible deterministic
estimate: a supported browser time zone first, a supported browser language/region second, and
Singapore only as the labelled fallback. The user can rerun the browser estimate or replace any
value. No precise geolocation, external service, résumé-location claim, or automatic readiness
acknowledgement was added. “Where you live now” is visibly separated from “Places you want to
search,” and changing a desired country no longer changes current location. Preferred sectors are
visible with role intent; advanced preferences now accurately expose the optional provider-query
override, pages per source, employment type, and work arrangement with their defaults explained.

Observed evidence on 2026-09-08: `./mvnw clean test` passed with **130 Java tests** and **8 React/
Vitest tests**, 0 failures, 0 errors, and 0 skipped. Fresh PostgreSQL 17 Testcontainers applied Flyway
V1–V25. Focused tests cover the résumé-first empty state, two editable market rows, market
normalization, client/server duplicate rejection, blank-row API errors, and time-zone/language/
fallback location selection. Spotless and `git diff --check` passed. `./mvnw -q -DskipTests package`
and `docker compose build app` succeeded after the clean test lifecycle's expected absence of a
packaged JAR was corrected by running the package phase. The recreated local app reported `UP` and
served `index-DdhNRvf8.js` with `index-BG1Cp8qN.css`. Headless Chrome verified two removable market
rows at 1440×1000 and 390×844 with no horizontal overflow, in-viewport rows, distinct current/search
location labels, and all advanced controls present. The browser check changed client state only and
did not submit or modify profile data.

R1.1 **React surface completion** is complete. The owner-approved checkpoint now serves the React
bundle for all three primary workspace routes: `/dashboard`, `/setup`, and `/applications`.
`/setup` is an assisted activation flow: it reads a résumé, presents editable deterministic
suggestions, asks for one role and market, and preserves an explicit acknowledgement whenever
machine-readability review is required. `/applications` uses the existing workspace-scoped lifecycle
and follow-up APIs, including server-derived allowed next statuses. Legacy POST handlers remain only
as compatibility paths; their GET routes forward to the React bundle. Maven downloads a pinned
project-local Node runtime and uses the committed `frontend/package-lock.json`, then runs the Vite
build and Vitest suite as part of the normal build.

Observed evidence on 2026-09-08: `./mvnw clean test` passed with **120 Java tests** and **2 React/
Vitest tests**, including fresh PostgreSQL 17 Testcontainers applying Flyway V1–V24. The built artifact
contains the `/app/` React entry and hashed assets. `./mvnw -q spotless:check` and `git diff --check`
passed. This completes the UI migration scope; it is not evidence that JobLens V1 is ready for public
launch.

Observed evidence on 2026-09-07: `./mvnw clean test` passed with 115 Java tests and the React/Vitest
suite; clean PostgreSQL Testcontainers applied Flyway V1–V23. `./mvnw -DskipTests package` produced
`target/joblens.jar`, and `jar tf` confirmed `BOOT-INF/classes/static/app/index.html` plus hashed
JavaScript and CSS assets. `git diff --check` passed. No Flyway migration or processing behavior was
changed. This is a verified UI migration checkpoint, not evidence that JobLens V1 is launch-ready.

`BUG-R1-001` was fixed in the same checkpoint: profiles with no selected role and no keyword
override no longer produce empty outbound-search cards. `PortalSearchQueryPlanner` now emits no
query plan for absent intent and `PortalSearchLinkFactory` emits no links, so React omits the portal
section entirely. Regression tests cover the empty planner and link-factory paths. The React
dashboard was also redesigned as a responsive opportunity cockpit with visual job, source-run,
portal, market-insight, loading, error, and empty states; no provider, Batch, schema, or ranking
behavior changed. A clean `./mvnw clean test` passed on 2026-09-07 after this follow-up.

The subsequent UI polish replaces the hand-built sticky status pop-down with pinned `sonner` 2.0.8
notifications and uses pinned `lucide-react` 1.42.0 icons for the primary actions and state cues.
Both are frontend-only, lockfile-backed dependencies with no data, identity, provider, Batch, or
schema behavior. `./mvnw clean test`, `./mvnw -DskipTests package`, JAR asset inspection, and
`git diff --check` passed on 2026-09-07.

`BUG-R1-002` was found during local container verification: Vite emitted root-relative asset URLs
(`\`/assets/...\``) even though Spring publishes the dashboard bundle beneath `\`/app\``. Dashboard
HTML loaded but its JavaScript and CSS returned 404. The Vite base is explicitly `\`/app/\`` so the
generated bundle resolves to the published path; this is a packaging-path fix only.

`BUG-R1-003` corrected initial routing and browser-cache behavior. A new anonymous browser formerly
loaded the dashboard bundle before its API request discovered that onboarding was incomplete. The
server now resolves the workspace and redirects `/` or `/dashboard` to `/setup` unless a confirmed
candidate profile is linked to that workspace; confirmed workspaces still receive the React bundle.
The bundle entry routes are `Cache-Control: no-store`, while only content-hashed `/app/assets/*`
responses are public and immutable for one year. Focused route/cache tests, package inspection, and
local Docker HTTP checks observed the fresh-workspace `302 /setup`, entry `200 no-store`, and asset
`200 max-age=31536000, public, immutable` on 2026-09-07. The final clean
`./mvnw clean test` passed with 118 Java tests.

The next React-only visual iteration uses an original streaming-style browsing pattern: a featured
ranked role and keyboard/scroll-operable horizontal rails of the remaining role cards. It does not
use Netflix branding, imagery, or assets, and it preserves the existing workspace data, listing
links, save action, and explainable score. `./mvnw -DskipTests package`, `./mvnw test`, and
`git diff --check` passed on 2026-09-07.

S0.1 **Discovery Execution Safety** is complete and intentionally limited to `BUG-M3-001` (AI
Engineer zero integrated results) and `BUG-M3-005` (unsafe repeated-run handling and raw Batch error
leakage). V24 records the generated query and reconciled received/raw/normalized/sighted/scored
counts with the first zero stage. V25 adds the `STALE` product-run state. Find Jobs returns only a
product run ID/status/outcome, reconciles an existing active execution, blocks a same-process launch
race, and returns stable safe errors rather than framework details. A configurable 30-minute
no-update threshold identifies orphaned executions after process loss; restart first recovers the
orphan and then resumes the same checkpoints. Full distributed admission, leases, cancellation, and
live progress remain S2. S0.2 owns onboarding correctness; S0.3 owns cross-role ranking correctness;
S4 owns the former M3.3/M3.4 Job Explorer and feedback/calibration scope.

The controlled AI Engineer fixture persisted and requested `AI Engineer Machine Learning Python`
for Singapore, then reconciled one received, raw, normalized, sighted, and scored result. The Backend
Engineer control followed the same route. A legitimate empty provider response records
`PROVIDER_RESPONSE` as the first zero stage, and the React source card shows source, market, query,
and that empty explanation. This proves the JobLens query-to-score route for controlled input; it
does not retroactively claim that the earlier unretained ten-market live run was a provider outage.

D2 **JobLens V1 Engineering Standards** and D1 **Startup Requirements and Architecture Baseline** are
complete documentation baselines. M2.7 and D0 remain completed history. M3.1 intent/generated queries
and M3.2 role-aware ranking are implemented. Flyway V21 adds profile-version-owned
readability assessments, stable findings, acknowledgement state, and workspace-safe inspection.
`PRODUCT_REQUIREMENTS.md` now owns startup users, demand estimates, functional/non-functional
requirements, launch gates, and the implemented/partial/missing assessment. `SYSTEM_DESIGN.md`
translates that baseline into shared ingestion, private ranking, API/worker roles, real-time progress,
security, reliability, and scale decisions. Flyway V18 extends the existing profile-version model with categorized taxonomy,
workspace-private additions, and versioned deterministic suggestion evidence; V19 keeps private-skill
references cleanup-safe when a workspace is deleted; V20 adds a restartable, idempotent ESCO release
import and uncatalogued-term review artifacts.

M2.6 follow-up hardening keeps exact ESCO role labels in the reviewed profile while removing a
leading ICT taxonomy qualifier from provider and outbound-portal queries. PostgreSQL Testcontainers
verifies that `ICT account manager` remains the selected role while `account manager` is persisted
into the runnable India search profile.

Resume-review follow-up hardening rejects short lowercase taxonomy fragments such as `ski` and
`sing`, prevents rejected catalogue matches from reappearing as uncatalogued suggestions, and strips
trailing sentence punctuation from review terms. Catalogue suggestions reuse their existing category
and confidence evidence for deterministic grouping and ordering; each category reveals six entries
at a time. Preferred sectors are optional end to end. Country selection remains name-based, resets
the city/region field to the chosen country name on every country change, and visibly blocks
unsupported legacy codes instead of silently selecting a different country.

Adzuna follow-up diagnosis found that country routing was correct but relevance-sorted India API
results included expired advertisements dating back to 2022. Discovery now requests date order and a
configurable 30-day maximum age, landed lists omit older Adzuna rows, and listing opens preserve the
provider's exact documented `redirect_url`. The source-run UI and REST model expose country and
location so concurrent rows are visibly **ADZUNA — India (IN)** and **ADZUNA — Singapore (SG)**.
Changing confirmed markets deactivates the previous provider profiles and leaves only the newly
selected country profiles active. Verification on 2026-09-01: the live India API returned 3,343
date-filtered matches with current timestamps; the application rendered both Adzuna markets, omitted
known expired India rows, restored the exact provider URL for a recent India job, and returned the
country/location fields through REST. `./mvnw clean test` completed with 102 tests, 0 failures, 0
errors, and 0 skipped.

Documentation navigation is split by purpose: `PRODUCT_REQUIREMENTS.md` is the product/launch
contract, `SYSTEM_DESIGN.md` is the startup architecture, `SESSION_HANDOFF.md` is the resume point,
`ENGINEERING_STANDARDS.md` is the mandatory V1 engineering/review contract,
`NEXT_MILESTONES.md` is the selection index, `README.md` is the local operator runbook, and this file
remains the detailed evidence history.

`findJobsJob` executes discovery, normalization, skill extraction, exact duplicate detection, fuzzy duplicate analysis, and workspace candidate scoring as one restartable Spring Batch Job. Adzuna, optional Jooble, and Greenhouse sit behind `JobSourceClient`; provider JSON is stored before provider-specific normalization. Greenhouse is internally discovered and validated only from exposed official board URLs, rather than asking users for technical board tokens. Complex discovery and inspection SQL is externalized and uses `NamedParameterJdbcTemplate`.

## Next Observable Milestone

S0.1 and the assisted multi-market onboarding follow-up are complete. S0.2 Onboarding Correctness was
selected on 2026-09-09; S0.3 and S1–S6 remain queued. Authentication, privacy storage, distributed
run control, infrastructure, and service extraction remain outside this checkpoint.

Owner review on 2026-09-09 recorded, but did not select, three follow-ups: React role and sector
suggestions no longer provide the searchable assistance expected from the existing catalogues; the
dashboard orders its eligible top 25 by score but does not distinguish a qualified recommendation
from the best item in a weak result set; and résumé upload/review should become a premium,
progressively disclosed experience with immediate feedback, detailed evidence, and measured keyword
coverage. These are assigned to S0.2 (`BUG-ONBOARDING-03`, `UX-ONBOARDING-04`) and S0.3/
S4 (`UX-DASHBOARD-01`) in `SESSION_HANDOFF.md` and `NEXT_MILESTONES.md`. “Apple-like” records a
quality bar, not permission to copy Apple branding, assets, content, layouts, or trade dress.

## D2 JobLens V1 Engineering Standards Evidence

`ENGINEERING_STANDARDS.md` now defines the required trace from requirement or defect through design,
implementation, verification, review, and release decision. It records explicit standards for Java
and module ownership, PostgreSQL/Flyway, Spring Batch/asynchronous work, API/UI contracts,
security/privacy, dependencies, and evidence appropriate to each change type.

The standard also defines product, architecture, data/security, code, test, operability, and release
review gates; a V1 Definition of Done; and blocker/major/minor review severity. It makes clear that V1
is the release target, not an API-versioning decision or a claim of launch readiness. This was a
documentation/process milestone; no source code, schema, dependency, or runtime topology changed.

The product/version convention is now explicit: **JobLens** is the product name, **V1** is the first
release line, and Maven `1.0.0-SNAPSHOT` is the development artifact version. The packaged executable
uses the stable local path `target/joblens.jar` so Docker does not encode every maintenance version.
`./mvnw -q -DskipTests package` succeeded; its manifest reports `Implementation-Title: JobLens` and
`Implementation-Version: 1.0.0-SNAPSHOT`. `docker compose build app` also completed successfully
using the renamed artifact. No behavioral-test claim is made for this metadata-only change.

## V1 Documentation Consistency Review

The 2026-09-04 review found four documentation issues and corrected only those issues:

- the first CSV milestone's 12-test result and V1/V2 repository inventory were incorrectly headed as
  the latest/current state; they are now explicitly early historical snapshots;
- D2 was missing from the startup-order table despite being complete;
- the historical M3.3/M3.4 path competed with S0–S6; its remaining explorer/calibration scope is now
  mapped to S4 rather than presented as a second next milestone;
- the original S0 grouped unrelated discovery, onboarding, location, and ranking defects. It is now
  split into S0.1, S0.2, and S0.3, with only S0.1 selected.

At that earlier review point, S0.1 implementation had not started, and no bug was
claimed fixed by the review.

## D1 Startup Requirements and Architecture Evidence

The previous documents described one anonymous operator on a personal machine and treated identity,
storage and operations as optional extensions. Repository inspection on 2026-09-04 confirmed the
actual implementation: one Compose app, one PostgreSQL container, anonymous UUID-cookie ownership,
Actuator health, direct Batch launch paths, no Spring Security dependency, no SSE/WebSocket channel,
no rate limiter, no CI/CD or infrastructure as code, no managed backup/restore contract, and no
central metrics/tracing/logging stack.

The local database contained 14 workspaces, 1,528 raw postings, 1,527 normalized jobs, 22 search runs,
47 Batch executions, two applications, and 36 MB total size. These figures are recorded as functional
evidence only, not scale evidence. D1 establishes a year-one planning envelope of 50,000 accounts,
5,000 DAU, 750 peak sessions, 10,000 discovery commands/day, 200 API requests/second, two million
normalized jobs, and 25 million candidate sightings/score projections. No load claim is made.

At a median two roles, three markets, and three pages, the current isolated search model would make
about 180,000 provider page requests/day at that target before retries. D1 therefore fixes shared
query-fingerprint ingestion, provider budgets, and private candidate ranking as the target boundary.
It also defines API/worker runtime roles from one modular codebase, durable product commands/outbox,
SSE with polling fallback, authenticated account/RBAC requirements, 99.9% availability, p95 latency,
RPO/RTO targets, privacy controls, production operations, and gated service-extraction triggers.

The readiness matrix explicitly distinguishes verified foundation from launch blockers. This was a
documentation/analysis milestone: no runtime behavior, schema, dependencies, or deployment topology
was changed.

## M3.1 Intent and Generated Queries Evidence

Flyway V22 adds ordered, normalized target roles for profile versions and active candidates without
changing the immutable résumé suggestion evidence. A selected suggestion records its provenance;
manually added catalogue or workspace-private roles are equally valid search intent. The service
enforces one to three roles and preserves their primary, secondary, and exploratory order.

Normal setup no longer requires provider keywords. `role-intent-v1` generates one bounded natural
query per selected role and adds at most two confirmed skills from relevant catalogue categories. An
optional advanced override produces one explicit `OVERRIDE` query without changing target roles.
Queries persist per market with origin/version metadata, project to independent source profiles on
activation, render on setup before discovery, and are exposed at
`GET /api/candidate-profile/search-queries`. Existing definitions were backfilled as `legacy-v1` so
their active searches remain runnable. Internal candidate/workspace IDs are removed from normal setup
messages, ambiguous-term copy now explains why fragments were withheld, and the empty weekly-insight
instruction is hidden until aggregate data exists.

Verification on 2026-09-02: a fresh PostgreSQL 17 Testcontainer applied all 22 migrations; 11
workspace-onboarding integration tests and 2 provider-query planner tests passed. `./mvnw clean test`
completed with 108 tests, 0 failures, 0 errors, and 0 skipped. The Docker image was rebuilt and the app
container recreated; `/actuator/health` returned `UP`, Flyway reported V22, the local database
contained 25 backfilled role-intent rows and 8 legacy query rows, and the workspace-safe query endpoint
returned its per-market legacy plans.

## M3.2 Role-Aware Ranking Evidence

Flyway V23 introduces versioned database-owned calibration packs, role mappings, calibrated title and
skill signals, and candidate-private `job_role_score` / `job_role_score_reason` evidence. The
`universal-v1` policy scores every selected catalogue or workspace-private role across title,
confirmed skills, optional sectors, seniority, selected market and work arrangement, employment type,
salary availability, and freshness. Frontend, Backend Engineering, AI/ML, and Sales/Customer Success
are the first four overlays; an unmapped role such as Registered Nurse still receives the universal
policy rather than a lower-quality alternate algorithm.

Each job is evaluated independently against the candidate's one to three ordered target roles. The
highest result becomes the existing `job_score` projection and records its target role, universal
policy version, and optional calibration-pack version. All per-role scores and point-by-point reasons
are reconciled transactionally and idempotently. A missing calibrated core skill contributes a
visible zero-point reason but never filters the posting. Find-jobs and direct intelligence launches
include the ranking-policy version as an identifying parameter, so a future policy revision creates a
new logical Batch run. Job detail REST responses expose every role score and its reasons; dashboard
rows name the best target role and active overlay.

Verification on 2026-09-03: fresh PostgreSQL 17 Testcontainers applied all 23 migrations. Focused
tests covered Frontend versus Backend selection, AI/ML, Sales, Customer Success, the universal-only
Registered Nurse path, missing-core-skill behavior, per-role persistence/reason reconciliation,
idempotent reruns, and the existing Find-jobs restart path. `./mvnw clean test` completed with 111
tests, 0 failures, 0 errors, and 0 skipped. The Docker image was rebuilt and the app container
recreated; startup validated 23 migrations, `/actuator/health` returned `UP`, PostgreSQL reported
Flyway V23, and the four active version `1.0.0` overlays were `FRONTEND`, `BACKEND`, `AI_ML`, and
`SALES_CUSTOMER_SUCCESS`.

## Explainable ATS Readiness Advisor Evidence

`readability-v1` assesses only observable machine readability: contact details, standard headings,
plain job-title lines, employment dates, education, extraction quality, excessive length, suspicious
document signals, and DOCX tables/text boxes/headers/footers/drawings when package markup makes those
risks measurable. Findings persist with stable codes, severity, bounded evidence, remediation, and
score deduction. The 0-100 result is not candidate quality, employability, keyword fit, or a
proprietary ATS prediction.

Unsupported, corrupt, oversized, or unreadable files still fail. Other readable content is preserved
as a draft. `REVIEW_REQUIRED` activation is blocked until the current workspace acknowledges the
assessment; acknowledgement is idempotent and copied with a profile draft that retains the same
resume. `GET /api/candidate-profile/readiness` and
`POST /api/candidate-profile/readiness/acknowledgement` expose the current owned version, and setup
renders the findings and conditional acknowledgement control.

Research and the exact rule boundary are in `ATS_READINESS.md`. Official Greenhouse guidance grounds
measurable formatting risks, while Workable and SAP documentation grounds the structured fields that
resume parsers attempt to populate. Keyword alignment remains out of scope because it needs an
explicit role or job description.

Focused deterministic tests pass. PostgreSQL 17 Testcontainers applied all 21 migrations from an
empty schema; all 10 `WorkspaceOnboardingIntegrationTests` passed, including real generated PDF and
DOCX fixtures, persistence, acknowledgement enforcement, and workspace isolation. Final regression:
`./mvnw clean test` completed with 105 tests, 0 failures, 0 errors, and 0 skipped. The Docker image was
rebuilt and recreated after a stale V17 image was observed against the V21 database; startup now
validates all 21 migrations and the in-container actuator response reports `UP`.

## Inclusive Profile Intelligence Evidence

Flyway V18 adds categories and workspace ownership to the existing skill taxonomy, expands the global
seed across frontend, data, design, business, finance, marketing, sales, HR, operations, education,
healthcare, and engineering, and adds normalized roles/aliases. Partial unique indexes allow a shared
global term and independent workspace-private additions without exposing one workspace's custom terms
to another. Version-owned skill and role suggestion tables store bounded resume-line evidence,
matched terms, deterministic confidence, evidence source, and stable priority.

Resume acceptance remains structure-based and no longer rejects a valid resume because the catalogue
found zero skills. Matching loads the active PostgreSQL taxonomy and aliases once and scans each
document with a deterministic phrase automaton, selecting longest token-boundary matches. Skill
evidence records the actual matched term and line. Explicit competency terms that are not catalogued
are retained as reviewable suggestions; unsafe one-character terms (for example a naked `R`) are
rejected with evidence. Short lowercase taxonomy fragments up to four characters are also rejected
and cannot re-enter as uncatalogued candidates. Role suggestions distinguish `RESUME_HEADLINE`
(0.950), `RECENT_EXPERIENCE` (0.900), and
`RESUME_BODY` (0.600); these values order evidence and are explicitly not probabilities or factual
employment claims. Suggestions upsert by profile version and taxonomy identity, so replay is
idempotent. Forking an active profile copies the original evidence into the new draft.

The setup page replaces the full checkbox grid and comma-separated role field with searchable,
creatable chip editors. Detected skills remain removable selected chips; title suggestions require an
explicit add action. Custom skills and roles are normalized, deduplicated, and owned by the current
workspace. Global Batch skill extraction excludes private terms; scoring performs an explainable
candidate-specific boundary match so an activated custom skill can still contribute without leaking
into another workspace's derived data.

`ProviderCountryCatalog` is shared by validation, UI, and REST. It exposes human country names while
storing ISO alpha-2 codes and lists the integrated supporting sources. The catalogue uses the explicit
Adzuna market set plus the configured Jooble regional market; unsupported countries fail before an
unrunnable source profile can be activated. City/region remains free provider-facing text.

REST/Swagger inspection is available through:

* `GET /api/candidate-profile/intelligence`
* `GET /api/candidate-profile/skills/catalog?query=...`
* `GET /api/candidate-profile/roles/catalog?query=...`
* `GET /api/candidate-profile/countries`
* `POST /api/batch/taxonomy/esco/import?taxonomyVersion=1.2.1`

Focused tests cover frontend aliases and a recent-experience title, a nursing resume headline, a
valid DOCX culinary resume with zero known matches, evidence/confidence persistence, replay
idempotency, private custom term deduplication and isolation, country-name/provider capabilities,
unsupported-country rejection, REST fields, Thymeleaf chip/dropdown rendering, and live generated
OpenAPI paths. PostgreSQL 17 Testcontainers applied all 20 migrations from an empty schema. V20 was
added as a forward migration after V18 had been applied locally; no Flyway history repair or migration
rewrite was used.

Regression verification on 2026-08-31:

```text
./mvnw clean test
BUILD SUCCESS
Tests run: 97, Failures: 0, Errors: 0, Skipped: 0
```

The clean build used PostgreSQL 17 Testcontainers and applied all migrations through V20 from an
empty schema. `git diff --check` and Spotless verification pass; the conventional commit is pending
because this execution environment does not permit writes to `.git`.

## Profile Review and Lifecycle UI Evidence

`/setup` displays the canonical skill catalog and replaces only the current workspace's DRAFT skills. Editing an ACTIVE profile forks a new draft; the active candidate scoring skills remain unchanged until confirmation. Invalid and empty selections are observable request errors. The obsolete global seeded-profile resume editor was removed so browser profile changes consistently use workspace ownership.

`/applications` lists candidate-owned applications, exposes only policy-approved next statuses, runs the candidate-scoped follow-up Batch job, and completes owned reminders. Dashboard rows can save a discovered job or open its existing application. `applicationFollowUpJob` accepts an identifying candidate ID and deterministic application-history revision; unchanged state maps to the same completed JobInstance, while a new status history event creates a new JobInstance. Legacy direct operator launches without a candidate parameter retain global behavior.

Focused PostgreSQL Testcontainers evidence covers draft-before-activation skill edits, catalog validation, workspace isolation, candidate-scoped follow-up generation, no-change idempotency, changed-state reruns, failure rollback, and same-JobInstance restart. REST contract tests cover successful and invalid reviewed-skill updates.

Earlier verification on 2026-08-31: `./mvnw clean test` completed with 62 tests, 0 failures, 0 errors, and 0 skipped. The rebuilt Compose app returned health `200`; a fresh workspace received `302 /setup` from `/applications`; Swagger exposed the new profile and lifecycle descriptions; and a controlled candidate workspace rendered `/applications` with HTTP 200. The exact temporary workspace was removed after the render check.

## Workspace Onboarding and Find Jobs Evidence

`WorkspaceOnboardingIntegrationTests` proves two anonymous workspaces create independent candidate profiles and source projections, and that revising an active profile creates a new draft before superseding the prior version. `FindJobsIntegrationTests` proves all six steps complete, workspace sightings and candidate scores persist, identical identifying parameters are idempotently rejected after completion, and a controlled normalization failure restarts the same JobInstance without repeating the completed HTTP discovery step.

Greenhouse client and normalizer tests verify the official public `GET /v1/boards/{board_token}/jobs?content=true` contract, local keyword/location filtering, raw JSON hashing, and provider-specific normalization. No live Greenhouse board is claimed.

## Automatic Greenhouse Board Enrichment Evidence

Flyway V13 adds the shared `discovered_source_board` registry and workspace-scoped `workspace_source_board` visibility. Setup no longer asks a user to choose sources or enter a Greenhouse board token. A direct, HTTPS Greenhouse-hosted URL from an existing public source is parsed only for documented `job-boards.greenhouse.io/{board}` or legacy `boards.greenhouse.io/{board}` forms. The application does not follow arbitrary tracking redirects.

During `jobDiscoveryStep`, a detected board is registered idempotently, linked to the workspace's search definition, and projected into a one-page Greenhouse `search_profile`. Its generated profile ID sorts after the workspace's Adzuna profile, so the existing restartable tasklet fetches it in the same six-step Find-jobs execution. Successful public API access marks the board `VALIDATED`; a failed source fetch is persisted as `FAILED` with a reason. `GET /api/source-boards` provides workspace-scoped REST/Swagger inspection.

Focused PostgreSQL Testcontainers plus MockWebServer verification ran on 2026-08-31. One direct Greenhouse URL in a mocked Adzuna posting created an internal board record, fetched the Greenhouse board, stored two workspace sightings, normalized/scored both jobs, and marked `examplebank` `VALIDATED`. Existing restart coverage proved that a completed discovery step is not repeated after a controlled downstream normalization failure. The detector unit test covers current/legacy official URL forms and rejects tracking, lookalike, and malformed URLs.

Final verification on 2026-08-31: `./mvnw clean test` completed with 64 tests, 0 failures, 0 errors, and 0 skipped. `spotless:apply` and `git diff --check` completed without output. The rebuilt Compose application returned health `UP`; Flyway recorded V13 as successful; `/api/source-boards` returned `[]` for a new browser workspace; `/setup` rendered the token-free automatic-source explanation; and `/v3/api-docs` exposed the `Discovered source boards` tag and operation descriptions.

## Optional Jooble Source and Portal Link-out Evidence

Flyway V14 extends the existing source checks in `search_profile`, `source_fetch_run`, `raw_job_posting`, and `normalized_job` to permit `JOOBLE`. `JoobleJobSourceClient` uses Jooble's documented regional `POST /api/{apiKey}` search contract, persists each returned job as raw provider JSON with a SHA-256 payload hash, supplies page checkpoints to the existing restartable discovery tasklet, and retries only transient HTTP/network failures. `JoobleJobPostingNormalizer` deterministically normalizes title, company, location, snippet, employment type, update time, source link, and content hash.

Jooble is deliberately opt-in: an active workspace always projects Adzuna, and projects Jooble only when `JOOBLE_API_KEY` is present at confirmation time. This prevents an ordinary Find-jobs run from failing merely because the optional credential is absent. Adding the key requires an application restart and one save/confirm cycle to create the source profile. No live Jooble listing is claimed without a supplied regional key.

The dashboard also creates outbound LinkedIn and JobStreet Singapore search links from saved keywords and location. They open the public portals directly and neither scrape nor import portal data. Existing per-job **Open on source** handling also works for Jooble through the shared view-and-redirect endpoint.

Verification on 2026-08-31: focused MockWebServer tests covered Jooble request path/body, pagination, raw-hash preservation, missing-key failure, malformed response rejection, and normalization. PostgreSQL Testcontainers onboarding coverage confirmed that a configured key produces both `ADZUNA` and `JOOBLE` workspace source profiles. `./mvnw clean test` completed with 69 tests, 0 failures, 0 errors, and 0 skipped. `spotless:apply` and `git diff --check` completed without output. The rebuilt Compose app returned health `UP`, Flyway recorded version `14`, and `/setup` rendered the Adzuna/optional-Jooble explanation. No live Jooble request was made because no regional key was supplied for this verification.

## Portal Search Hub Evidence

The dashboard separates imported/scored discovery from outbound portal searches. A small
`PortalSearchLinkFactory` creates preference-filled official search URLs for LinkedIn, JobStreet
Singapore, SEEK Australia, and SEEK New Zealand. Thymeleaf renders the links in a dedicated **Search
more job portals** panel with an explicit warning that those results are not copied into JobLens or
scored. No portal credentials, scraping, result parsing, or provider impersonation were introduced.

`PortalSearchLinkFactoryTests` verifies provider order, region labels, LinkedIn query encoding, and
deterministic keyword-slug URLs for all three SEEK-family destinations. Final verification on
2026-08-31: `./mvnw clean test` completed with 70 tests, 0 failures, 0 errors, and 0 skipped;
`git diff --check` completed without output. The rebuilt Compose app returned health `UP`; a real
workspace dashboard render contained **Search LinkedIn — Singapore**, **Search JobStreet —
Singapore**, **Search SEEK — Australia**, and **Search SEEK — New Zealand**, with the expected
preference-derived SEEK URLs.

## Live Jooble Acceptance Evidence

The user added a Singapore regional API key only to ignored `.env`; verification checked presence and
length without printing the value. The Compose app was recreated, and the existing workspace's exact
preferences were resaved and confirmed through `/setup/preferences` and `/setup/confirm`. Profile
version 1 became `SUPERSEDED`, version 2 became `ACTIVE`, and active `ADZUNA` plus `JOOBLE` search
profiles were verified through SQL.

`POST /api/batch/find-jobs/run?businessDate=2026-08-31` completed as JobExecution 22 / JobInstance 19.
Adzuna and Jooble each completed three pages and reported 60 received records. Jooble produced 60 raw
JSONB landing rows, 60 normalized rows with source URLs, 60 workspace sightings, and 60 candidate
scores ranging from 14 to 50. Adzuna's 60 received records reconciled to 58 unique raw identities.

All six Find Jobs steps completed with zero rollbacks: discovery, normalization (118/118), skill
extraction (60/60), exact duplicates, fuzzy suggestions, and scoring (120/120). REST inspection of job
442 returned source `JOOBLE`; the dashboard rendered **Open on JOOBLE**; and the workspace view
endpoint returned `302` with an original `https://sg.jooble.org/desc/...` location. The key was never
logged, queried from the container, written to tracked files, or included in command output.

## Smart Portal Query Planner Evidence

`PortalSearchQueryPlanner` now derives three deterministic intentions from the confirmed workspace
profile. The primary search combines the first preferred role with up to two target sectors. The
second combines the alternate role, up to two technologies found in both the saved keywords and
confirmed resume skills, and the primary sector. Compound skills win over their contained aliases, so
`Spring Boot` suppresses the redundant `Spring`. The third query keeps the normalized saved keywords
as a broad fallback. A leading ESCO ICT qualifier is deterministically removed from every generated
query while the canonical selected role remains unchanged in the candidate profile.

`PortalSearchLinkFactory` translates each intention to provider-appropriate syntax. LinkedIn receives
quoted Boolean expressions using supported `AND`, `OR`, and parentheses plus the saved location.
JobStreet Singapore, SEEK Australia, and SEEK New Zealand receive concise keyword slugs. The dashboard
shows portal/region, intent, generated query, and action for all twelve links, keeping the algorithm
visible rather than hiding it inside a URL.

Focused tests verify the exact role/sector/technology plan, compound-skill selection, fallback,
LinkedIn encoding, provider grouping, and regional SEEK URLs. Final verification on 2026-08-31:
`./mvnw clean test` completed with 71 tests, 0 failures, 0 errors, and 0 skipped; `spotless:apply` and
`git diff --check` completed without output. The rebuilt Compose app returned health `UP`. The real
Singapore workspace dashboard rendered 12 **Open search** actions, four occurrences of each of the
three intent labels, and the expected visible primary LinkedIn query: `"Senior Java Developer" AND
("banking" OR "payments")`.

## Source Health and Run Observability Evidence

Flyway V15 adds new/changed/unchanged counters to `source_fetch_run` and an immutable
`workspace_search_source_run` snapshot owned by each workspace run. The snapshot is necessary because
a later idempotent raw upsert legitimately moves a landing row to its newest fetch run; historical run
evidence must not change with it. All reusable SQL remains externalized and is executed through
`NamedParameterJdbcTemplate`.

`GET /api/batch/find-jobs/runs/{runId}` exposes source profile, status, attempted and fetched
pages, received/new/changed/unchanged counts, raw/normalized/sighted/scored totals, and bounded redacted
failure text. The dashboard renders the same latest-run summary and a restart action. A mixed result is
reported as JobLens outcome `PARTIAL`, while Spring Batch truthfully remains `FAILED`; completed chunks
and source checkpoints stay committed. `POST /api/batch/find-jobs/runs/{runId}/restart` requires
workspace ownership, accepts product `FAILED` or `STALE` state, and resumes the same JobInstance.
Internal Batch IDs remain available to operator history but are not part of the normal workspace API.

Focused MockWebServer and PostgreSQL Testcontainers verification covered successful and empty sources,
new/changed/unchanged accounting, transient exhaustion, partial failure, immutable inspection,
workspace isolation, and restart of only the unfinished Greenhouse source without another Adzuna
request. Existing Adzuna client tests retain missing-credential and bounded transient-retry coverage.
The sanitizer test proves named secrets and Jooble key path segments are redacted.

Final verification on 2026-08-31: `./mvnw clean test` completed with 74 tests, 0 failures, 0 errors,
and 0 skipped. Flyway applied all 15 migrations to fresh PostgreSQL 17 Testcontainers databases;
`spotless:apply` and `git diff --check` completed without errors.
The packaged Compose image was rebuilt and recreated; actuator health returned `UP`, PostgreSQL
reported Flyway `15:true`, and live `/v3/api-docs` exposed the owned run-detail and restart operations.

## Lever Public Posting Source Evidence

M2 adds one bounded ATS adapter after verifying Lever's official site-scoped public Postings API.
JobLens accepts only direct global `https://jobs.lever.co/{site}/...` URLs exposed by an existing
source, stores the detected site in the workspace board registry, and requests
`GET /v0/postings/{site}` with offset/limit pagination. It does not crawl boards, follow tracking
redirects, accept lookalike hosts, use applicant credentials, or assume the separate EU API contract.

Flyway V16 extends source constraints for `LEVER`. The adapter preserves each provider job as raw
JSONB with `site:id` identity and payload hash before `LeverJobPostingNormalizer` cleans HTML and maps
location, commitment, salary, workplace type, and official hosted URL. Search terms and location are
filtered locally because Lever's endpoint is site-scoped rather than global full-text search. Empty
filtered pages still advance provider pagination. Generic source-board detection retains separate
strict Greenhouse and Lever URL policies.

MockWebServer tests verify request shape, pagination offset, local filters, raw hashing, URL identity,
bounded transient retry, and malformed payload rejection. Unit tests cover strict board detection and
deterministic normalization. PostgreSQL Testcontainers runs the complete six-step Find-jobs pipeline
for a discovered Lever site and proves that a failed Lever page restarts without repeating the already
completed broad-source request. REST/job detail inspection includes both the broad and Lever source.

Final verification on 2026-08-31: `./mvnw clean test` completed with 80 tests, 0 failures, 0 errors,
and 0 skipped. Flyway applied all 16 migrations to fresh PostgreSQL 17 Testcontainers databases;
`spotless:apply` and `git diff --check` completed without errors. The packaged Compose image was
rebuilt and recreated; actuator health returned `UP`, PostgreSQL reported Flyway `16:true`, and live
OpenAPI described both Greenhouse and Lever board discovery.

## Normalized Multi-Market Preference Evidence

Flyway V17 introduces `workspace_search_target`, backfills every existing single market, links
workspace source profiles to their target, and removes country/location ownership from the parent
search definition. Country codes, nonblank locations, priority, identity, and the ten-market limit
are constrained. Targets are activated/deactivated rather than packed into CSV, arrays, or JSON;
stable identities preserve the confirmed profile while a replacement draft is reviewed.

The backend retains one explicit country/location pair per market. Setup renders these as structured,
repeatable rows instead of exposing the serialized `CC | Location` representation. Confirmation creates a stable
Adzuna source profile per target and a Jooble profile only for the configured regional
`JOOBLE_COUNTRY_CODE`. Each source/market combination retains its own fetch run, page checkpoint,
failure, and restart state. Greenhouse and Lever enrichment carries the originating target and does
not recursively rediscover its own hosted URLs. Candidate scoring reads normalized confirmed targets
and emits reasons such as `Matched preferred market: Sydney, AU` instead of the previous hardcoded
Singapore message.

`GET /api/candidate-profile/preferences` exposes normalized markets through Swagger. Portal searches
now follow selected markets: LinkedIn for every target, JobStreet for Singapore, and the matching SEEK
site only for selected Australia or New Zealand targets. New unit and PostgreSQL Testcontainers tests
cover input validation/deduplication, normalized persistence, repeated-save idempotency, two-market
Batch fan-out, specific scoring explanations, market-aware portal links, and existing restart paths.

Final verification on 2026-08-31: `./mvnw clean test` completed with 84 tests, 0 failures, 0 errors,
and 0 skipped. Flyway applied all 17 migrations to fresh PostgreSQL 17 Testcontainers databases;
`spotless:apply` and `git diff --check` completed without errors. The packaged Compose image was
rebuilt and recreated; actuator health returned `UP`, Flyway reported `17:true`, the existing database
backfilled one unique normalized target with two active attached source profiles, `/setup` rendered
the multi-market instructions, and live OpenAPI exposed the normalized preference inspection API.

## Resume Validation and Simplified Setup Evidence

Resume acceptance now requires deterministic resume structure: readable content, known skills,
contact details or an explicit resume title, and multiple recognizable resume sections. Strong job or
interview-document language is rejected instead of treating a software requirement as a candidate
resume. Unit coverage includes a normal resume, a software interview requirement containing known
skills, and an unstructured skill document.

`/setup` is now a two-step workflow. After upload, one **Review and activate** form combines skill
review and preferences. The former technical market textarea is replaced with repeatable normalized
country/location rows, one current-city field is explicitly separated from desired job locations,
and provider-specific controls are grouped as advanced options. The combined service operation
updates the draft skills and preferences and activates the profile in one database transaction.
PostgreSQL Testcontainers coverage verifies the combined activation, candidate skills, normalized
targets, and independent source profiles.

Final verification on 2026-08-31: `./mvnw clean test` completed with 88 tests, 0 failures, 0 errors,
and 0 skipped. Spotless formatted the Java changes, and all 17 Flyway migrations applied to fresh
PostgreSQL 17 Testcontainers databases. The Compose image was rebuilt and recreated; actuator health
returned `UP`, the no-profile and draft-profile setup states rendered successfully, the structured
country/location controls and combined activation button were present, and live OpenAPI documented
the stronger resume validation. The exact synthetic workspace used for the draft render was deleted.

Final verification on 2026-08-30:

```text
./mvnw clean test
BUILD SUCCESS
Tests run: 62, Failures: 0, Errors: 0, Skipped: 0
Flyway migrations applied by integration tests: 12
```

## Dockerized Application Milestone

`Dockerfile` uses a multi-stage Java 21 build and runs the packaged jar as an unprivileged user. Compose starts the application after PostgreSQL becomes healthy and passes database configuration through environment variables. Verify with `docker compose build app && docker compose up -d` and `curl http://localhost:8080/actuator/health`.

Live Adzuna verification completed after credentials were supplied through the ignored `.env`: Docker Compose app health returned `UP`; JobExecution 17 / JobInstance 14 for `jobDiscoveryJob` completed successfully on 2026-08-30.

## Weekly Market Insights and OpenAPI Milestone

Flyway V9 adds `weekly_market_insight`, keyed by week and source. `weeklyMarketInsightJob` aggregates normalized postings into weekly job, company, remote-job, and average-salary metrics with an idempotent upsert. Launch it with `POST /api/market-insights/run?weekStart=YYYY-MM-DD` and inspect results with `GET /api/market-insights?from=YYYY-MM-DD&to=YYYY-MM-DD`.

Swagger/OpenAPI is available through springdoc at `/swagger-ui.html` and `/v3/api-docs`. The API metadata identifies JobLens and documents the REST surface generated from the controllers.

## Application Lifecycle and Follow-up Generation Milestone

Flyway migration `V8__create_application_lifecycle.sql` adds `job_application`, immutable `application_status_history`, and `application_follow_up`. PostgreSQL constraints enforce one application per candidate/job, supported lifecycle and follow-up states, ordered completion fields, and one generated follow-up per application/status-history/type/version identity.

Allowed transitions are explicit and forward-only: `SAVED → APPLIED → SCREENING → INTERVIEW → OFFER → ACCEPTED`, with supported active stages able to exit to `REJECTED` or `WITHDRAWN`. Terminal states cannot transition. Each successful command locks the application row, validates the effective date, updates the current projection, and appends an immutable history event in one transaction.

`applicationFollowUpJob` contains `applicationFollowUpGenerationStep`. Its identifying parameters are `businessDate` and `followUpVersion=follow-up-v1`; `failAfterApplications` is a non-identifying controlled-failure parameter. The tasklet locks eligible application rows and deterministically generates application check-in (+7 days), recruiter check-in (+5), interview thank-you (+1), or offer-decision (+3) actions. A later transition cancels obsolete open actions, while completed actions remain historical. PostgreSQL upsert preserves unchanged timestamps.

REST commands and inspection are available at `POST/GET /api/applications`, `POST /api/applications/{id}/transitions`, `GET /api/follow-ups`, `POST /api/follow-ups/{id}/complete`, and `POST /api/batch/follow-ups/run`. Complex lifecycle SQL is externalized under `src/main/resources/sql/lifecycle*` and uses `NamedParameterJdbcTemplate`. The shared SQL resource loader moved from the intelligence package into neutral `com.ankit.joblens.jdbc` support.

Three policy unit tests and three PostgreSQL Testcontainers integration tests verify allowed/forbidden transitions, deterministic action mapping, immutable history, applied dates, duplicate protection, stale-action cancellation, completion, no-op timestamp idempotency, transactional failure rollback, and `JobOperator.restart` creating a new execution for the same JobInstance. Full result: `./mvnw clean test` completed with `BUILD SUCCESS`; 52 tests, 0 failures, 0 errors, 0 skipped.

Manual verification applied Flyway V8, created application 1 for `MANUAL-FUZZY-1`, and transitioned it from `SAVED` to `APPLIED` effective 2026-08-21. JobExecution 13 / JobInstance 12 completed with read/write 1/1, one commit, and zero rollbacks; REST and SQL showed `APPLICATION_CHECK_IN`, due 2026-08-28. JobExecution 14 / JobInstance 13 reran unchanged state with one row and identical creation/update timestamps.

Historical limitation at that checkpoint: follow-up rules were deterministic code configuration and
the tasklet reconciled the full application set in one transaction. D1 supersedes the former
personal-scale assumption; chunking/partitioning must now be validated against the startup envelope.

## Explainable Fuzzy Duplicate Similarity Milestone

Flyway migration `V7__create_fuzzy_job_similarity.sql` adds `job_similarity`. It stores an ordered normalized-job pair, algorithm version, overall and per-dimension scores, explicit review decision, human-readable explanation, the two input content hashes, and an idempotent calculation timestamp. PostgreSQL checks constrain pair ordering, score ranges, hashes, decisions, and uniqueness per pair/algorithm.

`jobIntelligenceJob` now runs `fuzzyDuplicateDetectionStep` after exact clustering and before scoring. Exact-cluster pairs are excluded. Remaining pairs are blocked by significant title-token overlap, exact normalized company, or title trigram similarity before deterministic calculation. `fuzzy-v1` weights title 40, description 25, company 20, location 10, and employment 5; missing optional dimensions are removed from the effective denominator. The default stored threshold is 75 (`POSSIBLE_DUPLICATE`) and the `LIKELY_DUPLICATE` threshold is 90. Both are environment-configurable.

The stored result is an explainable review suggestion, not a probability, hidden-employer assertion, or automatic cluster merge. Reconciliation removes stale pairs, preserves `calculated_at` on a no-change run, and updates it only when inputs or calculated output change. The tasklet is transactional. Controlled `failFuzzyDetection=true` throws after reconciliation so tests prove rollback; `JobOperator.restart` then creates a new execution for the same JobInstance without replaying completed normalization, skill, or exact-detection steps.

REST inspection is available through:

* `GET /api/duplicates/similarities` with optional `decision` and `minimumScore`
* `GET /api/duplicates/similarities/{id}`
* the `similarityMatches` field on `GET /api/jobs/{id}`

Complex and reused duplicate SQL is now externalized below `src/main/resources/sql/duplicate` and `sql/duplicate-query`. Small repository classes load these statements and use `NamedParameterJdbcTemplate`, giving collection expansion and readable named parameters without introducing JPA. Existing simple positional and batch-oriented code can continue using `JdbcTemplate`; a repository-wide mechanical rewrite was deliberately avoided.

Automated verification added four calculator unit tests and three PostgreSQL Testcontainers integration scenarios. They cover candidate blocking, dimensional scoring, optional-field reweighting, ordered-pair validation, exact-pair exclusion, unrelated-row exclusion, REST fields and filters, stale-result cleanup, timestamp idempotency, transactional rollback, and same-JobInstance restart. Final command:

```bash
./mvnw clean test
```

Observed result: `BUILD SUCCESS`; 46 tests, 0 failures, 0 errors, 0 skipped. Flyway applied all seven migrations against PostgreSQL 17.11.

Manual verification used two controlled Adzuna-shaped raw rows. JobExecution 11 / JobInstance 10 completed all five intelligence steps. SQL and REST returned one `fuzzy-v1` pair, `MANUAL-FUZZY-1` to `MANUAL-FUZZY-2`, with overall score 84.19, title 78.60, description 71.00, company/location/employment 100.00, and `POSSIBLE_DUPLICATE`. The fuzzy step reported read 3/write 1/rollback 0. JobExecution 12 / JobInstance 11 reran unchanged input and retained the original `calculated_at`, proving no-op persistence idempotency.

Files introduced for this milestone include:

* `V7__create_fuzzy_job_similarity.sql`
* fuzzy similarity domain/calculator/tasklet and controlled-failure types
* duplicate detection and query repositories plus `ClasspathSql`
* duplicate SQL resources under `src/main/resources/sql/`
* `FuzzySimilarityCalculatorTests`

Historical limitation at that checkpoint: pair enumeration occurred in memory with cheap blocking.
D1 supersedes the former personal-scale assumption; database-side blocking/partitioning must be load
tested against the startup envelope. Thresholds and weights remain deterministic starting heuristics
that require reviewed calibration.

## Exact Duplicate Detection Milestone

Flyway migration `V6__create_exact_duplicate_detection.sql` adds `duplicate_cluster`, `duplicate_cluster_member`, and `duplicate_match_evidence`. Constraints enforce at least two members per persisted cluster, one canonical member, one cluster per normalized job, ordered evidence pairs, and the two allowed deterministic evidence types: `SOURCE_EXTERNAL_ID` and `NORMALIZED_CONTENT_HASH`.

`jobIntelligenceJob` now runs `exactDuplicateDetectionStep` after skill extraction and before scoring. The transactional tasklet loads normalized identities, computes connected components across exact source/external-ID and normalized-content-hash keys, chooses the lowest normalized-job ID as the stable canonical member, and reconciles clusters, memberships, and pair evidence. Obsolete clusters and evidence are removed when content changes. No-op reruns preserve creation, update, membership, and evidence timestamps.

The landing table already enforces unique `(source, external_job_id)`, so repeated provider sightings remain one raw/normalized identity rather than creating artificial duplicate rows. The exact detector still models that key as an edge and persists `SOURCE_EXTERNAL_ID` evidence if multiple normalized identities can contain it in a future schema. Under the current schema, distinct members normally carry `NORMALIZED_CONTENT_HASH` evidence.

REST inspection is available through `GET /api/duplicates`, `GET /api/duplicates/{id}`, and the `duplicateCluster` field on `GET /api/jobs/{id}`. Detail responses contain canonical/member fields and exact pair evidence. Fuzzy scores or implied employer relationships are not produced.

PostgreSQL Testcontainers verification expanded `JobIntelligenceIntegrationTests` from 7 to 10 tests. The three new scenarios verify exact hash grouping, one canonical member, persisted evidence, REST reads, exclusion of unique rows, no-op timestamp idempotency, changed-content cluster cleanup, transactional failure rollback, and `JobOperator` restart using the same JobInstance while completed normalization/skill steps are not replayed. Targeted result: 10 tests, 0 failures, 0 errors, 0 skipped.

Manual local verification applied Flyway version 6 and ran JobExecution 9 / JobInstance 8 to `COMPLETED`. Two controlled raw postings normalized to hash `ec0dc8cc0d271b255c5dcce9c7d27234a8ef152178f7ff36d065d90987b1729f`; SQL showed cluster `exact:v1:3`, canonical job 3, two memberships, and one `NORMALIZED_CONTENT_HASH` evidence row. Batch metadata showed duplicate-step read/write 3/2, one commit, and zero rollbacks. `GET /api/duplicates` and `GET /api/duplicates/1` returned the same cluster, members, and evidence. A no-change JobExecution 10 completed with one cluster/two memberships and unchanged cluster/evidence timestamps. SQL also found zero duplicate `(source, external_job_id)` groups.

Final verification command:

```bash
./mvnw clean test
```

Observed result: `BUILD SUCCESS`; 39 tests, 0 failures, 0 errors, 0 skipped. `git diff --check` also completed with no output.

Files introduced for this milestone:

* `V6__create_exact_duplicate_detection.sql`
* `ExactDuplicateDetectionTasklet`
* `InjectedDuplicateDetectionFailureException`
* `DuplicateQueryController`

Files extended for this milestone:

* `JobIntelligenceConfiguration`
* `JobIntelligenceController`
* `JobQueryController`
* `JobIntelligenceIntegrationTests`
* `AGENTS.md`, `README.md`, `SESSION_HANDOFF.md`, and `BUILD_PROGRESS.md`

## Skills, Candidate Profile, and Scoring Milestone

Flyway migration `V5__create_skills_candidate_scoring.sql` adds the canonical `skill` catalog, database-backed `skill_alias`, `job_skill`, seeded `candidate_profile`/`candidate_skill`/`candidate_preference`, and explainable `job_score`/`job_score_reason` tables. `normalized_job` now records skill and score content hashes for derived-data freshness.

`jobIntelligenceJob` now runs three chunk-oriented steps: `jobNormalizationStep`, `skillExtractionStep`, and `scoringStep`. The extraction reader selects normalized rows whose `skill_extraction_hash` differs from `normalized_content_hash`; scoring recalculates the current default candidate score and upserts one score per job/profile. Derived writes delete/reinsert job skills and score reasons inside their chunk transactions, so reruns are idempotent and changed normalized content refreshes derived data.

The extractor loads canonical names and aliases from PostgreSQL and applies case-insensitive, token-boundary-aware matching over title and cleaned description. Duplicate mentions resolve to one `job_skill` row with a mention count. The seeded catalog contains 30 canonical skills and 9 aliases, including SpringBoot, spring-boot, K8s, AWS, WebSphere MQ, J2EE, and Postgres mappings.

The default candidate profile is a configurable senior Java/backend engineer targeting Singapore and senior/backend/payments/integration roles. Twenty candidate skills are seeded; Java 21 is marked `LEARNING`. Preferences store the seven category weights (40/15/10/10/10/10/5), employment/work arrangement priorities, salary-missing treatment, and freshness bands.

Scoring is deterministic and bounded to 0..100. It combines candidate-skill overlap, explicit domain terms, seniority terms, Singapore/remote preference, employment type, salary availability, and posted-date freshness. One reason row is emitted per scored category and a database check constraint enforces category totals equal `job_score.total_score`; integration tests also assert the reason sum invariant.

Read APIs are available at `GET /api/jobs` and `GET /api/jobs/{id}`, returning normalized fields, extracted canonical skills, score categories, and score reasons. The intelligence launch remains `POST /api/batch/intelligence/run?businessDate=...` and uses `JobOperator`.

Verified commands:

```bash
./mvnw -q -DskipTests compile
set -a; source .env; set +a; ./mvnw -q -Dtest=JobIntelligenceIntegrationTests test
set -a; source .env; set +a; ./mvnw test
docker compose ps
curl -X POST 'http://localhost:8080/api/batch/intelligence/run?businessDate=2026-09-04'
docker compose exec -T postgres psql -U joblens -d joblens ...
```

The targeted PostgreSQL intelligence suite passes 7 tests. The full suite passes 36 tests with 0 failures, 0 errors, and 0 skipped. Local PostgreSQL migration V5 applied successfully; the HTTP launch returned JobExecution 8 / JobInstance 7 with `COMPLETED`. SQL showed 30 skills, 9 aliases, one default candidate profile, 20 candidate skills, 12 preferences, five extracted canonical skills for the manual Example Bank posting, and one score of 54 whose reason sum was also 54. Batch metadata for execution 8 showed normalization read 0/write 0, skill extraction read/write 1/1, and scoring read/write 1/1, with one commit per derived step and zero rollbacks.

The local API returned `GET /api/jobs/1` with score 54, technical 16, domain 0, seniority 10, location 8, employment 10, salary 5, freshness 5, and reasons reconciling exactly to 54. Skills were Java, Kafka, Spring, Spring Boot. Domain scoring correctly remained zero because the controlled description contained no explicit configured domain term.

Limitations for this checkpoint: scoring currently recalculates all normalized jobs each run (the score hash is persisted for observability); only one candidate profile is seeded; remote type is never inferred; fuzzy duplicates, lifecycle, dashboard, and market insights remain future milestones.

## Local Startup Configuration Fix

Observed a direct `./mvnw spring-boot:run` failure when the shell had not sourced `.env`: PostgreSQL requested SCRAM authentication but `spring.datasource.password` defaulted to empty. The existing Compose contract uses the safe local development password `joblens-local`, so the application default and `.env.example` are now aligned to that value while retaining `JOBLENS_DB_PASSWORD` overrides. Verified with environment variables explicitly unset: application startup completed, Flyway validated schema version 5, and `GET /actuator/health` returned `{"groups":["liveness","readiness"],"status":"UP"}`.

## Search Profile Import Milestone

### Schema and input

Flyway migration `V2__create_search_profile_import_tables.sql` created:

* `search_profile`, keyed by stable business ID `profile_id`, with source and employment-type checks
* `search_profile_rejection`, containing input file, row number, JSONB input, reason, execution ID, and timestamp

Runtime inputs:

* `data/import/search-profiles.csv` — four requested profiles
* `data/import/search-profiles-restart.csv` — six deterministic restart-demonstration profiles
* `src/test/resources/fixtures/search-profiles-invalid.csv` — one valid and five invalid profiles

### Batch design

* Job: `searchProfileImportJob`
* Step: `searchProfileImportStep`
* Chunk size: 2
* Reader: restartable `FlatFileItemReader`, header skipped, quoted CSV and blank fields supported
* Processor: validates business fields and deterministically normalizes casing, whitespace, and pipe-delimited skills
* Writer: JDBC batch `INSERT ... ON CONFLICT (profile_id) DO UPDATE`
* Skip policy: only `SearchProfileValidationException` and `FlatFileParseException`, limit 100
* Rejection listener: writes investigation data and human-readable reasons to PostgreSQL
* JDBC JobRepository explicitly enabled for Spring Batch 6; Boot 4.1 otherwise defaults to an in-memory repository
* Automatic job startup remains disabled

Identifying parameters are `inputFile` and `businessDate`. The development/test-only `failOnRow` parameter is non-identifying and disabled when omitted.

### APIs

* `POST /api/batch/search-profiles/import`
* `GET /api/batch/executions`

Manual error verification returned HTTP 409 for an already-completed JobInstance and HTTP 400 for an unreadable input file. Stack traces are excluded from HTTP error bodies.

### Automated verification

Commands:

```bash
./mvnw clean compile
./mvnw test
./mvnw -Dtest=SearchProfileImportJobIntegrationTests test
./mvnw clean test
```

Final result: `BUILD SUCCESS`; 12 tests, 0 failures, 0 errors, 0 skipped.

Processor tests cover a valid profile, blank profile ID, blank keywords, invalid source, invalid employment type, and skill normalization/deduplication.

PostgreSQL 17 Testcontainers tests cover valid import, invalid rejection persistence, duplicate upsert, changed-value update, JDBC Batch metadata, completion, and failure/restart checkpoint behavior. H2 is not used.

### Manual PostgreSQL and HTTP evidence

Normal import, business date `2026-08-29`:

* JobExecution 1, JobInstance 1, `COMPLETED`
* read 4, write 4, skip 0, commit 3, rollback 0

Invalid fixture, business date `2026-08-30`:

* JobExecution 2, JobInstance 2, `COMPLETED`
* read 6, write 1, skip 5, commit 4, rollback 5
* five rejection rows persisted for missing ID, unsupported source, missing keywords, unsupported employment type, and invalid boolean

Controlled restart, business date `2026-08-31`:

* Execution 3, Instance 3: `FAILED`; read 4, write 2, commit 1, rollback 2
* PostgreSQL contained the two rows from the committed first chunk
* Execution 4, Instance 3: `COMPLETED`; read 4, write 4, commit 3, rollback 0
* reader ExecutionContext after failure stored `searchProfileCsvReader.read.count=2`
* all six `SR` profiles exist exactly once; the restart did not reread/write the committed first chunk

The shared JobInstance proves that changing/removing the non-identifying failure parameter did not create a different business instance. The new JobExecution and persisted reader checkpoint prove this was a Spring Batch restart rather than application-level replay logic.

### Files introduced for this milestone

Main packages:

* `com.ankit.joblens.searchprofile` — CSV/domain records, processor, exceptions, JDBC writer, rejection listener, and job configuration
* `com.ankit.joblens.batchapi` — import/history controllers and response/error models

Tests:

* `SearchProfileProcessorTests`
* `SearchProfileImportJobIntegrationTests`

### Known limitations

CSV supports one physical line per record; multiline quoted fields are not required for the current search-profile format. The launch, history, and chunk-builder APIs were subsequently migrated to their Spring Batch 6 replacements.

## Sequential Adzuna Discovery Milestone

### Schema and configuration

Flyway migration `V3__create_job_discovery_raw_landing.sql` created:

* `source_fetch_run`, with profile/run status, page and record counts, next-page checkpoint, failure reason, and Batch instance/execution references
* `raw_job_posting`, with source/external-ID uniqueness, JSONB source payload, SHA-256 payload hash, first/last-seen timestamps, processing status, and Batch/fetch-run references

Flyway validated and applied all three migrations against PostgreSQL 17.11. The application started successfully and Actuator returned `UP`.

Adzuna settings are externalized as `ADZUNA_APP_ID`, `ADZUNA_APP_KEY`, base URL, timeout, max pages, page size, retry attempts, and retry backoff. Startup succeeds without credentials; a discovery attempt fails observably at execution time.

### Client and Batch design

* Source interface: `JobSourceClient.supports(JobSource)` and `search(SearchProfile, PageRequest)`
* Provider: `AdzunaJobSourceClient`, using WebClient and Adzuna's `/jobs/{country}/search/{page}` request model
* Job: `jobDiscoveryJob`
* Step: `jobDiscoveryStep`
* Processing: one HTTP page per repeat iteration, sequentially across active ADZUNA profiles
* Identifying parameters: `businessDate` and optional `profileId`; no random uniqueness parameter
* HTTP is executed with the step transaction suspended. Fetch-run creation, each page write/checkpoint, completion, and failure use short `REQUIRES_NEW` PostgreSQL transactions.
* Step ExecutionContext keys: `discovery.currentProfileId`, `discovery.lastCompletedProfileId`, `discovery.fetchRunId`, and `discovery.nextPage`
* PostgreSQL `source_fetch_run.next_page` provides a durable consistency fence in addition to the Spring Batch checkpoint.

Pagination stops on an empty page, an API-derived no-more-results condition, or the configured maximum. HTTP 429, 500, 503, request timeouts, and connection failures are retried with bounded backoff. Other 4xx responses and malformed JSON are not retried.

Raw individual job JSON is retained directly from each result node. JDBC batch upsert uses `(source, external_job_id)` as the idempotency key. Unchanged payloads retain raw JSON, hash, `first_seen_at`, and `updated_at` while advancing `last_seen_at`. Changed payloads replace JSON/hash and advance `updated_at`, while retaining `first_seen_at`.

### Automated verification

Commands:

```bash
./mvnw -Dtest=AdzunaJobSourceClientTests test
./mvnw -Dtest=JobDiscoveryIntegrationTests test
set -a; source .env; set +a; ./mvnw clean test
git diff --check
```

Final result: `BUILD SUCCESS`; 25 tests, 0 failures, 0 errors, 0 skipped. Discovery contributed 7 MockWebServer client tests and 6 PostgreSQL Testcontainers integration tests.

Verified cases include official request construction, raw JSON retention, one/multiple/empty-page discovery, inactive-profile exclusion, uniqueness, unchanged and changed payload behavior, first-seen preservation, JSONB access, transient status retry for 429/500/503, non-retryable 401, malformed JSON, missing credentials, completed/failed fetch runs, and failed/restarted Batch metadata.

### Restart evidence

The deterministic PostgreSQL Testcontainers scenario fetched and committed pages 1 and 2, then exhausted all three attempts for page 3:

* JobInstance 2, JobExecution 2: `FAILED`
* committed raw rows: 4
* fetch state: pages 2, records 4, `next_page=3`
* Step ExecutionContext: `discovery.nextPage=3`

Restarting the same identifying parameters produced JobExecution 3 for the same JobInstance 2. The first restarted HTTP request was page 3 (pages 1 and 2 were not replayed), status became `COMPLETED`, fetch totals became 3 pages/5 records, and all five external IDs existed exactly once.

### Manual PostgreSQL and HTTP evidence

The application started on port 8080 against the Docker PostgreSQL container, Flyway reported schema version 3 current, and `GET /actuator/health` returned `UP`.

Because `ADZUNA_APP_ID` and `ADZUNA_APP_KEY` are absent locally, the manual call for SP001 intentionally demonstrated the real missing-credential path:

* JobInstance 4, JobExecution 5: `FAILED`
* `source_fetch_run`: source ADZUNA, profile SP001, status FAILED, pages 0, records 0, next page 1
* failure reason identifies `MissingJobSourceCredentialsException`
* `raw_job_posting`: 0 rows, so failure was not interpreted as an empty successful fetch
* `jobDiscoveryStep`: FAILED, commit 0, rollback 1

No live Adzuna success is claimed. A single small Singapore live verification remains pending until credentials are supplied through the documented environment variables.

### Files introduced for this milestone

Main packages:

* `com.ankit.joblens.discovery` — source contract, Adzuna WebClient, raw records, persistence service, restartable tasklet, and job configuration
* `com.ankit.joblens.batchapi` — discovery launcher and shared launch-response mapping

Tests:

* `AdzunaJobSourceClientTests`
* `JobDiscoveryIntegrationTests`

### Known limitations

Discovery is deliberately sequential; partitioning is deferred until the sequential model has production usage evidence. Adzuna credentials were not present, so only mocked provider behavior and the live missing-credential failure path were verified. The optional native Netty macOS DNS resolver is not installed; tests using localhost passed with the JDK/system resolver fallback.

## Spring Batch 6 API Modernization

Application and test code no longer injects or invokes the deprecated `JobLauncher` or `JobExplorer` APIs. Batch launch controllers and integration tests use `JobOperator.start(Job, JobParameters)`. The discovery restart test uses `JobOperator.restart(JobExecution)`, preserving the same JobInstance and checkpoint behavior. Search-profile failure injection still starts the failed instance with the same identifying parameters and without its non-identifying one-shot failure parameter, which is required to disable that controlled failure on the next execution.

Execution-history lookup now uses `JobRepository`, which owns the lookup operations in Spring Batch 6. Spring's `@EnableBatchProcessing` infrastructure supplies the modern `TaskExecutorJobOperator`; no application bean for deprecated `TaskExecutorJobLauncher` or `SimpleJobOperator` was introduced.

The search-profile step now uses the Spring Batch 6 `chunk(int)` builder and configures its transaction manager explicitly, replacing the deprecated `chunk(int, PlatformTransactionManager)` overload.

Repository scan after the change found no application or test references to `JobLauncher`, `JobExplorer`, `TaskExecutorJobLauncher`, or `SimpleJobOperator`. `./mvnw clean test` completed with `BUILD SUCCESS`: 25 tests, 0 failures, 0 errors, 0 skipped. Main and test compilation emitted no Spring Batch deprecation warnings.

## Raw-to-Normalized Intelligence Milestone

### Schema and state lifecycle

Flyway migration `V4__create_normalized_job.sql`:

* migrates legacy raw status `PENDING` to `NEW`
* defines `NEW`, `NORMALIZED`, `REJECTED`, and `FAILED`
* adds `processing_reason` and `processed_at` to `raw_job_posting`
* creates `normalized_job` with one-to-one raw FK/uniqueness, exact numeric salaries, timezone-aware posted time, canonical hash constraints, and focused source/external-ID and posted-time indexes

State meanings:

* `NEW`: eligible for normalization
* `NORMALIZED`: normalized row and raw state committed together
* `REJECTED`: structurally/business-invalid input with a human-readable reason
* `FAILED`: unexpected processing failure, eligible for retry/restart

Discovery preserves an existing status for unchanged payloads. When its raw payload hash changes, it atomically replaces the raw JSON/hash and resets status to `NEW`, clearing prior processing state. Tests verify unchanged payloads remain `NORMALIZED` and changed payloads become `NEW`.

### Batch and normalization design

* Job: `jobIntelligenceJob`
* Step: `jobNormalizationStep`
* Default chunk size: 20 (`JOBLENS_INTELLIGENCE_CHUNK_SIZE`); integration proof uses 2
* Identifying parameters: `businessDate` and `normalizationVersion=v1`
* Development/test-only `failAfterItems` is non-identifying
* Launch API: `POST /api/batch/intelligence/run`

The restartable keyset `RawJobPostingReader` reads `NEW`/`FAILED` records in ascending raw ID order. It stores `rawJobPostingReader.lastCommittedId` in the Step ExecutionContext. This avoids an unsafe cursor-offset restart when committed rows leave the eligible set after becoming `NORMALIZED`.

`AdzunaJobPostingNormalizer` owns all Adzuna JSON paths: title, `company.display_name`, `location.display_name`, description, contract fields, salaries/currency, explicit remote type, `created`, and `redirect_url`. Optional absent or malformed optional values become null; title and object-shaped raw JSON are required.

Jsoup 1.23.2 parses descriptions, decodes entities, preserves element word boundaries, and collapses excessive whitespace. Manual output verified `Senior Java Engineer & API owner Spring Boot Kafka` without cross-tag concatenation.

The normalized SHA-256 uses unambiguous length-prefixed canonical values for title, company, location, cleaned description, employment type, salary range/currency, and remote type. It excludes IDs, timestamps, URLs, raw JSON order, and processing metadata. Unit tests verify determinism, JSON property-order independence, semantically equivalent HTML, and volatile metadata independence.

`NormalizedJobWriter` performs the normalized upsert and raw transition to `NORMALIZED` within the same Batch chunk transaction. Raw uniqueness prevents duplicate normalized rows. Reprocessing updates an existing normalized row, preserves `created_at`, and changes `updated_at` only when the normalized content hash changes.

### Automated verification

Commands included:

```bash
./mvnw clean compile
./mvnw -Dtest=AdzunaJobPostingNormalizerTests test
./mvnw -Dtest=JobIntelligenceIntegrationTests test
set -a; source .env; set +a; ./mvnw clean test
git diff --check
```

Final result: `BUILD SUCCESS`; 35 tests, 0 failures, 0 errors, 0 skipped. The milestone adds four focused normalizer/hash/HTML tests and six PostgreSQL Testcontainers job tests while retaining all import and discovery coverage.

Covered behavior includes complete field extraction, HTML/entity handling, optional fields, salaries, missing title/non-object rejection, normalized persistence, raw status/reasons, idempotent reruns, changed-payload reprocessing, unchanged-payload exclusion, deterministic hashes, chunk counts, failed execution, `JobOperator.restart(JobExecution)`, Batch metadata, and checkpoint resumption.

### Restart evidence

The PostgreSQL integration scenario uses chunk size 2 and five ordered raw rows. Execution 9 on JobInstance 9 committed the first two normalized rows, then injected an unexpected failure on the third row:

* failed status: `FAILED`
* normalized rows after failure: 2
* third raw row status: `FAILED`
* saved checkpoint: the second raw ID

`JobOperator.restart(failedExecution)` created execution 10 for the same JobInstance 9. Failure injection is deliberately active only on the first execution. The restarted step read exactly the remaining three rows, completed all five rows without duplicate `raw_job_posting_id` values, and finished `COMPLETED`.

### Manual HTTP and SQL evidence

The Docker PostgreSQL database migrated successfully to Flyway version 4. Two controlled fixtures were inserted: one realistic valid Adzuna row and one missing-title row. The application started on port 8080 and this request completed:

```text
POST /api/batch/intelligence/run?businessDate=2026-09-03
JobInstance 6, JobExecution 7, COMPLETED
```

Batch step evidence:

```text
read=2, write=1, process_skip=1, commit=1, rollback=0
```

Raw evidence:

```text
MANUAL-NORM-1   NORMALIZED
MANUAL-NORM-BAD REJECTED  Adzuna job title is required
```

Normalized evidence for `MANUAL-NORM-1`:

```text
title: Senior Java Engineer
company/location: Example Bank / Singapore
description: Senior Java Engineer & API owner Spring Boot Kafka
employment: PERMANENT
salary: SGD 90000.00-120000.00
remote: HYBRID
posted: 2026-08-28T09:30:00Z
hash: 4c4fb023eb4876f96d9adaaf31f7813612401c58306ab835f7c991bf7d47f501
```

### Known limitations

Only Adzuna normalization exists, by design. Remote type is populated only from an explicit supported provider value; JobLens does not infer it from free text. Invalid optional salary/timestamp values are retained in raw JSON but normalized to null. Skills, duplicates, scoring, lifecycle, and market analysis are outside this milestone.
