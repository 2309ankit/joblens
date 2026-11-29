# CONTRACT-PAYPAL-01 — AI-assisted proposals and PayPal sandbox invoices

Status: implemented, merged through PR #5, and deployed default-off; not yet accepted against a
real PayPal sandbox account.

## Outcome and boundary

Contract Mode lets an owner turn one saved contract or freelance opportunity into an AI-assisted,
evidence-backed proposal, explicitly review it, create a PayPal sandbox invoice, send that invoice,
and observe verified payment status. It is an optional module beside the existing application
lifecycle:

```text
existing job_application --optional link--> contracting module
                                           |-- ContractProposalGenerator
                                           |   `-- NVIDIA/Nebius implementation
                                           |-- ContractInvoiceGateway
                                           |   `-- PayPal sandbox implementation
                                           `-- proposal, item and webhook-event tables
```

Search, discovery, ranking, lifecycle transitions, and follow-up generation do not depend on the
module. `JOBLENS_CONTRACT_MODE_ENABLED` and `JOBLENS_PAYPAL_ENABLED` both default to `false`. When
Contract Mode is disabled its UI is absent; the existing applications and reminders still load even
if the optional configuration endpoint is unavailable.

Live PayPal endpoints, automatic invoice sending, autonomous pricing, legal-contract generation,
refunds, disputes, subscriptions, and production payment acceptance are outside this milestone.

## Acceptance contract

- The user supplies total price and currency; AI cannot select price, dates, payment terms, or legal
  terms.
- AI returns two to four structured deliverables grounded in the opportunity and confirmed candidate
  evidence. JobLens validates the schema and allocates the user-entered total exactly to cents.
- A newly generated proposal is not reviewed. The user must save and confirm the reviewed draft
  before invoice creation is permitted.
- Creating a PayPal invoice and sending it are separate explicit commands. Neither action occurs
  during proposal generation or review.
- The PayPal adapter accepts only `https://api-m.sandbox.paypal.com`; loopback HTTP(S) is allowed for
  provider-stub tests. A live PayPal API URL is treated as unconfigured.
- Webhooks are verified through PayPal before use. The ledger stores provider event identity, type,
  timestamps, and a SHA-256 payload hash—not the raw payload. Duplicate delivery is idempotent and
  late `SENT` events cannot regress a `PAID` proposal.
- Proposal and command reads are scoped to the current candidate profile/workspace. The public
  webhook endpoint can change state only after PayPal verification and invoice-ID correlation.

## State and transaction model

```text
DRAFT --save review--> DRAFT(reviewed_at set)
  `--create sandbox invoice--> INVOICE_CREATED --send--> SENT --verified webhook--> PAID
                                      `----------------verified webhook------------> CANCELLED
```

Database edits and state transitions are transactional. External AI and PayPal calls execute outside
database transactions. PayPal create/send requests use stable `PayPal-Request-Id` values so retries
do not intentionally create duplicate provider actions. One proposal is allowed per application.

The schema is owned by `V36__create_contract_mode.sql`; the explicit review marker is added by the
forward-only `V37__add_contract_proposal_review.sql` migration:

- `contract_proposal`: workspace-owned reviewed proposal and current PayPal state;
- `contract_proposal_item`: ordered deliverables whose amounts must equal the proposal total at the
  service boundary;
- `contract_payment_event`: immutable, idempotent verified-event ledger.

## Internal API surface

- `GET /api/contract-mode`
- `GET /api/contract-proposals`
- `POST /api/applications/{applicationId}/contract-proposals`
- `PUT /api/contract-proposals/{proposalId}`
- `POST /api/contract-proposals/{proposalId}/paypal-invoice`
- `POST /api/contract-proposals/{proposalId}/paypal-invoice/send`
- `POST /api/paypal/webhooks`

These remain internal JobLens V1 endpoints, not a public versioned API.

## Sandbox configuration

Do not paste the client secret into chat, source control, frontend code, screenshots, or issue text.
Create a PayPal developer sandbox REST app, then store the values only as runtime secrets:

```env
JOBLENS_CONTRACT_MODE_ENABLED=false
NEBIUS_CONTRACT_MODEL=
JOBLENS_PAYPAL_ENABLED=false
PAYPAL_BASE_URL=https://api-m.sandbox.paypal.com
PAYPAL_CLIENT_ID=
PAYPAL_CLIENT_SECRET=
PAYPAL_WEBHOOK_ID=
```

Use `https://joblens-demo.onrender.com/api/paypal/webhooks` as the hosted webhook URL and subscribe
at minimum to `INVOICING.INVOICE.SENT`, `INVOICING.INVOICE.PAID`, and
`INVOICING.INVOICE.CANCELLED`. Keep both feature flags false until credentials are present and one
bounded sandbox acceptance run is ready. Enable PayPal first, verify configuration without exposing
secrets, then enable Contract Mode. The Render blueprint deliberately declares secret names with
`sync: false` and contains no credential values.

PayPal references: [Invoices API v2](https://developer.paypal.com/docs/api/invoicing/v2/) and
[webhook signature verification](https://developer.paypal.com/api/rest/webhooks/rest/).

## Verification and remaining release work

Locally verified on 2026-10-27:

- clean PostgreSQL 17 Testcontainer applied all 37 migrations;
- AI schema/evidence validation and exact 70/30 amount allocation;
- explicit review requirement and exact reviewed-total validation;
- PayPal OAuth, token reuse, create/send separation, request idempotency headers, and sanitized
  provider failures through a mock server;
- sandbox-only endpoint guard;
- verified paid webhook, duplicate replay, immutable event ledger, and non-regressing late event;
- full regression: 222 Java tests and 31 React tests, zero failures/errors/skips;
- Vite production build and a desktop Chrome check of the enabled module with AI/PayPal actions
  safely unavailable when credentials are absent.

Production deployment `dep-dc63gtuc6qcc73avqi6g` applied V36/V37 successfully and reports Contract
Mode disabled, AI configured, PayPal unconfigured, and sandbox-only behavior. Still required before
enabling or demo claims: PayPal developer sandbox credentials/webhook creation and one live sandbox
invoice send/payment event. No real-money acceptance is planned.
