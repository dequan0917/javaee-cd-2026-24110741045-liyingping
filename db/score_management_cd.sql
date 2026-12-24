-- ============================================================
-- 班级学生成绩管理系统（课程设计版）数据库脚本
-- 库名：score_management_cd    字符集：utf8mb4
-- 说明：脚本可重复执行（CREATE ... IF NOT EXISTS + INSERT IGNORE）
-- 演示账号：教师 teacher1 / teacher2，学生 20230001 ~ 20230004
-- 演示密码：均为 123456，数据库中存 PBKDF2-HMAC-SHA256 摘要，不存明文
-- ============================================================

CREATE DATABASE IF NOT EXISTS score_management_cd
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE score_management_cd;

-- ------------------------------------------------------------
-- 1. 用户表：教师与学生共用，role 区分角色
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username         VARCHAR(50)  NOT NULL                COMMENT '登录账号：教师为工号/拼音账号，学生为学号',
    password         VARCHAR(200) NOT NULL                COMMENT 'PBKDF2 口令摘要：pbkdf2_sha256$迭代次数$盐(Base64)$摘要(Base64)',
    real_name        VARCHAR(50)  NOT NULL                COMMENT '真实姓名',
    role             VARCHAR(20)  NOT NULL                COMMENT '角色：TEACHER / STUDENT',
    class_name       VARCHAR(50)  DEFAULT NULL            COMMENT '行政班级（学生填写）',
    status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE / DISABLED',
    login_fail_count INT          NOT NULL DEFAULT 0      COMMENT '连续登录失败次数',
    lock_until       DATETIME     DEFAULT NULL            COMMENT '临时锁定截止时间（连续失败 5 次锁定 10 分钟）',
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT chk_user_role   CHECK (role IN ('TEACHER', 'STUDENT')),
    CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表（教师 / 学生）';

