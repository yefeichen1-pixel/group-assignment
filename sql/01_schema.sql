-- =====================================================================
--  基于Web的高中家校协同智慧互通平台
--  脚本（一）：表结构  schema.sql
--  适用版本：MySQL 8.0+   字符集：utf8mb4
--  说明：本脚本会重建项目数据库中的全部表（数据将被清空），
--        仅用于首次初始化或重置开发环境，切勿在生产库直接执行。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS home_school_platform
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE home_school_platform;

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 用户表：学校管理员 / 教师 / 学生 / 家长 四类角色共用一张表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username        VARCHAR(50)  NOT NULL                COMMENT '登录账号',
  password        VARCHAR(100) NOT NULL                COMMENT '登录密码（BCrypt 加密存储）',
  real_name       VARCHAR(50)  NOT NULL                COMMENT '真实姓名',
  role            VARCHAR(20)  NOT NULL                COMMENT '角色：ADMIN学校管理员/TEACHER教师/STUDENT学生/PARENT家长',
  gender          TINYINT      NOT NULL DEFAULT 0      COMMENT '性别：0未知 1男 2女',
  phone           VARCHAR(20)           DEFAULT NULL   COMMENT '手机号',
  email           VARCHAR(100)          DEFAULT NULL   COMMENT '邮箱',
  avatar          VARCHAR(255)          DEFAULT NULL   COMMENT '头像URL',
  student_no      VARCHAR(30)           DEFAULT NULL   COMMENT '学号（学生）',
  class_id        BIGINT                DEFAULT NULL   COMMENT '所属班级ID（学生）',
  student_id      BIGINT                DEFAULT NULL   COMMENT '关联的孩子ID（家长，一个家长账号绑定一名学生）',
  status          TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1正常 0停用',
  token_version   INT          NOT NULL DEFAULT 0      COMMENT '令牌版本：修改/重置密码时加 1，使此前签发的登录令牌立即失效',
  remark          VARCHAR(255)          DEFAULT NULL   COMMENT '备注',
  last_login_time DATETIME              DEFAULT NULL   COMMENT '最后登录时间',
  created_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_role (role),
  KEY idx_class_id (class_id),
  KEY idx_student_id (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ---------------------------------------------------------------------
-- 2. 班级表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS clazz;
CREATE TABLE clazz (
  id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '班级ID',
  class_name      VARCHAR(50) NOT NULL                COMMENT '班级名称，如：高一(1)班',
  grade_name      VARCHAR(20) NOT NULL                COMMENT '年级名称，如：高一',
  class_no        INT         NOT NULL                COMMENT '班号',
  enrollment_year INT         NOT NULL                COMMENT '入学年份',
  head_teacher_id BIGINT               DEFAULT NULL   COMMENT '班主任用户ID',
  classroom       VARCHAR(50)          DEFAULT NULL   COMMENT '教室',
  status          TINYINT     NOT NULL DEFAULT 1      COMMENT '状态：1在读 0已毕业归档',
  remark          VARCHAR(255)         DEFAULT NULL   COMMENT '备注',
  created_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_class_name (class_name),
  KEY idx_grade_name (grade_name),
  KEY idx_head_teacher (head_teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

-- ---------------------------------------------------------------------
-- 3. 课程科目表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS subject;
CREATE TABLE subject (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '科目ID',
  subject_name VARCHAR(50)  NOT NULL                COMMENT '科目名称',
  full_score   DECIMAL(5,1) NOT NULL DEFAULT 100    COMMENT '满分',
  sort_order   INT          NOT NULL DEFAULT 0      COMMENT '显示顺序',
  status       TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1启用 0停用',
  created_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_subject_name (subject_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程科目表';

-- ---------------------------------------------------------------------
-- 4. 学年学期表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS term;
CREATE TABLE term (
  id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '学期ID',
  term_name    VARCHAR(50) NOT NULL                COMMENT '学期名称，如：2026-2027学年第一学期',
  school_year  VARCHAR(20) NOT NULL                COMMENT '学年，如：2026-2027',
  term_type    TINYINT     NOT NULL                COMMENT '学期：1第一学期 2第二学期',
  start_date   DATE        NOT NULL                COMMENT '开学日期',
  end_date     DATE        NOT NULL                COMMENT '结束日期',
  is_current   TINYINT     NOT NULL DEFAULT 0      COMMENT '是否当前学期：1是 0否',
  created_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_term_name (term_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学年学期表';

-- ---------------------------------------------------------------------
-- 5. 教师任课关系表（哪位教师教哪个班的哪门课）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS teacher_subject_class;
CREATE TABLE teacher_subject_class (
  id           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  teacher_id   BIGINT   NOT NULL                COMMENT '教师用户ID',
  subject_id   BIGINT   NOT NULL                COMMENT '科目ID',
  class_id     BIGINT   NOT NULL                COMMENT '班级ID',
  created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_teacher_subject_class (teacher_id, subject_id, class_id),
  KEY idx_class_id (class_id),
  KEY idx_subject_id (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师任课关系表';

-- ---------------------------------------------------------------------
-- 6. 通知公告表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS notice;
CREATE TABLE notice (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  title           VARCHAR(200) NOT NULL                COMMENT '通知标题',
  content         TEXT         NOT NULL                COMMENT '通知正文',
  notice_type     VARCHAR(20)  NOT NULL                COMMENT '类型：SCHOOL学校公告/GRADE年级通知/CLASS班级通知/ACTIVITY活动通知/URGENT紧急通知',
  scope_type      VARCHAR(10)  NOT NULL                COMMENT '发布范围：ALL全校/GRADE年级/CLASS班级',
  target_grade    VARCHAR(20)           DEFAULT NULL   COMMENT '目标年级（scope=GRADE 时有效）',
  target_class_id BIGINT                DEFAULT NULL   COMMENT '目标班级（scope=CLASS 时有效）',
  publisher_id    BIGINT       NOT NULL                COMMENT '发布人用户ID',
  publish_time    DATETIME              DEFAULT NULL   COMMENT '发布时间',
  is_top          TINYINT      NOT NULL DEFAULT 0      COMMENT '是否置顶：1是 0否',
  status          VARCHAR(10)  NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT草稿/PUBLISHED已发布/WITHDRAWN已撤回',
  attachments     TEXT                  DEFAULT NULL   COMMENT '附件列表，JSON 数组：[{"name":"","url":"","size":0}]',
  created_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_publisher_id (publisher_id),
  KEY idx_scope (scope_type, target_class_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知公告表';

-- ---------------------------------------------------------------------
-- 7. 通知阅读记录表（解决“信息不对称”：谁读了、谁没读可追踪）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS notice_read;
CREATE TABLE notice_read (
  id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  notice_id  BIGINT   NOT NULL                COMMENT '通知ID',
  user_id    BIGINT   NOT NULL                COMMENT '阅读用户ID',
  read_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_notice_user (notice_id, user_id),
  KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知阅读记录表';

-- ---------------------------------------------------------------------
-- 8. 考试表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS exam;
CREATE TABLE exam (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '考试ID',
  exam_name   VARCHAR(100) NOT NULL                COMMENT '考试名称',
  term_id     BIGINT       NOT NULL                COMMENT '所属学期ID',
  grade_name  VARCHAR(20)  NOT NULL                COMMENT '参考年级',
  exam_type   VARCHAR(20)  NOT NULL                COMMENT '类型：MONTHLY月考/MIDTERM期中/FINAL期末/MOCK模拟/OTHER其他',
  exam_date   DATE         NOT NULL                COMMENT '考试日期',
  status      VARCHAR(10)  NOT NULL DEFAULT 'ENTRY' COMMENT '状态：ENTRY录入中/PUBLISHED已发布（家长学生可见）/ARCHIVED已归档',
  description VARCHAR(500)          DEFAULT NULL   COMMENT '考试说明',
  created_by  BIGINT                DEFAULT NULL   COMMENT '创建人用户ID',
  created_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_term_id (term_id),
  KEY idx_grade_name (grade_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试表';

-- ---------------------------------------------------------------------
-- 9. 成绩表（单科成绩 + 班级/年级排名）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS score;
CREATE TABLE score (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  exam_id     BIGINT        NOT NULL                COMMENT '考试ID',
  student_id  BIGINT        NOT NULL                COMMENT '学生用户ID',
  class_id    BIGINT        NOT NULL                COMMENT '班级ID（冗余，便于按班统计）',
  subject_id  BIGINT        NOT NULL                COMMENT '科目ID',
  score       DECIMAL(5,1)           DEFAULT NULL   COMMENT '得分（NULL 表示尚未录入）',
  class_rank  INT                    DEFAULT NULL   COMMENT '班级排名',
  grade_rank  INT                    DEFAULT NULL   COMMENT '年级排名',
  remark      VARCHAR(100)          DEFAULT NULL   COMMENT '备注：缺考/免考等',
  created_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_exam_student_subject (exam_id, student_id, subject_id),
  KEY idx_exam_class_subject (exam_id, class_id, subject_id),
  KEY idx_student_id (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成绩表';

-- ---------------------------------------------------------------------
-- 10. 成绩总分统计表（发布考试时统一计算）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS score_total;
CREATE TABLE score_total (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  exam_id       BIGINT       NOT NULL                COMMENT '考试ID',
  student_id    BIGINT       NOT NULL                COMMENT '学生用户ID',
  class_id      BIGINT       NOT NULL                COMMENT '班级ID',
  subject_count INT          NOT NULL DEFAULT 0      COMMENT '已录入成绩的科目数',
  total_score   DECIMAL(6,1) NOT NULL DEFAULT 0      COMMENT '总分',
  class_rank    INT                   DEFAULT NULL   COMMENT '总分班级排名',
  grade_rank    INT                   DEFAULT NULL   COMMENT '总分年级排名',
  created_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_exam_student (exam_id, student_id),
  KEY idx_exam_class (exam_id, class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成绩总分统计表';

-- ---------------------------------------------------------------------
-- 11. 作业表（教师推送）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS homework;
CREATE TABLE homework (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '作业ID',
  title          VARCHAR(200) NOT NULL                COMMENT '作业标题',
  content        TEXT         NOT NULL                COMMENT '作业内容与要求',
  homework_type  VARCHAR(20)  NOT NULL DEFAULT 'DAILY' COMMENT '类型：DAILY日常/WEEKEND周末/HOLIDAY假期/PRACTICE实践',
  class_id       BIGINT       NOT NULL                COMMENT '班级ID',
  subject_id     BIGINT       NOT NULL                COMMENT '科目ID',
  teacher_id     BIGINT       NOT NULL                COMMENT '发布教师ID',
  term_id        BIGINT       NOT NULL                COMMENT '学期ID',
  publish_time   DATETIME     NOT NULL                COMMENT '发布时间',
  due_time       DATETIME     NOT NULL                COMMENT '截止时间',
  require_upload TINYINT      NOT NULL DEFAULT 0      COMMENT '是否要求上传附件：1是 0否',
  status         VARCHAR(10)  NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态：PUBLISHED进行中/CLOSED已截止',
  attachments    TEXT                  DEFAULT NULL   COMMENT '附件列表（JSON 数组）',
  created_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_class_status (class_id, status),
  KEY idx_teacher_id (teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='作业表';

-- ---------------------------------------------------------------------
-- 12. 作业提交表（学生提交 + 教师批改）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS homework_submission;
CREATE TABLE homework_submission (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '提交ID',
  homework_id     BIGINT       NOT NULL                COMMENT '作业ID',
  student_id      BIGINT       NOT NULL                COMMENT '学生用户ID',
  content         TEXT                  DEFAULT NULL   COMMENT '文字作答内容',
  attachments     TEXT                  DEFAULT NULL   COMMENT '附件列表（JSON 数组）',
  submit_time     DATETIME     NOT NULL                COMMENT '提交时间',
  is_late         TINYINT      NOT NULL DEFAULT 0      COMMENT '是否迟交：1是 0否',
  review_status   VARCHAR(10)  NOT NULL DEFAULT 'SUBMITTED' COMMENT '批改状态：SUBMITTED待批改/REVIEWED已批改',
  grade_level     VARCHAR(5)            DEFAULT NULL   COMMENT '评定等级：A优/B良/C中/D待改进',
  teacher_comment VARCHAR(500)          DEFAULT NULL   COMMENT '教师评语',
  review_time     DATETIME              DEFAULT NULL   COMMENT '批改时间',
  reviewer_id     BIGINT                DEFAULT NULL   COMMENT '批改教师ID',
  created_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_homework_student (homework_id, student_id),
  KEY idx_student_id (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='作业提交表';

-- ---------------------------------------------------------------------
-- 13. 请假申请表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS leave_request;
CREATE TABLE leave_request (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '请假ID',
  leave_no        VARCHAR(30)   NOT NULL                COMMENT '请假单号，如：QJ202611280001',
  student_id      BIGINT        NOT NULL                COMMENT '请假学生用户ID',
  applicant_id    BIGINT        NOT NULL                COMMENT '申请人用户ID（学生本人或家长）',
  applicant_role  VARCHAR(10)   NOT NULL                COMMENT '申请人角色：STUDENT/PARENT',
  leave_type      VARCHAR(10)   NOT NULL                COMMENT '类型：SICK病假/PERSONAL事假/OTHER其他',
  start_time      DATETIME      NOT NULL                COMMENT '请假开始时间',
  end_time        DATETIME      NOT NULL                COMMENT '请假结束时间',
  duration_hours  DECIMAL(6,1)  NOT NULL                COMMENT '请假时长（小时）',
  reason          VARCHAR(500)  NOT NULL                COMMENT '请假事由',
  attachments     TEXT                   DEFAULT NULL   COMMENT '证明材料（JSON 数组）',
  status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING_TEACHER' COMMENT '状态：PENDING_TEACHER待班主任审批/PENDING_SCHOOL待学校审批/APPROVED已通过/REJECTED已驳回/WITHDRAWN已撤回',
  parent_ack_time DATETIME               DEFAULT NULL   COMMENT '家长知晓确认时间（学生本人发起时需家长确认）',
  finished_time   DATETIME               DEFAULT NULL   COMMENT '审批完成时间',
  created_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_leave_no (leave_no),
  KEY idx_student_status (student_id, status),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假申请表';

-- ---------------------------------------------------------------------
-- 14. 请假审批记录表（流程留痕）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS leave_approval;
CREATE TABLE leave_approval (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  leave_id      BIGINT       NOT NULL                COMMENT '请假ID',
  step          TINYINT      NOT NULL                COMMENT '环节：0提交 1班主任审批 2学校审批',
  approver_id   BIGINT       NOT NULL                COMMENT '操作人用户ID',
  approver_role VARCHAR(10)  NOT NULL                COMMENT '操作人角色',
  action        VARCHAR(10)  NOT NULL                COMMENT '操作：SUBMIT提交/APPROVE同意/REJECT驳回/WITHDRAW撤回',
  comment       VARCHAR(500)          DEFAULT NULL   COMMENT '审批意见',
  approve_time  DATETIME     NOT NULL                COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_leave_id (leave_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假审批记录表';

-- ---------------------------------------------------------------------
-- 15. 成长档案记录表（参考综合素质评价五个维度 + 获奖荣誉）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS growth_record;
CREATE TABLE growth_record (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  student_id  BIGINT       NOT NULL                COMMENT '学生用户ID',
  class_id    BIGINT       NOT NULL                COMMENT '班级ID（冗余）',
  category    VARCHAR(20)  NOT NULL                COMMENT '维度：MORAL思想品德/ACADEMIC学业水平/HEALTH身心健康/ART艺术素养/PRACTICE社会实践/HONOR获奖荣誉',
  title       VARCHAR(200) NOT NULL                COMMENT '记录标题',
  content     TEXT         NOT NULL                COMMENT '记录内容',
  record_date DATE         NOT NULL                COMMENT '记录日期',
  term_id     BIGINT       NOT NULL                COMMENT '所属学期ID',
  recorder_id BIGINT       NOT NULL                COMMENT '记录教师用户ID',
  attachments TEXT                  DEFAULT NULL   COMMENT '附件列表（JSON 数组），如证书照片',
  created_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_student_category (student_id, category),
  KEY idx_class_id (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长档案记录表';

-- ---------------------------------------------------------------------
-- 16. 学期评语表（班主任撰写，发布后家长学生可见）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS term_comment;
CREATE TABLE term_comment (
  id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '评语ID',
  student_id   BIGINT      NOT NULL                COMMENT '学生用户ID',
  term_id      BIGINT      NOT NULL                COMMENT '学期ID',
  teacher_id   BIGINT      NOT NULL                COMMENT '撰写教师用户ID（班主任）',
  content      TEXT        NOT NULL                COMMENT '评语内容',
  status       VARCHAR(10) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT草稿/PUBLISHED已发布',
  publish_time DATETIME             DEFAULT NULL   COMMENT '发布时间',
  created_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_student_term (student_id, term_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学期评语表';

-- ---------------------------------------------------------------------
-- 17. 互动留言主题表（家长 ↔ 教师，按主题留存沟通记录）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS message_thread;
CREATE TABLE message_thread (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '留言主题ID',
  title           VARCHAR(200) NOT NULL                COMMENT '留言主题',
  category        VARCHAR(10)  NOT NULL                COMMENT '分类：CONSULT学业咨询/SUGGEST建议意见/HELP求助/THANKS感谢/OTHER其他',
  class_id        BIGINT       NOT NULL                COMMENT '所属班级ID',
  student_id      BIGINT                DEFAULT NULL   COMMENT '关联学生ID',
  parent_id       BIGINT       NOT NULL                COMMENT '参与家长用户ID',
  teacher_id      BIGINT       NOT NULL                COMMENT '参与教师用户ID',
  creator_role    VARCHAR(10)  NOT NULL                COMMENT '发起人角色：PARENT/TEACHER',
  status          VARCHAR(10)  NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN待回复/REPLIED已回复/CLOSED已关闭',
  parent_unread   INT          NOT NULL DEFAULT 0      COMMENT '家长未读条数',
  teacher_unread  INT          NOT NULL DEFAULT 0      COMMENT '教师未读条数',
  last_reply_time DATETIME              DEFAULT NULL   COMMENT '最后回复时间',
  last_sender_id  BIGINT                DEFAULT NULL   COMMENT '最后回复人用户ID',
  created_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_parent_id (parent_id),
  KEY idx_teacher_id (teacher_id),
  KEY idx_student_id (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='互动留言主题表';

-- ---------------------------------------------------------------------
-- 18. 互动留言回复表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS message_reply;
CREATE TABLE message_reply (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '回复ID',
  thread_id   BIGINT      NOT NULL                COMMENT '留言主题ID',
  sender_id   BIGINT      NOT NULL                COMMENT '发送人用户ID',
  sender_role VARCHAR(10) NOT NULL                COMMENT '发送人角色：PARENT/TEACHER',
  content     TEXT        NOT NULL                COMMENT '留言内容',
  attachments TEXT                 DEFAULT NULL   COMMENT '附件列表（JSON 数组）',
  created_time DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '留言时间',
  PRIMARY KEY (id),
  KEY idx_thread_id (thread_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='互动留言回复表';

-- ---------------------------------------------------------------------
-- 19. 站内消息表（通知中心：新通知/新作业/审批结果/留言回复等实时提醒）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS notification;
CREATE TABLE notification (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  user_id      BIGINT       NOT NULL                COMMENT '接收人用户ID',
  title        VARCHAR(100) NOT NULL                COMMENT '消息标题',
  content      VARCHAR(500) NOT NULL                COMMENT '消息内容',
  notif_type   VARCHAR(20)  NOT NULL                COMMENT '类型：NOTICE通知/HOMEWORK作业/LEAVE请假/MESSAGE留言/SCORE成绩/SYSTEM系统',
  biz_id       BIGINT                DEFAULT NULL   COMMENT '关联业务数据ID',
  link         VARCHAR(100)          DEFAULT NULL   COMMENT '前端跳转路由',
  is_read      TINYINT      NOT NULL DEFAULT 0      COMMENT '是否已读：1是 0否',
  read_time    DATETIME              DEFAULT NULL   COMMENT '阅读时间',
  created_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息表';

-- ---------------------------------------------------------------------
-- 20. 操作日志表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS sys_log;
CREATE TABLE sys_log (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  user_id      BIGINT                DEFAULT NULL   COMMENT '操作用户ID',
  username     VARCHAR(50)           DEFAULT NULL   COMMENT '操作账号',
  real_name    VARCHAR(50)           DEFAULT NULL   COMMENT '操作人姓名',
  module       VARCHAR(50)           DEFAULT NULL   COMMENT '功能模块',
  operation    VARCHAR(100)          DEFAULT NULL   COMMENT '操作描述',
  method       VARCHAR(200)          DEFAULT NULL   COMMENT '请求方式与URL',
  params       TEXT                  DEFAULT NULL   COMMENT '请求参数（超长截断）',
  result       VARCHAR(10)           DEFAULT NULL   COMMENT '结果：SUCCESS/FAIL',
  error_msg    VARCHAR(500)          DEFAULT NULL   COMMENT '失败原因',
  ip           VARCHAR(50)           DEFAULT NULL   COMMENT '操作IP',
  cost_ms      INT                   DEFAULT NULL   COMMENT '耗时（毫秒）',
  created_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  KEY idx_created_time (created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- 初始化：当前学期
-- （基础字典数据见 02_demo_data.sql，可按需替换为学校真实数据）
