-- PeopleHub V1 初始化结构（MySQL 8 语法，兼容 H2 MODE=MySQL）

-- ============ 系统 ============
CREATE TABLE sys_user (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(64)  NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    display_name   VARCHAR(64)  NOT NULL,
    employee_id    BIGINT,
    status         TINYINT      NOT NULL DEFAULT 1,
    builtin        TINYINT      NOT NULL DEFAULT 0,
    failed_count   INT          NOT NULL DEFAULT 0,
    locked_until   DATETIME,
    last_login_at  DATETIME,
    created_by     BIGINT,
    created_at     DATETIME,
    updated_by     BIGINT,
    updated_at     DATETIME,
    CONSTRAINT uk_user_username UNIQUE (username)
);

CREATE TABLE sys_role (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(64)  NOT NULL,
    name         VARCHAR(64)  NOT NULL,
    description  VARCHAR(255),
    builtin      TINYINT      NOT NULL DEFAULT 0,
    data_scope   VARCHAR(32)  NOT NULL DEFAULT 'SELF',
    created_by   BIGINT,
    created_at   DATETIME,
    updated_by   BIGINT,
    updated_at   DATETIME,
    CONSTRAINT uk_role_code UNIQUE (code)
);

CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE sys_role_permission (
    role_id         BIGINT      NOT NULL,
    permission_code VARCHAR(64) NOT NULL,
    PRIMARY KEY (role_id, permission_code)
);

CREATE TABLE sys_role_dept (
    role_id BIGINT NOT NULL,
    dept_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, dept_id)
);

CREATE TABLE sys_refresh_token (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT      NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  DATETIME    NOT NULL,
    revoked     TINYINT     NOT NULL DEFAULT 0,
    created_at  DATETIME    NOT NULL,
    CONSTRAINT uk_refresh_token UNIQUE (token_hash)
);
CREATE INDEX idx_refresh_user ON sys_refresh_token (user_id);

CREATE TABLE sys_audit_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT,
    username       VARCHAR(64),
    module         VARCHAR(32)  NOT NULL,
    action         VARCHAR(64)  NOT NULL,
    target         VARCHAR(255),
    method         VARCHAR(10),
    uri            VARCHAR(255),
    ip             VARCHAR(64),
    user_agent     VARCHAR(255),
    success        TINYINT      NOT NULL DEFAULT 1,
    error_message  VARCHAR(500),
    duration_ms    BIGINT,
    created_at     DATETIME     NOT NULL
);
CREATE INDEX idx_audit_created ON sys_audit_log (created_at);
CREATE INDEX idx_audit_user ON sys_audit_log (username);

CREATE TABLE sys_sequence (
    name          VARCHAR(64) PRIMARY KEY,
    current_value BIGINT      NOT NULL
);

-- ============ 组织 ============
CREATE TABLE org_company (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    code          VARCHAR(32)  NOT NULL,
    name          VARCHAR(128) NOT NULL,
    short_name    VARCHAR(64),
    credit_code   VARCHAR(32),
    legal_person  VARCHAR(64),
    address       VARCHAR(255),
    status        TINYINT      NOT NULL DEFAULT 1,
    sort          INT          NOT NULL DEFAULT 0,
    created_by    BIGINT,
    created_at    DATETIME,
    updated_by    BIGINT,
    updated_at    DATETIME,
    CONSTRAINT uk_company_code UNIQUE (code)
);

CREATE TABLE org_department (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id        BIGINT       NOT NULL,
    parent_id         BIGINT       NOT NULL DEFAULT 0,
    path              VARCHAR(512) NOT NULL DEFAULT '/',
    code              VARCHAR(32)  NOT NULL,
    name              VARCHAR(64)  NOT NULL,
    manager_id        BIGINT,
    headcount_budget  INT,
    status            TINYINT      NOT NULL DEFAULT 1,
    sort              INT          NOT NULL DEFAULT 0,
    created_by        BIGINT,
    created_at        DATETIME,
    updated_by        BIGINT,
    updated_at        DATETIME,
    CONSTRAINT uk_dept_code UNIQUE (code)
);
CREATE INDEX idx_dept_company ON org_department (company_id);
CREATE INDEX idx_dept_path ON org_department (path);

CREATE TABLE org_position (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(32)  NOT NULL,
    name         VARCHAR(64)  NOT NULL,
    category     VARCHAR(8)   NOT NULL,
    dept_id      BIGINT,
    description  VARCHAR(500),
    status       TINYINT      NOT NULL DEFAULT 1,
    sort         INT          NOT NULL DEFAULT 0,
    created_by   BIGINT,
    created_at   DATETIME,
    updated_by   BIGINT,
    updated_at   DATETIME,
    CONSTRAINT uk_position_code UNIQUE (code)
);

CREATE TABLE org_grade (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(16) NOT NULL,
    name        VARCHAR(64) NOT NULL,
    sequence    VARCHAR(8)  NOT NULL,
    level       INT         NOT NULL,
    sort        INT         NOT NULL DEFAULT 0,
    created_by  BIGINT,
    created_at  DATETIME,
    updated_by  BIGINT,
    updated_at  DATETIME,
    CONSTRAINT uk_grade_code UNIQUE (code)
);

