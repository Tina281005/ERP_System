-- Disable foreign key checks and drop existing table
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS task_queries;
SET FOREIGN_KEY_CHECKS = 1;

-- Create the table with only one task reference column
CREATE TABLE task_queries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,  -- Using task_id as the single column for task reference
    query_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved BIT(1) NOT NULL DEFAULT 0,
    response TEXT,
    PRIMARY KEY (id),
    INDEX idx_task_id (task_id),
    CONSTRAINT fk_task_queries_task 
        FOREIGN KEY (task_id) 
        REFERENCES work_tasks (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci; 