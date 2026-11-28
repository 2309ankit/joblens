CREATE TABLE application_cover_letter (
    id UUID PRIMARY KEY,
    workspace_id UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_profile(id) ON DELETE CASCADE,
    profile_version_id BIGINT NOT NULL REFERENCES workspace_profile_version(id) ON DELETE CASCADE,
    cache_key CHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    source_url VARCHAR(2000) NOT NULL,
    page_title VARCHAR(300) NOT NULL,
    job_text_hash CHAR(64) NOT NULL,
    content_json JSONB,
    model_id VARCHAR(300) NOT NULL,
    prompt_version VARCHAR(80) NOT NULL,
    input_tokens INTEGER,
    output_tokens INTEGER,
    failure_code VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT application_cover_letter_cache_un UNIQUE (workspace_id, cache_key),
    CONSTRAINT application_cover_letter_status_chk CHECK (
        status IN ('GENERATING', 'READY', 'FAILED')
    ),
    CONSTRAINT application_cover_letter_hash_chk CHECK (
        cache_key ~ '^[0-9a-f]{64}$' AND job_text_hash ~ '^[0-9a-f]{64}$'
    ),
    CONSTRAINT application_cover_letter_token_chk CHECK (
        (input_tokens IS NULL OR input_tokens >= 0)
        AND (output_tokens IS NULL OR output_tokens >= 0)
    ),
    CONSTRAINT application_cover_letter_ready_chk CHECK (
        (status = 'READY' AND content_json IS NOT NULL AND failure_code IS NULL)
        OR (status = 'GENERATING' AND content_json IS NULL AND failure_code IS NULL)
        OR (status = 'FAILED' AND content_json IS NULL AND failure_code IS NOT NULL)
    )
);

CREATE INDEX application_cover_letter_workspace_created_idx
    ON application_cover_letter(workspace_id, created_at DESC);
