-- Disable foreign key checks
SET FOREIGN_KEY_CHECKS = 0;

-- Drop the existing table completely
DROP TABLE IF EXISTS task_queries;

-- Create the table with the correct structure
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

-- Re-enable foreign key checks
SET FOREIGN_KEY_CHECKS = 1; 