-- V3 seeded a sample INSPECTOR user with a plaintext password. V6 turned the role into MANAGER,
-- which left this account behind: it has no reserves and cannot sign in, because sign-in checks a BCrypt hash.
-- Remove it only while it is still the untouched sample, so an account someone took over is kept.

DELETE FROM users u
WHERE u.email = 'inspector@reserve.local'
  AND u.password_hash = 'ChangeMe123!'
  AND NOT EXISTS (SELECT 1 FROM reserves r WHERE r.manager_user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM event_logs l WHERE l.performed_by_user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM event_assignments a WHERE a.assigned_by_user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM reserve_creation_requests q WHERE q.requested_by_user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM rangers g WHERE g.user_id = u.id);
