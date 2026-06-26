-- Align organizations with the current Organization/BaseEntity mapping.
ALTER TABLE public.organizations
    ADD COLUMN IF NOT EXISTS website_url character varying(500),
    ADD COLUMN IF NOT EXISTS contact_email character varying(100),
    ADD COLUMN IF NOT EXISTS deleted boolean DEFAULT false NOT NULL,
    ADD COLUMN IF NOT EXISTS deleted_by bigint,
    ADD COLUMN IF NOT EXISTS creator_id bigint,
    ADD COLUMN IF NOT EXISTS updater_id bigint;

UPDATE public.organizations
SET deleted = true
WHERE deleted_at IS NOT NULL
  AND deleted = false;

CREATE INDEX IF NOT EXISTS idx_org_deleted ON public.organizations USING btree (deleted);
