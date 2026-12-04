-- Field rangers belong to a reserve, so they stay with it when its manager changes

CREATE TABLE rangers (
    id BIGSERIAL PRIMARY KEY,
    reserve_id BIGINT NOT NULL REFERENCES reserves (id) ON DELETE CASCADE,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    notes VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    status_updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT rangers_status_chk CHECK (status IN ('AVAILABLE', 'BUSY', 'ON_ASSIGNMENT', 'OFF_DUTY')),
    CONSTRAINT rangers_reserve_phone_uk UNIQUE (reserve_id, phone)
);

CREATE INDEX idx_rangers_reserve_id ON rangers (reserve_id);

-- events were never assigned to user accounts in practice; rangers replace that column
ALTER TABLE events DROP CONSTRAINT IF EXISTS events_assigned_user_fk;
ALTER TABLE events DROP COLUMN IF EXISTS assigned_user_id;

ALTER TABLE events
    ADD COLUMN assigned_ranger_id BIGINT REFERENCES rangers (id) ON DELETE SET NULL;

CREATE INDEX idx_events_assigned_ranger
    ON events (assigned_ranger_id)
    WHERE assigned_ranger_id IS NOT NULL;
