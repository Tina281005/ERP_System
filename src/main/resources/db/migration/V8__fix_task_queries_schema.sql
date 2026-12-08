-- Drop the existing table if it exists
DROP TABLE IF EXISTS task_queries;

-- Create the task_queries table with proper schema
CREATE TABLE task_queries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_task_id BIGINT NOT NULL,
    query_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    response TEXT,
    FOREIGN KEY (work_task_id) REFERENCES work_tasks(id)
); 