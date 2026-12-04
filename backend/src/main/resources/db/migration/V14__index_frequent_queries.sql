-- Indexes for the queries the dashboards and the traveler app run on every refresh

CREATE INDEX IF NOT EXISTS idx_events_reserve_id ON events (reserve_id);
CREATE INDEX IF NOT EXISTS idx_events_reserve_status ON events (reserve_id, status);

-- the traveler feed only reads published events that are still open
CREATE INDEX IF NOT EXISTS idx_events_published_open
    ON events (reserve_id)
    WHERE published_to_travelers = TRUE AND status <> 'CLOSED';

CREATE INDEX IF NOT EXISTS idx_event_media_event_id ON event_media (event_id);
CREATE INDEX IF NOT EXISTS idx_event_logs_event_id ON event_logs (event_id, created_at);
CREATE INDEX IF NOT EXISTS idx_reserve_requests_requested_by ON reserve_creation_requests (requested_by_user_id);
CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (LOWER(email));
