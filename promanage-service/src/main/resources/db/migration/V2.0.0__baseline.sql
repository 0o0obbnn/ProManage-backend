-- V2.0.0 baseline — idempotent PostgreSQL schema, squashed from cumulative migrations through 1.1.9
-- source: promanage Supabase project xtzvxjvhvfmaghrznqli (PostgreSQL 17.6), generated 2026-06-10
-- derived from db/snapshots/supabase_public_schema_2026-06-10.sql; excludes Flyway's own schema-history table (Flyway manages it)
-- idempotent: each object guarded -> safe no-op on the existing DB, full build on a fresh DB
-- ordering: sequences -> tables -> PK/UNIQUE/CHECK -> FOREIGN KEY -> indexes -> comments

-- ===== sequences =====
CREATE SEQUENCE IF NOT EXISTS public.organization_audit_logs_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.organizations_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_audit_log_audit_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_change_request_approval_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_change_request_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_change_request_impact_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_document_attachment_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_document_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_document_version_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_license_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_notification_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_notification_rules_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_permission_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_project_activity_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_project_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_project_member_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_role_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_role_permission_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_security_policy_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_subscription_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_activity_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_attachment_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_check_item_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_comment_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_dependency_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_task_time_tracking_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_test_case_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_test_execution_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_usage_snapshot_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_user_event_event_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_user_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;
CREATE SEQUENCE IF NOT EXISTS public.tb_user_role_id_seq AS bigint START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9223372036854775807;