-- ============ 员工 ============
CREATE TABLE hr_employee (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    emp_no              VARCHAR(32)  NOT NULL,
    name                VARCHAR(64)  NOT NULL,
    gender              VARCHAR(8)   NOT NULL,
    mobile_enc          VARCHAR(255) NOT NULL,
    mobile_hash         VARCHAR(64)  NOT NULL,
    work_email          VARCHAR(128),
    id_type             VARCHAR(32)  NOT NULL,
    id_number_enc       VARCHAR(255) NOT NULL,
    id_number_hash      VARCHAR(64)  NOT NULL,
    birth_date          DATE,
    nationality         VARCHAR(32),
    ethnicity           VARCHAR(32),
    marital_status      VARCHAR(16),
    political_status    VARCHAR(32),
    highest_education   VARCHAR(16),
    household_type      VARCHAR(16),
    household_address   VARCHAR(255),
    current_address     VARCHAR(255),
    personal_email      VARCHAR(128),
    bank_name           VARCHAR(64),
    bank_account_enc    VARCHAR(255),
    first_work_date     DATE,
    company_id          BIGINT       NOT NULL,
    dept_id             BIGINT       NOT NULL,
    position_id         BIGINT,
    grade_id            BIGINT,
    manager_id          BIGINT,
    employment_type     VARCHAR(32)  NOT NULL,
    status              VARCHAR(16)  NOT NULL,
    work_location       VARCHAR(64),
    hire_date           DATE         NOT NULL,
    probation_months    INT          NOT NULL DEFAULT 0,
    probation_end_date  DATE,
    regular_date        DATE,
    resign_date         DATE,
    resign_type         VARCHAR(32),
    resign_reason       VARCHAR(500),
    remark              VARCHAR(500),
    created_by          BIGINT,
    created_at          DATETIME,
    updated_by          BIGINT,
    updated_at          DATETIME,
    CONSTRAINT uk_employee_no UNIQUE (emp_no)
);
CREATE INDEX idx_emp_dept ON hr_employee (dept_id);
CREATE INDEX idx_emp_company ON hr_employee (company_id);
CREATE INDEX idx_emp_status ON hr_employee (status);
CREATE INDEX idx_emp_mobile_hash ON hr_employee (mobile_hash);
CREATE INDEX idx_emp_id_hash ON hr_employee (id_number_hash);

CREATE TABLE hr_job_assignment (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id      BIGINT      NOT NULL,
    company_id       BIGINT      NOT NULL,
    dept_id          BIGINT      NOT NULL,
    position_id      BIGINT,
    grade_id         BIGINT,
    manager_id       BIGINT,
    employment_type  VARCHAR(32) NOT NULL,
    work_location    VARCHAR(64),
    effective_from   DATE        NOT NULL,
    effective_to     DATE,
    change_id        BIGINT,
    change_type      VARCHAR(16),
    created_at       DATETIME
);
CREATE INDEX idx_assign_emp ON hr_job_assignment (employee_id, effective_from);

CREATE TABLE hr_employee_change (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id     BIGINT       NOT NULL,
    type            VARCHAR(16)  NOT NULL,
    status          VARCHAR(16)  NOT NULL,
    effective_date  DATE         NOT NULL,
    reason          VARCHAR(500),
    payload         TEXT,
    before_json     TEXT,
    after_json      TEXT,
    summary         VARCHAR(500),
    effective_at    DATETIME,
    cancelled_at    DATETIME,
    cancel_reason   VARCHAR(500),
    created_by      BIGINT,
    created_at      DATETIME,
    updated_by      BIGINT,
    updated_at      DATETIME
);
CREATE INDEX idx_change_emp ON hr_employee_change (employee_id);
CREATE INDEX idx_change_status_date ON hr_employee_change (status, effective_date);

CREATE TABLE hr_education (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id  BIGINT       NOT NULL,
    school       VARCHAR(128) NOT NULL,
    major        VARCHAR(128),
    degree       VARCHAR(16),
    start_date   DATE,
    end_date     DATE,
    full_time    TINYINT      NOT NULL DEFAULT 1
);
CREATE INDEX idx_edu_emp ON hr_education (employee_id);

CREATE TABLE hr_work_experience (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id   BIGINT       NOT NULL,
    company       VARCHAR(128) NOT NULL,
    position      VARCHAR(64),
    start_date    DATE,
    end_date      DATE,
    leave_reason  VARCHAR(255)
);
CREATE INDEX idx_exp_emp ON hr_work_experience (employee_id);

CREATE TABLE hr_emergency_contact (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id  BIGINT      NOT NULL,
    name         VARCHAR(64) NOT NULL,
    relation     VARCHAR(32),
    mobile       VARCHAR(32) NOT NULL
);
CREATE INDEX idx_contact_emp ON hr_emergency_contact (employee_id);

CREATE TABLE hr_attachment (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id   BIGINT       NOT NULL,
    category      VARCHAR(32)  NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    storage_path  VARCHAR(500) NOT NULL,
    size          BIGINT       NOT NULL,
    content_type  VARCHAR(128),
    created_by    BIGINT,
    created_at    DATETIME
);
CREATE INDEX idx_attach_emp ON hr_attachment (employee_id);

CREATE TABLE hr_contract (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id       BIGINT      NOT NULL,
    company_id        BIGINT      NOT NULL,
    contract_no       VARCHAR(64) NOT NULL,
    type              VARCHAR(32) NOT NULL,
    status            VARCHAR(16) NOT NULL,
    start_date        DATE        NOT NULL,
    end_date          DATE,
    sign_date         DATE        NOT NULL,
    sign_seq          INT         NOT NULL DEFAULT 1,
    previous_id       BIGINT,
    terminate_date    DATE,
    terminate_reason  VARCHAR(500),
    remark            VARCHAR(500),
    created_by        BIGINT,
    created_at        DATETIME,
    updated_by        BIGINT,
    updated_at        DATETIME,
    CONSTRAINT uk_contract_no UNIQUE (contract_no)
);
CREATE INDEX idx_contract_emp ON hr_contract (employee_id);
CREATE INDEX idx_contract_status_end ON hr_contract (status, end_date);
