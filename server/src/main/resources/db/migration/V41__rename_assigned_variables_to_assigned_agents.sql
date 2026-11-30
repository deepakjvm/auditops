-- Rename assigned_variables table to assigned_agents
ALTER TABLE IF EXISTS assigned_variables RENAME TO assigned_agents;

-- Rename primary key index
ALTER INDEX IF EXISTS assigned_variables_pkey RENAME TO assigned_agents_pkey;

-- Rename foreign key constraints
ALTER TABLE IF EXISTS assigned_agents RENAME CONSTRAINT fk_assigned_variables_audit TO fk_assigned_agents_audit;
ALTER TABLE IF EXISTS assigned_agents RENAME CONSTRAINT fk_assigned_variables_variable TO fk_assigned_agents_variable;
