-- Align permissions with the current Permission entity mapping.
ALTER TABLE public.tb_permission
    ADD COLUMN IF NOT EXISTS path character varying(500),
    ADD COLUMN IF NOT EXISTS component character varying(500);
