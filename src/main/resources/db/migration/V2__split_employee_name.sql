ALTER TABLE employees
    ADD COLUMN first_name VARCHAR(255),
    ADD COLUMN last_name  VARCHAR(255);

-- The last word becomes the last name, everything before it the first name(s).
-- A single-word name goes to last_name, leaving first_name empty for HR to fill in.
UPDATE employees
SET first_name = coalesce(trim(substring(trim(name) FROM '^(.*)\s+\S+$')), ''),
    last_name  = coalesce(substring(trim(name) FROM '(\S+)$'), '');

ALTER TABLE employees
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL,
    DROP COLUMN name;

CREATE INDEX idx_employees_last_name_first_name ON employees (last_name, first_name);
