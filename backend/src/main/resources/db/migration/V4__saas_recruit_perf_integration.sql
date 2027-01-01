-- PeopleHub V4: 多租户 SaaS + 招聘看板 + 绩效考核 + 飞书/钉钉/企业微信对接

-- ============ 多租户 SaaS ============
CREATE TABLE sys_tenant (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(32)  NOT NULL,
    name            VARCHAR(128) NOT NULL,
    plan_code       VARCHAR(32)  NOT NULL DEFAULT 'PRO',
    max_employees   INT          NOT NULL DEFAULT 500,
    contact_name    VARCHAR(64),
    contact_email   VARCHAR(128),
    expire_date     DATE,
    status          TINYINT      NOT NULL DEFAULT 1,
    created_by      BIGINT,
    created_at      DATETIME,
    updated_by      BIGINT,
    updated_at      DATETIME,
    CONSTRAINT uk_tenant_code UNIQUE (code)
);

-- 兼容现有单公司多法人数据，默认归属租户 1
ALTER TABLE org_company ADD COLUMN tenant_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE sys_user ADD COLUMN tenant_id BIGINT NOT NULL DEFAULT 1;

-- ============ 招聘看板 ============
CREATE TABLE rec_job (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    title         VARCHAR(128) NOT NULL,
    dept_id       BIGINT,
    headcount     INT          NOT NULL DEFAULT 1,
    salary_range  VARCHAR(64),
    city          VARCHAR(32),
    description   VARCHAR(1000),
    status        VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
    created_by    BIGINT,
    created_at    DATETIME,
    updated_by    BIGINT,
    updated_at    DATETIME
);

CREATE TABLE rec_candidate (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id          BIGINT       NOT NULL,
    name            VARCHAR(64)  NOT NULL,
    mobile          VARCHAR(32),
    email           VARCHAR(128),
    source          VARCHAR(32)  DEFAULT 'BOSS',
    stage           VARCHAR(16)  NOT NULL DEFAULT 'APPLIED',
    rating          INT,
    interview_time  VARCHAR(32),
    remark          VARCHAR(500),
    employee_id     BIGINT,
    created_by      BIGINT,
    created_at      DATETIME,
    updated_by      BIGINT,
    updated_at      DATETIME
);
CREATE INDEX idx_rec_cand_job ON rec_candidate (job_id, stage);

-- ============ 绩效考核 ============
CREATE TABLE perf_cycle (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(128) NOT NULL,
    period      VARCHAR(32)  NOT NULL,
    start_date  DATE,
    end_date    DATE,
    status      VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
    created_by  BIGINT,
    created_at  DATETIME,
    updated_by  BIGINT,
    updated_at  DATETIME
);

CREATE TABLE perf_review (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    cycle_id         BIGINT        NOT NULL,
    employee_id      BIGINT        NOT NULL,
    reviewer_id      BIGINT,
    self_summary     VARCHAR(1000),
    self_score       DECIMAL(5, 2),
    manager_comment  VARCHAR(1000),
    manager_score    DECIMAL(5, 2),
    final_grade      VARCHAR(8),
    status           VARCHAR(16)   NOT NULL DEFAULT 'SELF_EVAL',
    created_by       BIGINT,
    created_at       DATETIME,
    updated_by       BIGINT,
    updated_at       DATETIME,
    CONSTRAINT uk_perf_cycle_emp UNIQUE (cycle_id, employee_id)
);

-- ============ 飞书 / 钉钉 / 企业微信对接 ============
CREATE TABLE int_webhook_config (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    provider     VARCHAR(16)  NOT NULL,
    name         VARCHAR(64)  NOT NULL,
    webhook_url  VARCHAR(500) NOT NULL,
    secret       VARCHAR(255),
    events       VARCHAR(255) NOT NULL DEFAULT 'ONBOARD,LEAVE,PAYROLL,CONTRACT',
    enabled      TINYINT      NOT NULL DEFAULT 1,
    created_by   BIGINT,
    created_at   DATETIME,
    updated_by   BIGINT,
    updated_at   DATETIME
);

CREATE TABLE int_delivery_log (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_id         BIGINT,
    provider          VARCHAR(16)  NOT NULL,
    event_type        VARCHAR(32)  NOT NULL,
    title             VARCHAR(255),
    payload           TEXT,
    success           TINYINT      NOT NULL DEFAULT 1,
    response_message  VARCHAR(500),
    created_at        DATETIME     NOT NULL
);
CREATE INDEX idx_int_log_created ON int_delivery_log (created_at);
