-- First drop any existing foreign key constraints
SET FOREIGN_KEY_CHECKS = 0;

-- Drop and recreate the task_queries table
DROP TABLE IF EXISTS task_queries;

CREATE TABLE task_queries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_task_id BIGINT NOT NULL,
    query_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved BOOLEAN NOT NULL DEFAULT false,
    response TEXT,
    CONSTRAINT fk_work_task_query 
        FOREIGN KEY (work_task_id) 
        REFERENCES work_tasks(id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET FOREIGN_KEY_CHECKS = 1; 