-- First, remove both task reference columns
ALTER TABLE task_queries
DROP FOREIGN KEY IF EXISTS fk_task_queries_task;

ALTER TABLE task_queries
DROP COLUMN IF EXISTS work_task_id,
DROP COLUMN IF EXISTS task_id;

-- Then add back just one task_id column with proper foreign key
ALTER TABLE task_queries
ADD COLUMN task_id BIGINT NOT NULL,
ADD CONSTRAINT fk_task_queries_task 
    FOREIGN KEY (task_id) 
    REFERENCES work_tasks (id)
    ON DELETE CASCADE;

-- Add index for performance
CREATE INDEX idx_task_id ON task_queries(task_id); 