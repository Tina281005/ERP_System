-- Disable foreign key checks
SET FOREIGN_KEY_CHECKS = 0;

-- Drop the foreign key constraint
ALTER TABLE task_queries 
DROP FOREIGN KEY IF EXISTS FK40lxlvyqwiri4u23whikccyrp;

-- Drop any other foreign key constraints that might exist
ALTER TABLE task_queries 
DROP FOREIGN KEY IF EXISTS fk_task_queries_task,
DROP FOREIGN KEY IF EXISTS fk_task_queries_work_task;

-- Drop the task_id column if it exists
ALTER TABLE task_queries 
DROP COLUMN IF EXISTS task_id;

-- Make sure work_task_id exists and has the correct constraint
ALTER TABLE task_queries
MODIFY COLUMN work_task_id BIGINT NOT NULL,
ADD CONSTRAINT fk_task_queries_work_task 
    FOREIGN KEY (work_task_id) 
    REFERENCES work_tasks (id)
    ON DELETE CASCADE;

-- Re-enable foreign key checks
SET FOREIGN_KEY_CHECKS = 1; 