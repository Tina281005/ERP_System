-- First, backup existing data if any exists
CREATE TABLE IF NOT EXISTS task_queries_backup AS 
SELECT * FROM task_queries;

-- Drop the problematic table
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS task_queries;
SET FOREIGN_KEY_CHECKS = 1;

-- Create the table with the correct structure
CREATE TABLE task_queries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    query_text TEXT NOT NULL,
    resolved BIT(1) NOT NULL DEFAULT 0,
    response TEXT,
    task_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_task_id (task_id),
    CONSTRAINT fk_task_queries_task 
        FOREIGN KEY (task_id) 
        REFERENCES work_tasks (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Restore data from backup if it exists
INSERT IGNORE INTO task_queries (id, created_at, query_text, resolved, response, task_id)
SELECT id, created_at, query_text, resolved, response, 
    CASE 
        WHEN work_task_id IS NOT NULL THEN work_task_id 
        ELSE task_id 
    END as task_id
FROM task_queries_backup;

-- Clean up backup table
DROP TABLE IF EXISTS task_queries_backup; 