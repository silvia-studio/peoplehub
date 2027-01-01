-- PeopleHub V2: 可配置审批流 + 假期管理 + 考勤管理

-- ============ 审批流 ============
CREATE TABLE wf_template (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(32)  NOT NULL,
    name         VARCHAR(64)  NOT NULL,
    description  VARCHAR(255),
    status       TINYINT      NOT NULL DEFAULT 1,
    steps_json   TEXT         NOT NULL,
    created_by   BIGINT,
    created_at   DATETIME,
    updated_by   BIGINT,
    updated_at   DATETIME,
    CONSTRAINT uk_wf_tpl_code UNIQUE (code)
);

CREATE TABLE wf_instance (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id        BIGINT       NOT NULL,
    template_code      VARCHAR(32)  NOT NULL,
    biz_type           VARCHAR(32)  NOT NULL,
    biz_id             BIGINT,
    title              VARCHAR(255) NOT NULL,
    applicant_id       BIGINT,
    applicant_user_id  BIGINT       NOT NULL,
    current_step_index INT          NOT NULL DEFAULT 0,
    status             VARCHAR(16)  NOT NULL,
    payload_json       TEXT,
    completed_at       DATETIME,
    created_by         BIGINT,
    created_at         DATETIME,
    updated_by         BIGINT,
    updated_at         DATETIME
);
CREATE INDEX idx_wf_inst_biz ON wf_instance (biz_type, biz_id);
CREATE INDEX idx_wf_inst_applicant ON wf_instance (applicant_user_id);
CREATE INDEX idx_wf_inst_status ON wf_instance (status);

CREATE TABLE wf_task (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    instance_id       BIGINT       NOT NULL,
    step_index        INT          NOT NULL,
    step_name         VARCHAR(64)  NOT NULL,
    assignee_user_id  BIGINT       NOT NULL,
    assignee_name     VARCHAR(64),
    status            VARCHAR(16)  NOT NULL,
    comment           VARCHAR(500),
    acted_at          DATETIME,
    created_at        DATETIME
);
CREATE INDEX idx_wf_task_inst ON wf_task (instance_id, step_index);
CREATE INDEX idx_wf_task_assignee ON wf_task (assignee_user_id, status);

-- ============ 假期 ============
CREATE TABLE lv_type (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(32)  NOT NULL,
    name            VARCHAR(64)  NOT NULL,
    paid            TINYINT      NOT NULL DEFAULT 1,
    deduct_balance  TINYINT      NOT NULL DEFAULT 0,
    color           VARCHAR(16)  NOT NULL DEFAULT '#0e7c86',
    status          TINYINT      NOT NULL DEFAULT 1,
    sort            INT          NOT NULL DEFAULT 0,
    created_by      BIGINT,
    created_at      DATETIME,
    updated_by      BIGINT,
    updated_at      DATETIME,
    CONSTRAINT uk_lv_type_code UNIQUE (code)
);

CREATE TABLE lv_balance (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id      BIGINT        NOT NULL,
    leave_type_code  VARCHAR(32)   NOT NULL,
    leave_year       INT           NOT NULL,
    total_days       DECIMAL(6, 2) NOT NULL DEFAULT 0,
    used_days        DECIMAL(6, 2) NOT NULL DEFAULT 0,
    frozen_days      DECIMAL(6, 2) NOT NULL DEFAULT 0,
    updated_at       DATETIME,
    CONSTRAINT uk_lv_balance UNIQUE (employee_id, leave_type_code, leave_year)
);

CREATE TABLE lv_balance_log (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id      BIGINT        NOT NULL,
    leave_type_code  VARCHAR(32)   NOT NULL,
    leave_year       INT           NOT NULL,
    delta_days       DECIMAL(6, 2) NOT NULL,
    biz_type         VARCHAR(32),
    biz_id           BIGINT,
    reason           VARCHAR(255),
    created_by       BIGINT,
    created_at       DATETIME
);
CREATE INDEX idx_lv_log_emp ON lv_balance_log (employee_id, leave_year);

CREATE TABLE lv_request (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id           BIGINT        NOT NULL,
    leave_type_code       VARCHAR(32)   NOT NULL,
    start_date            DATE          NOT NULL,
    end_date              DATE          NOT NULL,
    start_half            VARCHAR(4)    NOT NULL DEFAULT 'AM',
    end_half              VARCHAR(4)    NOT NULL DEFAULT 'PM',
    days                  DECIMAL(6, 2) NOT NULL,
    reason                VARCHAR(500),
    status                VARCHAR(16)   NOT NULL,
    workflow_instance_id  BIGINT,
    created_by            BIGINT,
    created_at            DATETIME,
    updated_by            BIGINT,
    updated_at            DATETIME
);
CREATE INDEX idx_lv_req_emp ON lv_request (employee_id, start_date);
CREATE INDEX idx_lv_req_status ON lv_request (status);

