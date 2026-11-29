ALTER TABLE contract_proposal
    ADD COLUMN reviewed_at TIMESTAMPTZ;

ALTER TABLE contract_proposal
    ADD CONSTRAINT contract_proposal_review_chk CHECK (
        status = 'DRAFT' OR reviewed_at IS NOT NULL
    );
