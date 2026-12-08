SET FOREIGN_KEY_CHECKS = 0;

-- Drop the table completely
DROP TABLE IF EXISTS task_queries;

-- Create the table with the correct structure
CREATE TABLE task_queries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    query_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved BOOLEAN NOT NULL DEFAULT false,
    response TEXT,
    CONSTRAINT fk_task_query 
        FOREIGN KEY (task_id) 
        REFERENCES work_tasks(id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET FOREIGN_KEY_CHECKS = 1; 