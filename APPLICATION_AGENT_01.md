# APP-AGENT-01 — bounded Finish Form foundation

Status: **production planner enabled; public GitHub developer preview; live browser acceptance open**

## Requirement

An active JobLens workspace user can install a development Chrome extension, open a job-application
form, and choose **Finish Form**. The extension sends a compact description of the current page to a
guarded Nebius planner, applies only validated non-submitting field actions, and shows which questions
still require the user. This creates the safe execution boundary needed before cover-letter generation
or multi-page automation is introduced.

The current `SYSTEM_DESIGN.md` correctly describes JobLens as not being an automatic application
bot. This owner-selected experiment performs only one explicit, bounded, non-submitting pass and
does not change that product claim.

## Actor and authorization boundary

- Actor: the user who explicitly clicks **Finish Form** on the current browser tab.
- Workspace: the backend resolves the existing JobLens workspace cookie and requires an active
  candidate profile.
- Provider: Nebius receives bounded form labels/options, bounded job text, and structured confirmed
  candidate facts. It never receives original resume bytes or browser credentials.
- The extension never clicks a final submit control. Final submission remains a separate explicit
  user action.

## Acceptance criteria

1. A Manifest V3 Chrome extension injects one keyboard-accessible **Finish Form** control only on
   allowlisted hiring systems when the route or form has application evidence, including delayed or
   SPA-rendered fields, and reports idle, working, needs-review, complete, and error states.
2. Clicking the control captures at most the configured number of fields. Password, hidden, file,
   submit, reset, and button values are excluded; the snapshot contains labels, types, required state,
   whether a value exists, and bounded select/radio options.
3. `POST /api/application-agent/plan` is disabled by default, requires an active workspace candidate
   profile, bounds page/job/form input, and makes at most one Nebius completion call per request.
   Its `JOBLENS_APPLICATION_AGENT_ENABLED` rollout gate is independent from cover-letter generation.
4. The Nebius response is strict JSON. The backend rejects unknown field IDs, unsupported actions,
   invalid select options, excessive actions, oversized values, and attempts to submit or upload.
   Provider attempts to answer protected or unconfirmed identity/contact questions are replaced with
   deterministic `REQUEST_USER` actions so validated safe actions can still proceed.
5. The extension executes only `SET_TEXT`, `SELECT`, and `CHECK`; `REQUEST_USER` is displayed and
   `COMPLETE` ends the pass. It never submits a form, uploads a file, enters a password, or solves a
   CAPTCHA.
6. Token usage returned by Nebius is visible in the extension status. Full resume text, completed
   page sections, binary documents, and screenshots are not sent in this slice.
7. Java provider/validation/controller tests, extension unit tests, Spotless, and `git diff --check`
   pass.

## Explicit exclusions

- final application submission;
- cover-letter generation, rendering, caching, or upload (`APP-AGENT-02` candidate);
- multi-page autonomous loops, retries, durable sessions, daily token reservation, or cancellation;
- CAPTCHA, login, password, demographic/self-disclosure, criminal-history, disability, salary, visa,
  sponsorship, or legal-declaration automation;
- Chrome Web Store publication or unrestricted use with personal data;
- changes to Contract Mode, discovery, ranking, lifecycle transitions, or Flyway schema.

## Distribution

Version 0.1.4 is distributed as a public GitHub prerelease ZIP containing only the Manifest V3
runtime files and the installation guide. Users unzip it and load the folder through Chrome's
Developer mode. The release is a reviewable developer preview, not a Chrome Web Store listing or
evidence of live browser acceptance.

General-user, one-click installation remains a separate milestone. It requires a privacy-policy and
data-use review, production icons and screenshots, a verified Chrome Web Store developer account,
store review, and an approved decision about unrestricted use with personal data.

## APP-AGENT-EXT-01 — delayed and SPA-rendered forms

