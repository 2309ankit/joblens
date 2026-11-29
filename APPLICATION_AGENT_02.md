# APP-AGENT-02 — cached evidence-backed cover letters

Status: **backend implemented and deployed default-off; extension control omitted from 0.1.2 rollout**

## Requirement

When a job application page asks for a cover letter, the user can explicitly request a draft from
the JobLens development extension. JobLens uses only the bounded current-page job text and confirmed
profile facts, returns an evidence-backed preview, and produces a verified PDF for the user to attach.
Repeated requests for the same profile, page content, model, and prompt reuse one cached draft.
Cover-letter generation has an independent `JOBLENS_COVER_LETTER_ENABLED` rollout gate and remains
off when only the Finish Form planner is enabled.

## Acceptance criteria

1. The extension displays **Create Cover Letter** only when the current page has a cover-letter cue.
2. One explicit click creates or reuses a workspace-owned draft. A cache miss reserves its identity
   before the external call so concurrent clicks cannot spend duplicate provider tokens.
3. Nebius receives bounded job text and structured confirmed roles, production skills, domains, and
   location. Original resume bytes, contact data, salary, visa, sponsorship, and browser credentials
   are excluded.
4. Every generated paragraph cites at least one exact supplied candidate fact and one exact job-text
   excerpt. Unknown evidence, malformed output, unsupported claims, and over-limit content fail
   closed.
5. The extension previews the draft and downloads a workspace-authorized PDF. Final review and file
   attachment remain explicit user actions; the extension never submits or silently selects a file.
6. PDF generation is deterministic and dependency-free. JobLens parses the generated PDF back and
   verifies expected draft text before returning it.
7. Cache records retain the content hash, generated draft, model/prompt version, and token counts,
   but not the full job description or resume document.
8. Provider, repository/ownership, PDF, controller, extension, full regression, formatting, and
   whitespace checks pass before push or live testing.

## Failure and recovery contract

- Provider or validation failure marks the reservation failed with a safe code and no partial PDF.
- A later explicit click may reclaim a failed or stale reservation; active generation returns a
  conflict instead of issuing another provider request.
- Rollback is disabling `JOBLENS_COVER_LETTER_ENABLED` or reverting Flyway V38 and the feature
  code before deployment. An applied V38 migration is never edited or removed; rollback after apply
  uses a forward migration.

## Explicit exclusions

- automatic file attachment, final submission, CAPTCHA/login handling, or multi-page autonomy;
- candidate-name/contact inference, invented experience, years, education, certification, salary,
  availability, visa, sponsorship, or work-authorization claims;
- daily token reservation and cross-page application sessions (`APP-AGENT-03`);
- production rollout or Chrome Web Store distribution without a separate release decision.
