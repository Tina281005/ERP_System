-- Drop the existing foreign key constraint
ALTER TABLE task_queries DROP FOREIGN KEY fk_work_task_query;

-- Rename the column
ALTER TABLE task_queries CHANGE work_task_id task_id BIGINT NOT NULL;

-- Add back the foreign key constraint with the new column name
ALTER TABLE task_queries 
ADD CONSTRAINT fk_task_query 
FOREIGN KEY (task_id) 
REFERENCES work_tasks(id)
ON DELETE CASCADE; 