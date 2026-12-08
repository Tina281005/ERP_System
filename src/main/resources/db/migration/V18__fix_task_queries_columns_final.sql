-- Create temporary table with correct structure
CREATE TABLE task_queries_temp (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    query_text TEXT NOT NULL,
    resolved BIT(1) NOT NULL DEFAULT 0,
    response TEXT,
    task_id BIGINT NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

-- Copy data from old table to temp table, using work_task_id as the task reference
INSERT INTO task_queries_temp (id, created_at, query_text, resolved, response, task_id)
SELECT id, created_at, query_text, resolved, response, work_task_id
FROM task_queries;

-- Drop the old table
DROP TABLE task_queries;

-- Rename temp table to final name
RENAME TABLE task_queries_temp TO task_queries;

-- Add back the foreign key constraint and index
ALTER TABLE task_queries
ADD CONSTRAINT fk_task_queries_task 
    FOREIGN KEY (task_id) 
    REFERENCES work_tasks (id)
    ON DELETE CASCADE,
ADD INDEX idx_task_id (task_id); 