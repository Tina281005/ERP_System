-- Disable foreign key checks and drop existing table
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS task_queries;
SET FOREIGN_KEY_CHECKS = 1;

-- Create the table with the correct structure
CREATE TABLE task_queries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    work_task_id BIGINT NOT NULL,
    query_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved BIT(1) NOT NULL DEFAULT 0,
    response TEXT,
    PRIMARY KEY (id),
    INDEX idx_work_task_id (work_task_id),
    CONSTRAINT fk_task_queries_work_task 
        FOREIGN KEY (work_task_id) 
        REFERENCES work_tasks (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci; 