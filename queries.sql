-- Viva / demonstration queries. Run after database.sql.
USE schedule_optimizer_db;

-- JOIN: each task with its owner
SELECT u.username, t.title, t.priority, t.status
FROM tasks t JOIN users u ON u.id = t.user_id
ORDER BY u.username, t.deadline;

-- GROUP BY: pending workload per category
SELECT category, COUNT(*) AS tasks, SUM(estimated_minutes) AS minutes
FROM tasks WHERE status = 'PENDING'
GROUP BY category ORDER BY minutes DESC;

-- HAVING: users with more than 3 pending tasks
SELECT user_id, COUNT(*) AS pending
FROM tasks WHERE status = 'PENDING'
GROUP BY user_id HAVING COUNT(*) > 3;

-- LEFT JOIN: users who have no tasks
SELECT u.username FROM users u
LEFT JOIN tasks t ON t.user_id = u.id
WHERE t.id IS NULL;

-- Index usage (an index already made by database.sql on a new database)
EXPLAIN SELECT * FROM tasks WHERE user_id = 1 AND status = 'PENDING' ORDER BY deadline;

-- Only for a database created before this update (run once):
-- ALTER TABLE tasks ADD INDEX idx_tasks_user_status_deadline (user_id, status, deadline);
