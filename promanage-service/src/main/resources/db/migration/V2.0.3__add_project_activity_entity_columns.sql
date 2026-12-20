-- Align project activities with the current ProjectActivity/BaseEntity mapping.
ALTER TABLE public.tb_project_activity
    ADD COLUMN IF NOT EXISTS created_at timestamp without time zone,
    ADD COLUMN IF NOT EXISTS updated_at timestamp without time zone,
    ADD COLUMN IF NOT EXISTS deleted_by bigint,
    ADD COLUMN IF NOT EXISTS creator_id bigint,
    ADD COLUMN IF NOT EXISTS updater_id bigint,
    ADD COLUMN IF NOT EXISTS version bigint;

UPDATE public.tb_project_activity
SET created_at = COALESCE(created_at, create_time, CURRENT_TIMESTAMP),
    updated_at = COALESCE(updated_at, create_time, CURRENT_TIMESTAMP),
    version = COALESCE(version, 1)
WHERE created_at IS NULL
   OR updated_at IS NULL
   OR version IS NULL;

ALTER TABLE public.tb_project_activity
    ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN created_at SET NOT NULL,
    ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN updated_at SET NOT NULL,
    ALTER COLUMN version SET DEFAULT 1,
    ALTER COLUMN version SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_project_activity_created_at ON public.tb_project_activity USING btree (created_at DESC);
