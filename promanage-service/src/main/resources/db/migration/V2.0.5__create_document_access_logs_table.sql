CREATE SEQUENCE IF NOT EXISTS public.tb_document_access_logs_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

CREATE TABLE IF NOT EXISTS public.tb_document_access_logs (
    id bigint DEFAULT nextval('public.tb_document_access_logs_id_seq'::regclass) NOT NULL,
    user_id bigint NOT NULL,
    document_id bigint NOT NULL,
    access_type character varying(20) DEFAULT 'VIEW'::character varying NOT NULL,
    accessed_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT tb_document_access_logs_pkey PRIMARY KEY (id),
    CONSTRAINT fk_access_logs_user FOREIGN KEY (user_id) REFERENCES public.tb_user(id) ON DELETE CASCADE,
    CONSTRAINT fk_access_logs_document FOREIGN KEY (document_id) REFERENCES public.tb_document(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_access_logs_user ON public.tb_document_access_logs (user_id);
CREATE INDEX IF NOT EXISTS idx_access_logs_document ON public.tb_document_access_logs (document_id);
CREATE INDEX IF NOT EXISTS idx_access_logs_user_accessed ON public.tb_document_access_logs (user_id, accessed_at DESC);