Version 0.1.2 inspected the document once and returned permanently when no supported field existed.
That made the control appear on a static job description but not on a Workable application whose
fields rendered later. Version 0.1.3 keeps one debounced DOM observer, mounts at most one control when
supported fields appear, hides it when they disappear, and inventories the current fields again on
every explicit click. The observer does not broaden supported field or action types.

The regression test begins with no fields, simulates delayed insertion and removal, and proves that
one control is mounted, hidden, and restored. Browser acceptance verified the idle control on
`apply.workable.com/unisongroup/j/59B9556BEF/apply/` without invoking the planner, changing a field,
uploading a file, or submitting the application.

A subsequent owner-triggered Workable pass exposed a provider attempt to fill a protected salary
field, which correctly stopped version 0.1.2 but also discarded otherwise safe actions. Prompt
contract `application-form-plan-v2` now deterministically converts provider actions for protected or
unconfirmed identity/contact fields into empty `REQUEST_USER` actions and discards the provider's
value and rationale. Unknown fields, malformed actions, invalid options, and unsupported action types
still fail closed. Contact autofill remains unavailable until JobLens has separately approved,
workspace-scoped, user-confirmed contact fields.

## APP-AGENT-SCOPE-01 — application-page containment

Version 0.1.3 declared content-script matches for every HTTP and HTTPS page, so ordinary editable
controls such as Netflix search could receive the floating control. Version 0.1.4 limits manifest
matches to reviewed Workable, Apple Jobs, Greenhouse, Lever, Ashby, SmartRecruiters, and Workday
hosts. It exits before installing a DOM observer unless the page is an application route, a known
hiring-system host, or already contains resume plus multiple contact-field labels. A second gate
prevents the control from mounting until the route or fields provide application evidence.

Tests prove that an application route still supports delayed SPA fields, a non-application page
with only a search input neither mounts the control nor installs the observer, and a form outside an
`/apply` route can qualify from resume/contact evidence. Custom career domains require a reviewed
allowlist addition; broad access to every website is not restored as a fallback.

## Token and failure contract

- DOM-first field inventory; no screenshot in this slice.
- Job text and field/option counts are hard bounded before serialization.
- The planner receives structured candidate facts instead of resume bytes.
- One completion, temperature zero, thinking disabled, strict JSON response, bounded output tokens.
- Invalid/provider responses fail closed with a stable error and no browser actions.
- Rollback is disabling the feature flag or removing the unpacked extension; no data migration exists.

## Local development check

1. Supply `NEBIUS_API_KEY` and `NEBIUS_APPLICATION_AGENT_MODEL`, then start JobLens with
   `JOBLENS_APPLICATION_AGENT_ENABLED=true`. Leave `JOBLENS_COVER_LETTER_ENABLED=false` when testing
   only Finish Form. Keep secrets in the runtime environment, never in the extension or repository.
2. In Chrome's extension manager, enable developer mode and load the repository's
   `browser-extension/` directory as an unpacked extension.
3. Open the extension options and select `http://localhost:8080` while the local JobLens backend is
   running. Version 0.1.4 otherwise defaults to the reviewed public demo URL and renders only the
   **Finish Form** control.

A bounded production provider call succeeded with a synthetic active profile and two synthetic
fields. It returned two validated text actions using 464 input and 142 output tokens. Live extension
cookie continuity and page execution still require explicit browser verification before this slice
may be described as end-to-end working.

## Follow-on division

1. **APP-AGENT-01:** constrained planner and single-page extension executor.
2. **APP-AGENT-02:** evidence-backed cover-letter tool, cache identity, PDF render/verification, and
   explicit upload action.
3. **APP-AGENT-03:** durable multi-page sessions, per-session/daily token reservation, pause/resume,
   audit history, and recovery.
4. **APP-AGENT-04:** reviewed adapters and acceptance fixtures for Apple, Greenhouse, Lever, Ashby,
   and Workday, followed by a separate distribution/security decision.
