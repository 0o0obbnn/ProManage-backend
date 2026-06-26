-- Align project members with the current ProjectMember/BaseEntity mapping.
ALTER TABLE public.tb_project_member
    ADD COLUMN IF NOT EXISTS created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ADD COLUMN IF NOT EXISTS updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ADD COLUMN IF NOT EXISTS deleted_by bigint,
    ADD COLUMN IF NOT EXISTS version bigint DEFAULT 1 NOT NULL;

UPDATE public.tb_project_member
SET created_at = COALESCE(created_at, create_time, CURRENT_TIMESTAMP),
    updated_at = COALESCE(updated_at, update_time, CURRENT_TIMESTAMP)
WHERE created_at IS NULL
   OR updated_at IS NULL;
