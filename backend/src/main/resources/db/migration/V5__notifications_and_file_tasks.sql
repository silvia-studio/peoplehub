-- PeopleHub V5: 站内通知中心 + 通用异步文件任务引擎

-- ============ 站内通知 ============
CREATE TABLE sys_notification (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    category    VARCHAR(32)  NOT NULL DEFAULT 'SYSTEM',
    title       VARCHAR(255) NOT NULL,
    content     VARCHAR(1000),
    link_url    VARCHAR(255),
    is_read     TINYINT      NOT NULL DEFAULT 0,
    read_at     DATETIME,
    created_at  DATETIME     NOT NULL
);
CREATE INDEX idx_notif_user_read ON sys_notification (user_id, is_read, id);

-- ============ 通用异步文件任务 ============
CREATE TABLE file_task (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT       NOT NULL,
    module              VARCHAR(32)  NOT NULL,
    task_type           VARCHAR(16)  NOT NULL,
    status              VARCHAR(24)  NOT NULL,
    file_name           VARCHAR(255),
    total_rows          INT          NOT NULL DEFAULT 0,
    processed_rows      INT          NOT NULL DEFAULT 0,
    success_rows        INT          NOT NULL DEFAULT 0,
    failed_rows         INT          NOT NULL DEFAULT 0,
    error_message       VARCHAR(500),
    error_artifact_path VARCHAR(500),
    started_at          DATETIME,
    finished_at         DATETIME,
    created_at          DATETIME     NOT NULL
);
CREATE INDEX idx_file_task_user ON file_task (user_id, id);

CREATE TABLE file_task_error (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id        BIGINT        NOT NULL,
    row_no         INT           NOT NULL,
    raw_data       VARCHAR(1000),
    error_message  VARCHAR(500)  NOT NULL
);
CREATE INDEX idx_file_task_err_task ON file_task_error (task_id, row_no);
