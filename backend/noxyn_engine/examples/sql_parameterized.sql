-- Example only: bind :email using the database driver's parameter API.
SELECT id, email, created_at
FROM users
WHERE email = :email
ORDER BY created_at DESC
LIMIT :limit;
