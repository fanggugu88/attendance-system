-- ============================================================
-- 考勤签到系统 数据库脚本（MySQL 5.7+/8.0）
-- 表结构与《需求规格说明书》6.2 保持一致，另增课程-班级关联表与日志表
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_user (
    user_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户唯一ID',
    user_name   VARCHAR(50)  NOT NULL COMMENT '用户姓名',
    user_account VARCHAR(30) NOT NULL COMMENT '学号/工号',
    user_type   TINYINT      NOT NULL COMMENT '1-学生 2-教师 3-管理员',
    password    VARCHAR(100) NOT NULL COMMENT '加密存储密码',
    phone       VARCHAR(128) DEFAULT NULL COMMENT '加密存储联系电话',
    class_id    BIGINT       DEFAULT NULL COMMENT '学生所属班级（教师/管理员为空）',
    open_id     VARCHAR(64)  DEFAULT NULL COMMENT '微信绑定标识',
    bound_device VARCHAR(100) DEFAULT NULL COMMENT '绑定设备指纹（防代签）',
    bind_time   DATETIME     DEFAULT NULL COMMENT '绑定时间',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_account (user_account)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS sys_class (
    class_id    BIGINT      NOT NULL AUTO_INCREMENT COMMENT '班级唯一ID',
    class_name  VARCHAR(50) NOT NULL COMMENT '班级名称',
    grade       VARCHAR(20) NOT NULL COMMENT '年级',
    major       VARCHAR(50) DEFAULT NULL COMMENT '专业',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

CREATE TABLE IF NOT EXISTS sys_course (
    course_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '课程唯一ID',
    course_name VARCHAR(100) NOT NULL COMMENT '课程名称',
    teacher_id  BIGINT       NOT NULL COMMENT '授课教师ID',
    course_desc VARCHAR(200) DEFAULT NULL COMMENT '课程描述',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (course_id),
    KEY idx_course_teacher (teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程表';

CREATE TABLE IF NOT EXISTS course_class (
    id        BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL COMMENT '课程ID',
    class_id  BIGINT NOT NULL COMMENT '班级ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_class (course_id, class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程-班级关联表';

CREATE TABLE IF NOT EXISTS attendance_task (
    task_id     BIGINT   NOT NULL AUTO_INCREMENT COMMENT '任务唯一ID',
    course_id   BIGINT   NOT NULL COMMENT '关联课程ID',
    class_id    BIGINT   NOT NULL COMMENT '关联班级ID',
    task_type   TINYINT  NOT NULL COMMENT '1-即时 2-定时',
    start_time  DATETIME NOT NULL COMMENT '签到开始时间',
    duration    INT      NOT NULL COMMENT '签到有效时长（分钟）',
    task_status TINYINT  NOT NULL COMMENT '1-待开始 2-进行中 3-已结束',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (task_id),
    KEY idx_task_course (course_id),
    KEY idx_task_class (class_id),
    KEY idx_task_status (task_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='签到任务表';

CREATE TABLE IF NOT EXISTS attendance_record (
    record_id   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '记录唯一ID',
    task_id     BIGINT      NOT NULL COMMENT '关联任务ID',
    student_id  BIGINT      NOT NULL COMMENT '学生ID',
    sign_time   DATETIME    DEFAULT NULL COMMENT '签到时间',
    sign_status TINYINT     NOT NULL COMMENT '1-已签到 2-未签到',
    device_info VARCHAR(100) DEFAULT NULL COMMENT '签到设备信息',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (record_id),
    UNIQUE KEY uk_task_student (task_id, student_id),
    KEY idx_record_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='签到记录表';

CREATE TABLE IF NOT EXISTS sys_log (
    log_id      BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       DEFAULT NULL,
    user_name   VARCHAR(50)  DEFAULT NULL,
    operation   VARCHAR(50)  NOT NULL COMMENT '操作类型',
    content     VARCHAR(500) DEFAULT NULL COMMENT '操作内容',
    ip          VARCHAR(64)  DEFAULT NULL COMMENT '操作IP',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    KEY idx_log_type (operation),
    KEY idx_log_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统日志表';
