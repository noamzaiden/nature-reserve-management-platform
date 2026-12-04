-- Rangers sign in to the mobile app with an account their reserve manager creates

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_chk;
ALTER TABLE users
    ADD CONSTRAINT users_role_chk CHECK (role IN ('ADMIN', 'MANAGER', 'RANGER'));

-- disabled accounts cannot sign in, and a higher token version cancels every token issued before it
ALTER TABLE users
    ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE rangers
    ADD COLUMN user_id BIGINT UNIQUE REFERENCES users (id) ON DELETE SET NULL;

-- history keeps the actor's name, so removing an account never loses who did what
ALTER TABLE event_logs ADD COLUMN performed_by_name VARCHAR(100);

UPDATE event_logs l
SET performed_by_name = u.name
FROM users u
WHERE u.id = l.performed_by_user_id;

ALTER TABLE event_logs DROP CONSTRAINT IF EXISTS event_logs_performed_by_user_id_fkey;
ALTER TABLE event_logs
    ADD CONSTRAINT event_logs_performed_by_fk
        FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL;
