-- ============================================================
-- V1：项目表 + 任务表
--
-- 这个文件由 Flyway 在应用启动时自动执行，不需要手工跑。
-- 命名规则：V<版本号>__<描述>.sql（两个下划线），版本号只能往前加，
-- 已经执行过的文件不要再改内容 —— Flyway 会核对校验和，改了启动就报
-- "Validate failed: Migration checksum mismatch"。
--
-- 建库不在这里做：库由 JDBC URL 上的 createDatabaseIfNotExist=true 负责创建，
-- 因为连库之前 SQL 根本没法执行（鸡生蛋问题）。
-- ============================================================

-- ------------------------------------------------------------
-- 项目表
-- ------------------------------------------------------------
CREATE TABLE project (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(50)     NOT NULL                COMMENT '项目名称，唯一',
    description VARCHAR(500)             DEFAULT NULL    COMMENT '描述',
    created_at  DATETIME        NOT NULL                COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL                COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_name (name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '项目';

-- ------------------------------------------------------------
-- 任务表
--   project_id 建普通索引：按项目查任务是最高频的查询
--   status     建普通索引：状态筛选
--   description 不建索引：长文本，且只用 LIKE '%x%' 这种用不上索引的查询
--   不建外键：级联删除由 ProjectService.delete 的事务保证，见 docs/er.md 的说明
-- ------------------------------------------------------------
CREATE TABLE task (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    project_id  BIGINT UNSIGNED NOT NULL                COMMENT '所属项目 ID',
    title       VARCHAR(50)     NOT NULL                COMMENT '标题',
    description VARCHAR(500)             DEFAULT NULL    COMMENT '描述',
    status      VARCHAR(10)     NOT NULL DEFAULT 'TODO'  COMMENT 'TODO/DOING/DONE',
    created_at  DATETIME        NOT NULL                 COMMENT '创建时间',
    updated_at  DATETIME        NOT NULL                 COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_task_project (project_id),
    KEY idx_task_status (status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '任务';
