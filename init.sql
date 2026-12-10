-- ============================================================
-- 第 3 周建表脚本 init.sql
-- 用法：
--   mysql -uroot -p < init.sql
-- 验收：
--   先 mysql -uroot -p -e "DROP DATABASE task_api;" 再重跑一遍，能重建成功
--
-- 注意：脚本开头会 DROP 两个库，把已有数据全部清掉，别在真实环境执行。
-- ============================================================

DROP DATABASE IF EXISTS task_api;
DROP DATABASE IF EXISTS task_api_test;

CREATE DATABASE task_api
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

-- 测试库：结构完全一样，自动化测试跑在这里，避免把开发数据清掉
CREATE DATABASE task_api_test
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE task_api;

SET NAMES utf8mb4;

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
--   description 不建索引：它是长文本，且只用 LIKE '%x%' 这种用不上索引的查询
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

-- ------------------------------------------------------------
-- 测试库直接复制结构（CREATE TABLE ... LIKE 会把索引、默认值、注释一起带过来）
-- ------------------------------------------------------------
USE task_api_test;

CREATE TABLE project LIKE task_api.project;
CREATE TABLE task LIKE task_api.task;

SELECT '建库建表完成' AS result,
       (SELECT COUNT(*) FROM information_schema.tables
        WHERE table_schema IN ('task_api', 'task_api_test')) AS table_count;
