ALTER TABLE employees
    ADD COLUMN manager_id BIGINT REFERENCES employees (id) ON DELETE SET NULL,
    ADD CONSTRAINT employees_manager_not_self CHECK (manager_id <> id);

CREATE INDEX idx_employees_manager_id ON employees (manager_id);

ALTER TABLE departments
    ADD COLUMN head_id BIGINT REFERENCES employees (id) ON DELETE SET NULL;

CREATE INDEX idx_departments_head_id ON departments (head_id);
