CREATE TABLE contract_proposal (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_application(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_profile(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    summary TEXT NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    total_amount NUMERIC(14, 2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    generation_source VARCHAR(30) NOT NULL,
    model_id VARCHAR(200) NOT NULL,
    prompt_version VARCHAR(80) NOT NULL,
    input_tokens INTEGER,
    output_tokens INTEGER,
    paypal_invoice_id VARCHAR(80),
    paypal_invoice_status VARCHAR(30),
    recipient_email VARCHAR(254),
    payer_view_url TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT contract_proposal_application_un UNIQUE (application_id),
    CONSTRAINT contract_proposal_currency_chk CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT contract_proposal_amount_chk CHECK (total_amount > 0),
    CONSTRAINT contract_proposal_status_chk CHECK (
        status IN ('DRAFT', 'INVOICE_CREATED', 'SENT', 'PAID', 'CANCELLED')
    ),
    CONSTRAINT contract_proposal_generation_chk CHECK (
        generation_source IN ('NVIDIA_NEBIUS')
    ),
    CONSTRAINT contract_proposal_tokens_chk CHECK (
        (input_tokens IS NULL OR input_tokens >= 0)
        AND (output_tokens IS NULL OR output_tokens >= 0)
    ),
    CONSTRAINT contract_proposal_paypal_chk CHECK (
        (status = 'DRAFT' AND paypal_invoice_id IS NULL)
        OR (status <> 'DRAFT' AND paypal_invoice_id IS NOT NULL)
    )
);

CREATE TABLE contract_proposal_item (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contract_proposal_id BIGINT NOT NULL REFERENCES contract_proposal(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    title VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    evidence TEXT NOT NULL,
    CONSTRAINT contract_proposal_item_position_un UNIQUE (contract_proposal_id, position),
    CONSTRAINT contract_proposal_item_position_chk CHECK (position BETWEEN 1 AND 6),
    CONSTRAINT contract_proposal_item_amount_chk CHECK (amount > 0)
);

CREATE TABLE contract_payment_event (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    provider_event_id VARCHAR(100) NOT NULL,
    contract_proposal_id BIGINT NOT NULL REFERENCES contract_proposal(id) ON DELETE CASCADE,
    event_type VARCHAR(80) NOT NULL,
    payload_sha256 CHAR(64) NOT NULL,
    event_created_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT contract_payment_event_provider_un UNIQUE (provider_event_id),
    CONSTRAINT contract_payment_event_hash_chk CHECK (payload_sha256 ~ '^[0-9a-f]{64}$')
);

CREATE INDEX contract_proposal_candidate_idx
    ON contract_proposal(candidate_profile_id, updated_at DESC);

CREATE INDEX contract_payment_event_proposal_idx
    ON contract_payment_event(contract_proposal_id, received_at DESC);
