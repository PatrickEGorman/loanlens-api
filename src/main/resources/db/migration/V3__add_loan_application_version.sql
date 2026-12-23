-- Optimistic locking: Hibernate increments version on every update and fails the update
-- if the row's version has changed since the entity was loaded.
ALTER TABLE loan_application
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
