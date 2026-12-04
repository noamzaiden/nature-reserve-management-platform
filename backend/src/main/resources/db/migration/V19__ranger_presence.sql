-- When the ranger's app last reached the server, who changed the status last, and every status change

ALTER TABLE rangers
    ADD COLUMN last_seen_at TIMESTAMPTZ,
    ADD COLUMN status_changed_by VARCHAR(20) NOT NULL DEFAULT 'MANAGER';

ALTER TABLE rangers
    ADD CONSTRAINT rangers_status_changed_by_chk CHECK (status_changed_by IN ('RANGER', 'MANAGER', 'SYSTEM'));

-- the base for shift reports and time sheets
CREATE TABLE ranger_status_log (
    id BIGSERIAL PRIMARY KEY,
    ranger_id BIGINT NOT NULL REFERENCES rangers (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    changed_by VARCHAR(20) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ranger_status_log_ranger ON ranger_status_log (ranger_id, changed_at DESC);
