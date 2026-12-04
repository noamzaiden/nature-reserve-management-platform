-- A secret token per traveler report, so the sender can follow its status without an account

ALTER TABLE events ADD COLUMN tracking_token VARCHAR(64);

CREATE UNIQUE INDEX uq_events_tracking_token ON events (tracking_token) WHERE tracking_token IS NOT NULL;

-- the traveler feed also shows published events handled in the last day
CREATE INDEX IF NOT EXISTS idx_events_published_closed
    ON events (closed_at)
    WHERE published_to_travelers = TRUE AND status = 'CLOSED';
