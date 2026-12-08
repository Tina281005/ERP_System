-- Disable foreign key checks and drop existing table
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS task_queries;
SET FOREIGN_KEY_CHECKS = 1;

-- Create new task_queries table with single task reference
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

-- Copy existing data if needed (you may need to adjust this based on your data)
-- INSERT INTO task_queries (id, created_at, query_text, resolved, response, task_id)
-- SELECT id, created_at, query_text, resolved, response, COALESCE(task_id, work_task_id)
-- FROM task_queries_backup; 