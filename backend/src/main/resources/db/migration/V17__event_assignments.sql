-- An assignment is an offer to one ranger with its own lifecycle, so every offer, answer, and outcome is kept

CREATE TABLE event_assignments (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    ranger_id BIGINT NOT NULL REFERENCES rangers (id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL,
    assigned_by_user_id BIGINT REFERENCES users (id) ON DELETE SET NULL,
    instructions VARCHAR(500),
    response_note VARCHAR(500),
    offered_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    CONSTRAINT event_assignments_status_chk CHECK (status IN (
        'PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'CANCELLED', 'RELEASED', 'COMPLETED'
    ))
);

-- at most one open assignment per event; dropping this index later allows ranger teams
CREATE UNIQUE INDEX uq_event_assignments_open_event
    ON event_assignments (event_id)
    WHERE status IN ('PENDING', 'ACCEPTED');

CREATE INDEX idx_event_assignments_ranger ON event_assignments (ranger_id, offered_at DESC);
CREATE INDEX idx_event_assignments_pending ON event_assignments (offered_at) WHERE status = 'PENDING';

ALTER TABLE events
    ADD COLUMN current_assignment_id BIGINT REFERENCES event_assignments (id) ON DELETE SET NULL;

-- existing direct assignments become accepted (or completed) assignments
INSERT INTO event_assignments (event_id, ranger_id, status, offered_at, responded_at, finished_at)
SELECT id,
       assigned_ranger_id,
       CASE WHEN status = 'CLOSED' THEN 'COMPLETED' ELSE 'ACCEPTED' END,
       COALESCE(updated_at, created_at),
       COALESCE(updated_at, created_at),
       CASE WHEN status = 'CLOSED' THEN closed_at END
FROM events
WHERE assigned_ranger_id IS NOT NULL;

UPDATE events e
SET current_assignment_id = a.id
FROM event_assignments a
WHERE a.event_id = e.id;

DROP INDEX IF EXISTS idx_events_assigned_ranger;
ALTER TABLE events DROP COLUMN assigned_ranger_id;