-- ------------------------------------------------------------
-- 2. 科目表：科目独立成表，由教师任教（teacher_id）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS subject (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    code       VARCHAR(20)  NOT NULL                COMMENT '科目代码，如 CS101',
    name       VARCHAR(100) NOT NULL                COMMENT '科目名称',
    credit     DECIMAL(3,1) NOT NULL                COMMENT '学分（0.5 ~ 10）',
    term       VARCHAR(20)  NOT NULL                COMMENT '学期，如 2026-2027-1',
    teacher_id BIGINT       NOT NULL                COMMENT '任课教师（user.id）',
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_subject_code (code),
    UNIQUE KEY uk_subject_name_term (name, term),
    KEY idx_subject_teacher (teacher_id),
    CONSTRAINT fk_subject_teacher FOREIGN KEY (teacher_id) REFERENCES `user` (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_subject_credit CHECK (credit > 0 AND credit <= 10)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='科目表';

-- ------------------------------------------------------------
-- 3. 成绩表：状态流转 NORMAL（有效） <-> VOID（已作废）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS score (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id BIGINT       NOT NULL                COMMENT '学生（user.id，role=STUDENT）',
    subject_id BIGINT       NOT NULL                COMMENT '科目（subject.id）',
    score      DECIMAL(5,2) NOT NULL                COMMENT '成绩，0 ~ 100，两位小数',
    exam_date  DATE         NOT NULL                COMMENT '考试日期，不得晚于录入当天',
    status     VARCHAR(10)  NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL 有效 / VOID 已作废',
    created_by BIGINT       DEFAULT NULL            COMMENT '录入教师（user.id）',
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_score_student_subject_date (student_id, subject_id, exam_date),
    KEY idx_score_student_status (student_id, status),
    KEY idx_score_subject_status (subject_id, status),
    KEY idx_score_exam_date (exam_date),
    CONSTRAINT fk_score_student FOREIGN KEY (student_id) REFERENCES `user` (id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_score_subject FOREIGN KEY (subject_id) REFERENCES subject (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_score_creator FOREIGN KEY (created_by) REFERENCES `user` (id)
        ON UPDATE CASCADE ON DELETE SET NULL,
    CONSTRAINT chk_score_range  CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT chk_score_status CHECK (status IN ('NORMAL', 'VOID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成绩表';

-- ------------------------------------------------------------
-- 4. 成绩审计表：新增 / 修改 / 作废 / 恢复 全量留痕（只增不改）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS score_audit (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    score_id      BIGINT       NOT NULL                COMMENT '被操作的成绩 id',
    action        VARCHAR(20)  NOT NULL                COMMENT '动作：CREATE / UPDATE / VOID / RESTORE',
    old_score     DECIMAL(5,2) DEFAULT NULL            COMMENT '变更前分数',
    new_score     DECIMAL(5,2) DEFAULT NULL            COMMENT '变更后分数',
    old_exam_date DATE         DEFAULT NULL            COMMENT '变更前考试日期',
    new_exam_date DATE         DEFAULT NULL            COMMENT '变更后考试日期',
    old_status    VARCHAR(10)  DEFAULT NULL            COMMENT '变更前状态',
    new_status    VARCHAR(10)  DEFAULT NULL            COMMENT '变更后状态',
    reason        VARCHAR(200) DEFAULT NULL            COMMENT '操作原因（修改 / 作废 / 恢复必填）',
    operator_id   BIGINT       NOT NULL                COMMENT '操作教师（user.id）',
    operator_name VARCHAR(50)  NOT NULL                COMMENT '操作教师姓名快照（审计不可变）',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_audit_score (score_id),
    KEY idx_audit_operator_time (operator_id, created_at),
    CONSTRAINT chk_audit_action CHECK (action IN ('CREATE', 'UPDATE', 'VOID', 'RESTORE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成绩操作审计表';

-- ------------------------------------------------------------
-- 5. 初始化数据（固定 id，INSERT IGNORE 保证重复执行不重复插入）
-- ------------------------------------------------------------
INSERT IGNORE INTO `user` (id, username, password, real_name, role, class_name, status) VALUES

    (1, 'teacher1', 'pbkdf2_sha256$120000$IfRFkuUSMb1naECtlLzmfA==$csmClgn+hxYogMBQvrAhcKP2HFE52AKRuL4BwvO2HEA=', '张伟', 'TEACHER', NULL, 'ACTIVE'),
    (2, 'teacher2', 'pbkdf2_sha256$120000$WBtyK6DAM/qCCOznQ7tTbA==$HbgEkXpZx/tvFHBrbaKkmzqtOeWqu1AaaLdoHmFieMw=', '李娜', 'TEACHER', NULL, 'ACTIVE'),
    (3, '20230001', 'pbkdf2_sha256$120000$sIAyBTmDGaNdVSs9yO8bjg==$IlaeCpcULYWJbPhfyyldQNvXj+ScFySlIuwnPPYxk64=', '李小明', 'STUDENT', '24软工一班', 'ACTIVE'),
    (4, '20230002', 'pbkdf2_sha256$120000$I9Vr17a6EB0Z0w8IHHZp9Q==$EsLCodzUbaOZPi4otM+grkXQqTbWW1QXiWy3NXHKlhQ=', '王小华', 'STUDENT', '24软工一班', 'ACTIVE'),
    (5, '20230003', 'pbkdf2_sha256$120000$QbavYlenBVTFp7NzO0C5lg==$ZmsOubJi9LrvJiaB28yjGHMPZTzBN232bx3PtR+qQrM=', '赵小雨', 'STUDENT', '24软工一班', 'ACTIVE'),
    (6, '20230004', 'pbkdf2_sha256$120000$roc0n9KEoVkBWJ40PwUSaQ==$nolUT8U0qe1AHQVxCnvOkvyoG0cCSdptaxAeUWPhLeY=', '陈小满', 'STUDENT', '24软工一班', 'ACTIVE');


INSERT IGNORE INTO subject (id, code, name, credit, term, teacher_id) VALUES
    (1, 'CS101', 'Java程序设计', 4.0, '2026-2027-1', 1),
    (2, 'CS102', '数据库原理',   3.5, '2026-2027-1', 1),
    (3, 'CS201', '数据结构',     4.0, '2026-2027-1', 2),
    (4, 'MA101', '高等数学',     4.0, '2026-2027-1', 2);

-- 4 名学生 × 4 门科目 = 16 条初始成绩（考试日期 2026-11-10 / 11-12 / 11-15 / 11-18）
INSERT IGNORE INTO score (id, student_id, subject_id, score, exam_date, status, created_by) VALUES
    ( 1, 3, 1, 92.00, '2026-11-10', 'NORMAL', 1),
    ( 2, 3, 2, 85.50, '2026-11-12', 'NORMAL', 1),
    ( 3, 3, 3, 88.00, '2026-11-15', 'NORMAL', 2),
    ( 4, 3, 4, 78.00, '2026-11-18', 'NORMAL', 2),
    ( 5, 4, 1, 64.00, '2026-11-10', 'NORMAL', 1),
    ( 6, 4, 2, 58.00, '2026-11-12', 'NORMAL', 1),
    ( 7, 4, 3, 42.00, '2026-11-15', 'NORMAL', 2),
    ( 8, 4, 4, 55.00, '2026-11-18', 'NORMAL', 2),
    ( 9, 5, 1, 88.00, '2026-11-10', 'NORMAL', 1),
    (10, 5, 2, 95.00, '2026-11-12', 'NORMAL', 1),
    (11, 5, 3, 91.00, '2026-11-15', 'NORMAL', 2),
    (12, 5, 4, 82.00, '2026-11-18', 'NORMAL', 2),
    (13, 6, 1, 76.00, '2026-11-10', 'NORMAL', 1),
    (14, 6, 2, 69.00, '2026-11-12', 'NORMAL', 1),
    (15, 6, 3, 73.00, '2026-11-15', 'NORMAL', 2),
    (16, 6, 4, 60.00, '2026-11-18', 'NORMAL', 2);