-- ===== tables =====
CREATE TABLE IF NOT EXISTS public.organization_audit_logs (
    id bigint DEFAULT nextval('organization_audit_logs_id_seq'::regclass) NOT NULL,
    organization_id bigint NOT NULL,
    tenant_id bigint NOT NULL,
    action character varying(50) NOT NULL,
    actor_id bigint NOT NULL,
    actor_name character varying(100),
    changes jsonb,
    ip_address character varying(45),
    user_agent text,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.organizations (
    id bigint DEFAULT nextval('organizations_id_seq'::regclass) NOT NULL,
    name character varying(100) NOT NULL,
    slug character varying(50) NOT NULL,
    description character varying(500),
    logo_url character varying(500),
    is_active boolean DEFAULT true NOT NULL,
    subscription_plan character varying(20) DEFAULT 'FREE'::character varying NOT NULL,
    subscription_expires_at timestamp without time zone,
    settings jsonb,
    deleted_at timestamp without time zone,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    tenant_id bigint NOT NULL,
    version bigint DEFAULT 0 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_audit_log (
    audit_id bigint DEFAULT nextval('tb_audit_log_audit_id_seq'::regclass) NOT NULL,
    organization_id bigint,
    actor_id bigint,
    actor_type character varying(16) DEFAULT 'SYSTEM'::character varying NOT NULL,
    action character varying(64) NOT NULL,
    resource_type character varying(64) NOT NULL,
    resource_id character varying(64),
    ip_address character varying(64),
    user_agent character varying(512),
    payload_hash character(64),
    result character varying(16) NOT NULL,
    error_code character varying(64),
    occurred_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    before_payload jsonb,
    after_payload jsonb
);
CREATE TABLE IF NOT EXISTS public.tb_change_request (
    id bigint DEFAULT nextval('tb_change_request_id_seq'::regclass) NOT NULL,
    project_id bigint NOT NULL,
    title character varying(200) NOT NULL,
    description text NOT NULL,
    reason text,
    impact_analysis text,
    status integer DEFAULT 0 NOT NULL,
    priority integer DEFAULT 2 NOT NULL,
    change_type character varying(50),
    requester_id bigint NOT NULL,
    reviewer_id bigint,
    approved_by bigint,
    approved_at timestamp without time zone,
    rejected_at timestamp without time zone,
    rejection_reason text,
    estimated_effort_hours numeric(10,2),
    actual_effort_hours numeric(10,2),
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_change_request_approval (
    id bigint DEFAULT nextval('tb_change_request_approval_id_seq'::regclass) NOT NULL,
    change_request_id bigint NOT NULL,
    approver_id bigint NOT NULL,
    approval_status integer NOT NULL,
    approval_comment text,
    approved_at timestamp without time zone,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_change_request_impact (
    id bigint DEFAULT nextval('tb_change_request_impact_id_seq'::regclass) NOT NULL,
    change_request_id bigint NOT NULL,
    impact_type character varying(50) NOT NULL,
    impact_target_id bigint NOT NULL,
    impact_description text,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_document (
    id bigint DEFAULT nextval('tb_document_id_seq'::regclass) NOT NULL,
    title character varying(200) NOT NULL,
    content text,
    summary character varying(500),
    type character varying(50) NOT NULL,
    status integer DEFAULT 0 NOT NULL,
    project_id bigint NOT NULL,
    folder_id bigint DEFAULT 0 NOT NULL,
    file_url character varying(500),
    file_size bigint,
    content_type character varying(100),
    is_template boolean DEFAULT false,
    priority integer DEFAULT 0,
    category_id bigint,
    current_version character varying(20) DEFAULT '1.0.0'::character varying NOT NULL,
    view_count integer DEFAULT 0 NOT NULL,
    deleted_by bigint,
    creator_id bigint NOT NULL,
    updater_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_document_attachment (
    id bigint DEFAULT nextval('tb_document_attachment_id_seq'::regclass) NOT NULL,
    document_id bigint NOT NULL,
    file_name character varying(255) NOT NULL,
    file_path character varying(500) NOT NULL,
    file_size bigint,
    mime_type character varying(100),
    uploader_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_document_version (
    id bigint DEFAULT nextval('tb_document_version_id_seq'::regclass) NOT NULL,
    document_id bigint NOT NULL,
    version character varying(20) NOT NULL,
    content text,
    change_log character varying(1000),
    file_url character varying(500),
    creator_id bigint NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_license (
    id bigint DEFAULT nextval('tb_license_id_seq'::regclass) NOT NULL,
    organization_id bigint NOT NULL,
    plan_type character varying(32) NOT NULL,
    seats_quota integer DEFAULT 0 NOT NULL,
    valid_until timestamp without time zone,
    status character varying(20) DEFAULT 'TRIAL'::character varying NOT NULL,
    trial_start_at timestamp without time zone,
    trial_end_at timestamp without time zone,
    creator_id bigint,
    updater_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    version bigint DEFAULT 1 NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_notification (
    id bigint DEFAULT nextval('tb_notification_id_seq'::regclass) NOT NULL,
    user_id bigint NOT NULL,
    type character varying(100) NOT NULL,
    title character varying(255),
    content text,
    related_id bigint,
    related_type character varying(100),
    is_read boolean DEFAULT false NOT NULL,
    digest_dispatched boolean DEFAULT false NOT NULL,
    digest_dispatch_time timestamp without time zone,
    organization_id bigint DEFAULT 1,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_notification_rules (
    id bigint DEFAULT nextval('tb_notification_rules_id_seq'::regclass) NOT NULL,
    user_id bigint NOT NULL,
    event_type character varying(64) NOT NULL,
    channel character varying(32) DEFAULT 'IN_APP'::character varying NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    digest_mode character varying(32) DEFAULT 'INSTANT'::character varying NOT NULL,
    digest_window_minutes integer DEFAULT 0 NOT NULL,
    organization_id bigint DEFAULT 1,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_permission (
    id bigint DEFAULT nextval('tb_permission_id_seq'::regclass) NOT NULL,
    permission_name character varying(100) NOT NULL,
    permission_code character varying(100) NOT NULL,
    type character varying(20) DEFAULT 'api'::character varying NOT NULL,
    url character varying(500),
    method character varying(10),
    parent_id bigint DEFAULT 0 NOT NULL,
    sort integer DEFAULT 0 NOT NULL,
    icon character varying(100),
    status integer DEFAULT 0 NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_project (
    id bigint DEFAULT nextval('tb_project_id_seq'::regclass) NOT NULL,
    name character varying(100) NOT NULL,
    code character varying(50) NOT NULL,
    description character varying(1000),
    status integer DEFAULT 0 NOT NULL,
    owner_id bigint NOT NULL,
    start_date date,
    end_date date,
    actual_end_date date,
    icon character varying(500),
    color character varying(20),
    deleted boolean DEFAULT false NOT NULL,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    priority integer DEFAULT 2,
    progress integer DEFAULT 0,
    tags character varying(500),
    cover_image character varying(500),
    type character varying(50),
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_project_activity (
    id bigint DEFAULT nextval('tb_project_activity_id_seq'::regclass) NOT NULL,
    project_id bigint NOT NULL,
    user_id bigint,
    activity_type character varying(50) NOT NULL,
    content text,
    metadata jsonb,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_project_member (
    id bigint DEFAULT nextval('tb_project_member_id_seq'::regclass) NOT NULL,
    project_id bigint NOT NULL,
    user_id bigint NOT NULL,
    role_id bigint NOT NULL,
    join_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    status integer DEFAULT 0 NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_role (
    id bigint DEFAULT nextval('tb_role_id_seq'::regclass) NOT NULL,
    role_name character varying(50) NOT NULL,
    role_code character varying(50) NOT NULL,
    description character varying(500),
    sort integer DEFAULT 0 NOT NULL,
    status integer DEFAULT 0 NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_role_permission (
    id bigint DEFAULT nextval('tb_role_permission_id_seq'::regclass) NOT NULL,
    role_id bigint NOT NULL,
    permission_id bigint NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    version bigint DEFAULT 1 NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_security_policy (
    id bigint DEFAULT nextval('tb_security_policy_id_seq'::regclass) NOT NULL,
    name character varying(128) NOT NULL,
    scope character varying(32) DEFAULT 'GLOBAL'::character varying NOT NULL,
    risk_level character varying(16) DEFAULT 'LOW'::character varying NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    organization_id bigint,
    creator_id bigint,
    updater_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    version bigint DEFAULT 1 NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_subscription (
    id bigint DEFAULT nextval('tb_subscription_id_seq'::regclass) NOT NULL,
    user_id bigint NOT NULL,
    plan character varying(50) NOT NULL,
    status character varying(30) DEFAULT 'ACTIVE'::character varying NOT NULL,
    auto_renew boolean DEFAULT false,
    start_at timestamp without time zone,
    end_at timestamp without time zone,
    creator_id bigint,
    updater_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    version bigint DEFAULT 1 NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task (
    id bigint DEFAULT nextval('tb_task_id_seq'::regclass) NOT NULL,
    project_id bigint NOT NULL,
    title character varying(200) NOT NULL,
    description text,
    status integer DEFAULT 0 NOT NULL,
    priority integer DEFAULT 2 NOT NULL,
    task_type character varying(50),
    assignee_id bigint,
    creator_id bigint NOT NULL,
    parent_task_id bigint,
    start_date date,
    due_date date,
    estimated_hours numeric(10,2),
    actual_hours numeric(10,2),
    completion_percentage integer DEFAULT 0,
    tags character varying(500),
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    reporter_id bigint,
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    updater_id bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    progress_percentage integer DEFAULT 0,
    completed_date date,
    document_ids character varying(500)
);
CREATE TABLE IF NOT EXISTS public.tb_task_activity (
    id bigint DEFAULT nextval('tb_task_activity_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    project_id bigint,
    user_id bigint NOT NULL,
    activity_type character varying(50) NOT NULL,
    content text,
    old_value text,
    new_value text,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task_attachment (
    id bigint DEFAULT nextval('tb_task_attachment_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    project_id bigint,
    file_name character varying(255) NOT NULL,
    file_path character varying(500) NOT NULL,
    file_size bigint,
    mime_type character varying(100),
    uploader_id bigint,
    is_image boolean DEFAULT false NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task_check_item (
    id bigint DEFAULT nextval('tb_task_check_item_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    project_id bigint,
    content character varying(500) NOT NULL,
    is_completed boolean DEFAULT false NOT NULL,
    completed_by_id bigint,
    completed_time timestamp without time zone,
    sort_order integer DEFAULT 0 NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task_comment (
    id bigint DEFAULT nextval('tb_task_comment_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    content text NOT NULL,
    parent_comment_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task_dependency (
    id bigint DEFAULT nextval('tb_task_dependency_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    depends_on_task_id bigint NOT NULL,
    dependency_type character varying(20) DEFAULT 'FINISH_TO_START'::character varying NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_task_time_tracking (
    id bigint DEFAULT nextval('tb_task_time_tracking_id_seq'::regclass) NOT NULL,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    estimated_hours numeric(10,2),
    actual_hours numeric(10,2),
    work_date date,
    work_description text,
    start_time timestamp without time zone,
    end_time timestamp without time zone,
    status integer DEFAULT 0 NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_test_case (
    id bigint DEFAULT nextval('tb_test_case_id_seq'::regclass) NOT NULL,
    project_id bigint NOT NULL,
    title character varying(200) NOT NULL,
    description text,
    preconditions text,
    steps text,
    expected_result text,
    actual_result text,
    type character varying(50) NOT NULL,
    status integer DEFAULT 0 NOT NULL,
    priority integer DEFAULT 2 NOT NULL,
    module character varying(100),
    tags character varying(500),
    requirement_id bigint,
    task_id bigint,
    creator_id bigint NOT NULL,
    assignee_id bigint,
    reviewer_id bigint,
    estimated_time integer,
    actual_time integer,
    execution_environment character varying(200),
    test_data text,
    failure_reason text,
    severity integer,
    last_executed_at timestamp without time zone,
    last_executed_by_id bigint,
    version_number character varying(20),
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint DEFAULT 1,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    updater_id bigint
);
CREATE TABLE IF NOT EXISTS public.tb_test_execution (
    id bigint DEFAULT nextval('tb_test_execution_id_seq'::regclass) NOT NULL,
    test_case_id bigint NOT NULL,
    executor_id bigint NOT NULL,
    result integer NOT NULL,
    actual_result text,
    failure_reason text,
    execution_time integer,
    execution_environment character varying(200),
    notes text,
    attachments text,
    deleted boolean DEFAULT false NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    deleted_by bigint,
    creator_id bigint,
    updater_id bigint,
    version bigint DEFAULT 1 NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_usage_snapshot (
    id bigint DEFAULT nextval('tb_usage_snapshot_id_seq'::regclass) NOT NULL,
    organization_id bigint NOT NULL,
    snapshot_date date NOT NULL,
    active_seats integer DEFAULT 0 NOT NULL,
    storage_bytes bigint DEFAULT 0 NOT NULL,
    api_calls bigint DEFAULT 0 NOT NULL,
    creator_id bigint,
    updater_id bigint,
    deleted boolean DEFAULT false NOT NULL,
    deleted_by bigint,
    version bigint DEFAULT 1 NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_user (
    id bigint DEFAULT nextval('tb_user_id_seq'::regclass) NOT NULL,
    username character varying(50) NOT NULL,
    password character varying(255) NOT NULL,
    email character varying(100),
    phone character varying(20),
    real_name character varying(50),
    avatar character varying(500),
    status integer DEFAULT 0 NOT NULL,
    last_login_time timestamp without time zone,
    last_login_ip character varying(50),
    deleted boolean DEFAULT false NOT NULL,
    creator_id bigint,
    updater_id bigint,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    update_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version bigint DEFAULT 1 NOT NULL,
    deleted_by bigint,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    organization_id bigint,
    department_id bigint,
    position character varying(100),
    preferences character varying(2000)
);
CREATE TABLE IF NOT EXISTS public.tb_user_event (
    event_id bigint DEFAULT nextval('tb_user_event_event_id_seq'::regclass) NOT NULL,
    organization_id bigint NOT NULL,
    team_id bigint,
    user_id bigint,
    event_name character varying(64) NOT NULL,
    properties_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    source character varying(16) DEFAULT 'api'::character varying NOT NULL,
    occurred_at timestamp without time zone NOT NULL,
    received_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS public.tb_user_role (
    id bigint DEFAULT nextval('tb_user_role_id_seq'::regclass) NOT NULL,
    user_id bigint NOT NULL,
    role_id bigint NOT NULL,
    create_time timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);

-- ===== constraints: primary key / unique / check =====
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'organization_audit_logs_pkey' AND conrelid = 'public.organization_audit_logs'::regclass) THEN
    ALTER TABLE public.organization_audit_logs ADD CONSTRAINT organization_audit_logs_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'organizations_pkey' AND conrelid = 'public.organizations'::regclass) THEN
    ALTER TABLE public.organizations ADD CONSTRAINT organizations_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'organizations_slug_key' AND conrelid = 'public.organizations'::regclass) THEN
    ALTER TABLE public.organizations ADD CONSTRAINT organizations_slug_key UNIQUE (slug);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_org_slug_format' AND conrelid = 'public.organizations'::regclass) THEN
    ALTER TABLE public.organizations ADD CONSTRAINT chk_org_slug_format CHECK (((slug)::text ~ '^[a-z0-9-]{3,30}$'::text));
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_org_subscription_plan' AND conrelid = 'public.organizations'::regclass) THEN
    ALTER TABLE public.organizations ADD CONSTRAINT chk_org_subscription_plan CHECK (((subscription_plan)::text = ANY ((ARRAY['FREE'::character varying, 'BASIC'::character varying, 'PROFESSIONAL'::character varying, 'ENTERPRISE'::character varying])::text[])));
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_audit_log_pkey' AND conrelid = 'public.tb_audit_log'::regclass) THEN
    ALTER TABLE public.tb_audit_log ADD CONSTRAINT tb_audit_log_pkey PRIMARY KEY (audit_id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_change_request_pkey' AND conrelid = 'public.tb_change_request'::regclass) THEN
    ALTER TABLE public.tb_change_request ADD CONSTRAINT tb_change_request_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_change_request_approval_pkey' AND conrelid = 'public.tb_change_request_approval'::regclass) THEN
    ALTER TABLE public.tb_change_request_approval ADD CONSTRAINT tb_change_request_approval_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_change_request_impact_pkey' AND conrelid = 'public.tb_change_request_impact'::regclass) THEN
    ALTER TABLE public.tb_change_request_impact ADD CONSTRAINT tb_change_request_impact_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_document_pkey' AND conrelid = 'public.tb_document'::regclass) THEN
    ALTER TABLE public.tb_document ADD CONSTRAINT tb_document_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_document_attachment_pkey' AND conrelid = 'public.tb_document_attachment'::regclass) THEN
    ALTER TABLE public.tb_document_attachment ADD CONSTRAINT tb_document_attachment_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_document_version_pkey' AND conrelid = 'public.tb_document_version'::regclass) THEN
    ALTER TABLE public.tb_document_version ADD CONSTRAINT tb_document_version_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_document_version_document_id_version_key' AND conrelid = 'public.tb_document_version'::regclass) THEN
    ALTER TABLE public.tb_document_version ADD CONSTRAINT tb_document_version_document_id_version_key UNIQUE (document_id, version);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_license_pkey' AND conrelid = 'public.tb_license'::regclass) THEN
    ALTER TABLE public.tb_license ADD CONSTRAINT tb_license_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_notification_pkey' AND conrelid = 'public.tb_notification'::regclass) THEN
    ALTER TABLE public.tb_notification ADD CONSTRAINT tb_notification_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_notification_rules_pkey' AND conrelid = 'public.tb_notification_rules'::regclass) THEN
    ALTER TABLE public.tb_notification_rules ADD CONSTRAINT tb_notification_rules_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_notification_rules_user_event_channel' AND conrelid = 'public.tb_notification_rules'::regclass) THEN
    ALTER TABLE public.tb_notification_rules ADD CONSTRAINT uk_notification_rules_user_event_channel UNIQUE (user_id, event_type, channel);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_permission_pkey' AND conrelid = 'public.tb_permission'::regclass) THEN
    ALTER TABLE public.tb_permission ADD CONSTRAINT tb_permission_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_permission_permission_code_key' AND conrelid = 'public.tb_permission'::regclass) THEN
    ALTER TABLE public.tb_permission ADD CONSTRAINT tb_permission_permission_code_key UNIQUE (permission_code);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_project_pkey' AND conrelid = 'public.tb_project'::regclass) THEN
    ALTER TABLE public.tb_project ADD CONSTRAINT tb_project_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_project_code_key' AND conrelid = 'public.tb_project'::regclass) THEN
    ALTER TABLE public.tb_project ADD CONSTRAINT tb_project_code_key UNIQUE (code);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_project_activity_pkey' AND conrelid = 'public.tb_project_activity'::regclass) THEN
    ALTER TABLE public.tb_project_activity ADD CONSTRAINT tb_project_activity_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_project_member_pkey' AND conrelid = 'public.tb_project_member'::regclass) THEN
    ALTER TABLE public.tb_project_member ADD CONSTRAINT tb_project_member_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_project_member_project_id_user_id_key' AND conrelid = 'public.tb_project_member'::regclass) THEN
    ALTER TABLE public.tb_project_member ADD CONSTRAINT tb_project_member_project_id_user_id_key UNIQUE (project_id, user_id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_role_pkey' AND conrelid = 'public.tb_role'::regclass) THEN
    ALTER TABLE public.tb_role ADD CONSTRAINT tb_role_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_role_role_code_key' AND conrelid = 'public.tb_role'::regclass) THEN
    ALTER TABLE public.tb_role ADD CONSTRAINT tb_role_role_code_key UNIQUE (role_code);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_role_permission_pkey' AND conrelid = 'public.tb_role_permission'::regclass) THEN
    ALTER TABLE public.tb_role_permission ADD CONSTRAINT tb_role_permission_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_role_permission_role_id_permission_id_key' AND conrelid = 'public.tb_role_permission'::regclass) THEN
    ALTER TABLE public.tb_role_permission ADD CONSTRAINT tb_role_permission_role_id_permission_id_key UNIQUE (role_id, permission_id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_security_policy_pkey' AND conrelid = 'public.tb_security_policy'::regclass) THEN
    ALTER TABLE public.tb_security_policy ADD CONSTRAINT tb_security_policy_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_subscription_pkey' AND conrelid = 'public.tb_subscription'::regclass) THEN
    ALTER TABLE public.tb_subscription ADD CONSTRAINT tb_subscription_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_pkey' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT tb_task_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_completion_percentage' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT chk_completion_percentage CHECK (((completion_percentage >= 0) AND (completion_percentage <= 100)));
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_activity_pkey' AND conrelid = 'public.tb_task_activity'::regclass) THEN
    ALTER TABLE public.tb_task_activity ADD CONSTRAINT tb_task_activity_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_attachment_pkey' AND conrelid = 'public.tb_task_attachment'::regclass) THEN
    ALTER TABLE public.tb_task_attachment ADD CONSTRAINT tb_task_attachment_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_check_item_pkey' AND conrelid = 'public.tb_task_check_item'::regclass) THEN
    ALTER TABLE public.tb_task_check_item ADD CONSTRAINT tb_task_check_item_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_comment_pkey' AND conrelid = 'public.tb_task_comment'::regclass) THEN
    ALTER TABLE public.tb_task_comment ADD CONSTRAINT tb_task_comment_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_dependency_pkey' AND conrelid = 'public.tb_task_dependency'::regclass) THEN
    ALTER TABLE public.tb_task_dependency ADD CONSTRAINT tb_task_dependency_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_task_dependency' AND conrelid = 'public.tb_task_dependency'::regclass) THEN
    ALTER TABLE public.tb_task_dependency ADD CONSTRAINT uq_task_dependency UNIQUE (task_id, depends_on_task_id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_no_self_dependency' AND conrelid = 'public.tb_task_dependency'::regclass) THEN
    ALTER TABLE public.tb_task_dependency ADD CONSTRAINT chk_no_self_dependency CHECK ((task_id <> depends_on_task_id));
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_task_time_tracking_pkey' AND conrelid = 'public.tb_task_time_tracking'::regclass) THEN
    ALTER TABLE public.tb_task_time_tracking ADD CONSTRAINT tb_task_time_tracking_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_test_case_pkey' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT tb_test_case_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_test_execution_pkey' AND conrelid = 'public.tb_test_execution'::regclass) THEN
    ALTER TABLE public.tb_test_execution ADD CONSTRAINT tb_test_execution_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_usage_snapshot_pkey' AND conrelid = 'public.tb_usage_snapshot'::regclass) THEN
    ALTER TABLE public.tb_usage_snapshot ADD CONSTRAINT tb_usage_snapshot_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_pkey' AND conrelid = 'public.tb_user'::regclass) THEN
    ALTER TABLE public.tb_user ADD CONSTRAINT tb_user_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_email_key' AND conrelid = 'public.tb_user'::regclass) THEN
    ALTER TABLE public.tb_user ADD CONSTRAINT tb_user_email_key UNIQUE (email);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_username_key' AND conrelid = 'public.tb_user'::regclass) THEN
    ALTER TABLE public.tb_user ADD CONSTRAINT tb_user_username_key UNIQUE (username);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_event_pkey' AND conrelid = 'public.tb_user_event'::regclass) THEN
    ALTER TABLE public.tb_user_event ADD CONSTRAINT tb_user_event_pkey PRIMARY KEY (event_id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_role_pkey' AND conrelid = 'public.tb_user_role'::regclass) THEN
    ALTER TABLE public.tb_user_role ADD CONSTRAINT tb_user_role_pkey PRIMARY KEY (id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tb_user_role_user_id_role_id_key' AND conrelid = 'public.tb_user_role'::regclass) THEN
    ALTER TABLE public.tb_user_role ADD CONSTRAINT tb_user_role_user_id_role_id_key UNIQUE (user_id, role_id);
  END IF;
END $mig$;

-- ===== constraints: foreign keys (added after all PK/UNIQUE exist) =====
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_org_audit_organization' AND conrelid = 'public.organization_audit_logs'::regclass) THEN
    ALTER TABLE public.organization_audit_logs ADD CONSTRAINT fk_org_audit_organization FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_request_approver' AND conrelid = 'public.tb_change_request'::regclass) THEN
    ALTER TABLE public.tb_change_request ADD CONSTRAINT fk_change_request_approver FOREIGN KEY (approved_by) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_request_project' AND conrelid = 'public.tb_change_request'::regclass) THEN
    ALTER TABLE public.tb_change_request ADD CONSTRAINT fk_change_request_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_request_requester' AND conrelid = 'public.tb_change_request'::regclass) THEN
    ALTER TABLE public.tb_change_request ADD CONSTRAINT fk_change_request_requester FOREIGN KEY (requester_id) REFERENCES tb_user(id) ON DELETE RESTRICT;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_request_reviewer' AND conrelid = 'public.tb_change_request'::regclass) THEN
    ALTER TABLE public.tb_change_request ADD CONSTRAINT fk_change_request_reviewer FOREIGN KEY (reviewer_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_approval_approver' AND conrelid = 'public.tb_change_request_approval'::regclass) THEN
    ALTER TABLE public.tb_change_request_approval ADD CONSTRAINT fk_change_approval_approver FOREIGN KEY (approver_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_approval_request' AND conrelid = 'public.tb_change_request_approval'::regclass) THEN
    ALTER TABLE public.tb_change_request_approval ADD CONSTRAINT fk_change_approval_request FOREIGN KEY (change_request_id) REFERENCES tb_change_request(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_change_impact_request' AND conrelid = 'public.tb_change_request_impact'::regclass) THEN
    ALTER TABLE public.tb_change_request_impact ADD CONSTRAINT fk_change_impact_request FOREIGN KEY (change_request_id) REFERENCES tb_change_request(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_creator' AND conrelid = 'public.tb_document'::regclass) THEN
    ALTER TABLE public.tb_document ADD CONSTRAINT fk_document_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_project' AND conrelid = 'public.tb_document'::regclass) THEN
    ALTER TABLE public.tb_document ADD CONSTRAINT fk_document_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_attachment_document' AND conrelid = 'public.tb_document_attachment'::regclass) THEN
    ALTER TABLE public.tb_document_attachment ADD CONSTRAINT fk_document_attachment_document FOREIGN KEY (document_id) REFERENCES tb_document(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_attachment_uploader' AND conrelid = 'public.tb_document_attachment'::regclass) THEN
    ALTER TABLE public.tb_document_attachment ADD CONSTRAINT fk_document_attachment_uploader FOREIGN KEY (uploader_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_version_creator' AND conrelid = 'public.tb_document_version'::regclass) THEN
    ALTER TABLE public.tb_document_version ADD CONSTRAINT fk_document_version_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_document_version_document' AND conrelid = 'public.tb_document_version'::regclass) THEN
    ALTER TABLE public.tb_document_version ADD CONSTRAINT fk_document_version_document FOREIGN KEY (document_id) REFERENCES tb_document(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_owner' AND conrelid = 'public.tb_project'::regclass) THEN
    ALTER TABLE public.tb_project ADD CONSTRAINT fk_project_owner FOREIGN KEY (owner_id) REFERENCES tb_user(id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_activity_project' AND conrelid = 'public.tb_project_activity'::regclass) THEN
    ALTER TABLE public.tb_project_activity ADD CONSTRAINT fk_project_activity_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_activity_user' AND conrelid = 'public.tb_project_activity'::regclass) THEN
    ALTER TABLE public.tb_project_activity ADD CONSTRAINT fk_project_activity_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_member_project' AND conrelid = 'public.tb_project_member'::regclass) THEN
    ALTER TABLE public.tb_project_member ADD CONSTRAINT fk_project_member_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_member_role' AND conrelid = 'public.tb_project_member'::regclass) THEN
    ALTER TABLE public.tb_project_member ADD CONSTRAINT fk_project_member_role FOREIGN KEY (role_id) REFERENCES tb_role(id);
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_project_member_user' AND conrelid = 'public.tb_project_member'::regclass) THEN
    ALTER TABLE public.tb_project_member ADD CONSTRAINT fk_project_member_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_role_permission_permission' AND conrelid = 'public.tb_role_permission'::regclass) THEN
    ALTER TABLE public.tb_role_permission ADD CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES tb_permission(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_role_permission_role' AND conrelid = 'public.tb_role_permission'::regclass) THEN
    ALTER TABLE public.tb_role_permission ADD CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES tb_role(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_subscription_user' AND conrelid = 'public.tb_subscription'::regclass) THEN
    ALTER TABLE public.tb_subscription ADD CONSTRAINT fk_subscription_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_assignee' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_creator' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT fk_task_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id) ON DELETE RESTRICT;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_parent' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT fk_task_parent FOREIGN KEY (parent_task_id) REFERENCES tb_task(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_project' AND conrelid = 'public.tb_task'::regclass) THEN
    ALTER TABLE public.tb_task ADD CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_activity_project' AND conrelid = 'public.tb_task_activity'::regclass) THEN
    ALTER TABLE public.tb_task_activity ADD CONSTRAINT fk_task_activity_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_activity_task' AND conrelid = 'public.tb_task_activity'::regclass) THEN
    ALTER TABLE public.tb_task_activity ADD CONSTRAINT fk_task_activity_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_attachment_project' AND conrelid = 'public.tb_task_attachment'::regclass) THEN
    ALTER TABLE public.tb_task_attachment ADD CONSTRAINT fk_task_attachment_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_attachment_task' AND conrelid = 'public.tb_task_attachment'::regclass) THEN
    ALTER TABLE public.tb_task_attachment ADD CONSTRAINT fk_task_attachment_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_check_item_project' AND conrelid = 'public.tb_task_check_item'::regclass) THEN
    ALTER TABLE public.tb_task_check_item ADD CONSTRAINT fk_task_check_item_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_check_item_task' AND conrelid = 'public.tb_task_check_item'::regclass) THEN
    ALTER TABLE public.tb_task_check_item ADD CONSTRAINT fk_task_check_item_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_comment_parent' AND conrelid = 'public.tb_task_comment'::regclass) THEN
    ALTER TABLE public.tb_task_comment ADD CONSTRAINT fk_task_comment_parent FOREIGN KEY (parent_comment_id) REFERENCES tb_task_comment(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_comment_task' AND conrelid = 'public.tb_task_comment'::regclass) THEN
    ALTER TABLE public.tb_task_comment ADD CONSTRAINT fk_task_comment_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_comment_user' AND conrelid = 'public.tb_task_comment'::regclass) THEN
    ALTER TABLE public.tb_task_comment ADD CONSTRAINT fk_task_comment_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_dependency_depends_on' AND conrelid = 'public.tb_task_dependency'::regclass) THEN
    ALTER TABLE public.tb_task_dependency ADD CONSTRAINT fk_task_dependency_depends_on FOREIGN KEY (depends_on_task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_dependency_task' AND conrelid = 'public.tb_task_dependency'::regclass) THEN
    ALTER TABLE public.tb_task_dependency ADD CONSTRAINT fk_task_dependency_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_task_time_tracking_task' AND conrelid = 'public.tb_task_time_tracking'::regclass) THEN
    ALTER TABLE public.tb_task_time_tracking ADD CONSTRAINT fk_task_time_tracking_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_case_assignee' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT fk_test_case_assignee FOREIGN KEY (assignee_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_case_creator' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT fk_test_case_creator FOREIGN KEY (creator_id) REFERENCES tb_user(id) ON DELETE RESTRICT;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_case_last_executed_by' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT fk_test_case_last_executed_by FOREIGN KEY (last_executed_by_id) REFERENCES tb_user(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_case_project' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT fk_test_case_project FOREIGN KEY (project_id) REFERENCES tb_project(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_case_task' AND conrelid = 'public.tb_test_case'::regclass) THEN
    ALTER TABLE public.tb_test_case ADD CONSTRAINT fk_test_case_task FOREIGN KEY (task_id) REFERENCES tb_task(id) ON DELETE SET NULL;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_execution_case' AND conrelid = 'public.tb_test_execution'::regclass) THEN
    ALTER TABLE public.tb_test_execution ADD CONSTRAINT fk_test_execution_case FOREIGN KEY (test_case_id) REFERENCES tb_test_case(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_test_execution_executor' AND conrelid = 'public.tb_test_execution'::regclass) THEN
    ALTER TABLE public.tb_test_execution ADD CONSTRAINT fk_test_execution_executor FOREIGN KEY (executor_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_user_role_role' AND conrelid = 'public.tb_user_role'::regclass) THEN
    ALTER TABLE public.tb_user_role ADD CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES tb_role(id) ON DELETE CASCADE;
  END IF;
END $mig$;
DO $mig$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_user_role_user' AND conrelid = 'public.tb_user_role'::regclass) THEN
    ALTER TABLE public.tb_user_role ADD CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES tb_user(id) ON DELETE CASCADE;
  END IF;
END $mig$;

-- ===== indexes =====
CREATE INDEX IF NOT EXISTS idx_org_audit_org_id ON public.organization_audit_logs USING btree (organization_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_org_audit_tenant ON public.organization_audit_logs USING btree (tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_org_active_status ON public.organizations USING btree (is_active, deleted_at) WHERE (deleted_at IS NULL);
CREATE INDEX IF NOT EXISTS idx_org_deleted_at ON public.organizations USING btree (deleted_at) WHERE (deleted_at IS NOT NULL);
CREATE UNIQUE INDEX IF NOT EXISTS idx_org_slug_unique_active ON public.organizations USING btree (slug) WHERE (deleted_at IS NULL);
CREATE INDEX IF NOT EXISTS idx_org_subscription_expires ON public.organizations USING btree (subscription_expires_at, deleted_at) WHERE ((deleted_at IS NULL) AND (subscription_expires_at IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_org_tenant_active ON public.organizations USING btree (tenant_id, deleted_at) WHERE (deleted_at IS NULL);
CREATE INDEX IF NOT EXISTS idx_audit_log_actor_time ON public.tb_audit_log USING btree (actor_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_occurred_at ON public.tb_audit_log USING btree (occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_org_time ON public.tb_audit_log USING btree (organization_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_log_resource ON public.tb_audit_log USING btree (resource_type, resource_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_change_request_project_id ON public.tb_change_request USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_change_request_status ON public.tb_change_request USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_creator_id ON public.tb_document USING btree (creator_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_project_id ON public.tb_document USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_status ON public.tb_document USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_title ON public.tb_document USING btree (title) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_attachment_document_id ON public.tb_document_attachment USING btree (document_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_document_version_document_id ON public.tb_document_version USING btree (document_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_permission_code ON public.tb_permission USING btree (permission_code) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_permission_parent_id ON public.tb_permission USING btree (parent_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_code ON public.tb_project USING btree (code) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_owner_id ON public.tb_project USING btree (owner_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_status ON public.tb_project USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_activity_create_time ON public.tb_project_activity USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_project_activity_project_id ON public.tb_project_activity USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_member_project_id ON public.tb_project_member USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_project_member_user_id ON public.tb_project_member USING btree (user_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_role_code ON public.tb_role USING btree (role_code) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_policy_org ON public.tb_security_policy USING btree (organization_id, deleted);
CREATE INDEX IF NOT EXISTS idx_subscription_status ON public.tb_subscription USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_subscription_user_id ON public.tb_subscription USING btree (user_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_assignee_id ON public.tb_task USING btree (assignee_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_due_date ON public.tb_task USING btree (due_date) WHERE ((deleted = false) AND (status <> 2));
CREATE INDEX IF NOT EXISTS idx_task_parent_id ON public.tb_task USING btree (parent_task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_priority ON public.tb_task USING btree (priority) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_project_id ON public.tb_task USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_status ON public.tb_task USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_activity_created_at ON public.tb_task_activity USING btree (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_task_activity_task_id ON public.tb_task_activity USING btree (task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_attachment_task_id ON public.tb_task_attachment USING btree (task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_check_item_task_id ON public.tb_task_check_item USING btree (task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_comment_task_id ON public.tb_task_comment USING btree (task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_task_time_tracking_task_id ON public.tb_task_time_tracking USING btree (task_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_test_case_project_id ON public.tb_test_case USING btree (project_id) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_test_case_status ON public.tb_test_case USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_user_email ON public.tb_user USING btree (email) WHERE ((deleted = false) AND (email IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_user_status ON public.tb_user USING btree (status) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_user_username ON public.tb_user USING btree (username) WHERE (deleted = false);

-- ===== comments =====
COMMENT ON TABLE public.organization_audit_logs IS '组织操作审计日志';
COMMENT ON TABLE public.tb_security_policy IS '安全策略配置表';
COMMENT ON COLUMN public.organizations.tenant_id IS '租户ID,用于多租户隔离';
COMMENT ON COLUMN public.organizations.version IS '版本号,用于乐观锁';
COMMENT ON COLUMN public.tb_audit_log.before_payload IS '变更前负载数据(JSON格式)';
COMMENT ON COLUMN public.tb_audit_log.after_payload IS '变更后负载数据(JSON格式)';
COMMENT ON COLUMN public.tb_security_policy.name IS '策略名称';
COMMENT ON COLUMN public.tb_security_policy.scope IS '作用域：GLOBAL/USER_SESSION/DOCUMENT等';
COMMENT ON COLUMN public.tb_security_policy.risk_level IS '风险等级：LOW/MEDIUM/HIGH/CRITICAL';
COMMENT ON COLUMN public.tb_security_policy.enabled IS '是否启用';
COMMENT ON COLUMN public.tb_security_policy.organization_id IS '组织ID';

