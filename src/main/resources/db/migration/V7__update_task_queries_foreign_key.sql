-- Drop the existing foreign key constraint if it exists
ALTER TABLE task_queries DROP CONSTRAINT IF EXISTS FK40lxlvyqwiri4u23whikcyrp;

-- Rename the task_id column to work_task_id
ALTER TABLE task_queries RENAME COLUMN task_id TO work_task_id;

-- Add the new foreign key constraint
ALTER TABLE task_queries 
ADD CONSTRAINT fk_task_queries_work_task 
FOREIGN KEY (work_task_id) 
REFERENCES work_tasks (id); 