-- ============ 考勤 ============
CREATE TABLE att_shift (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                 VARCHAR(32)   NOT NULL,
    name                 VARCHAR(64)   NOT NULL,
    work_start           VARCHAR(5)    NOT NULL,
    work_end             VARCHAR(5)    NOT NULL,
    break_start          VARCHAR(5),
    break_end            VARCHAR(5),
    late_grace_minutes   INT           NOT NULL DEFAULT 5,
    early_grace_minutes  INT           NOT NULL DEFAULT 0,
    work_hours           DECIMAL(4, 2) NOT NULL DEFAULT 8.00,
    is_default           TINYINT       NOT NULL DEFAULT 0,
    status               TINYINT       NOT NULL DEFAULT 1,
    created_by           BIGINT,
    created_at           DATETIME,
    updated_by           BIGINT,
    updated_at           DATETIME,
    CONSTRAINT uk_att_shift_code UNIQUE (code)
);

CREATE TABLE att_holiday (
    holiday_date  DATE         PRIMARY KEY,
    name          VARCHAR(64)  NOT NULL,
    type          VARCHAR(16)  NOT NULL,
    cal_year      INT          NOT NULL
);
CREATE INDEX idx_att_holiday_year ON att_holiday (cal_year);

CREATE TABLE att_punch (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id  BIGINT      NOT NULL,
    punch_time   DATETIME    NOT NULL,
    punch_type   VARCHAR(8)  NOT NULL DEFAULT 'AUTO',
    source       VARCHAR(16) NOT NULL DEFAULT 'WEB',
    remark       VARCHAR(255),
    created_at   DATETIME
);
CREATE INDEX idx_att_punch_emp_time ON att_punch (employee_id, punch_time);

CREATE TABLE att_daily (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id      BIGINT        NOT NULL,
    work_date        DATE          NOT NULL,
    shift_id         BIGINT,
    first_in         DATETIME,
    last_out         DATETIME,
    status           VARCHAR(16)   NOT NULL,
    late_minutes     INT           NOT NULL DEFAULT 0,
    early_minutes    INT           NOT NULL DEFAULT 0,
    overtime_hours   DECIMAL(5, 2) NOT NULL DEFAULT 0,
    leave_type_code  VARCHAR(32),
    remark           VARCHAR(255),
    CONSTRAINT uk_att_daily UNIQUE (employee_id, work_date)
);

CREATE TABLE att_overtime (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id           BIGINT        NOT NULL,
    work_date             DATE          NOT NULL,
    start_time            VARCHAR(5)    NOT NULL,
    end_time              VARCHAR(5)    NOT NULL,
    hours                 DECIMAL(5, 2) NOT NULL,
    comp_type             VARCHAR(16)   NOT NULL DEFAULT 'COMP_OFF',
    reason                VARCHAR(500),
    status                VARCHAR(16)   NOT NULL,
    workflow_instance_id  BIGINT,
    created_by            BIGINT,
    created_at            DATETIME,
    updated_by            BIGINT,
    updated_at            DATETIME
);
CREATE INDEX idx_att_ot_emp ON att_overtime (employee_id, work_date);

CREATE TABLE att_monthly (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    month_key       VARCHAR(7)    NOT NULL,
    employee_id     BIGINT        NOT NULL,
    dept_id         BIGINT,
    should_days     DECIMAL(5, 2) NOT NULL DEFAULT 0,
    actual_days     DECIMAL(5, 2) NOT NULL DEFAULT 0,
    late_count      INT           NOT NULL DEFAULT 0,
    late_minutes    INT           NOT NULL DEFAULT 0,
    early_count     INT           NOT NULL DEFAULT 0,
    early_minutes   INT           NOT NULL DEFAULT 0,
    absent_days     DECIMAL(5, 2) NOT NULL DEFAULT 0,
    leave_days      DECIMAL(5, 2) NOT NULL DEFAULT 0,
    overtime_hours  DECIMAL(6, 2) NOT NULL DEFAULT 0,
    locked          TINYINT       NOT NULL DEFAULT 0,
    locked_at       DATETIME,
    locked_by       BIGINT,
    CONSTRAINT uk_att_monthly UNIQUE (month_key, employee_id)
);
