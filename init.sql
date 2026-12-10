-- ============================================================
-- init.sql —— 重置数据库（只建库，不建表）
--
-- 表结构已经交给 Java 应用管理了：
--   src/main/resources/db/migration/V1__init_schema.sql
-- 应用启动时 Flyway 会自动执行它（MySQL 库不存在时，JDBC 驱动也会先建库），
-- 所以正常情况下这个文件根本不用跑 —— 它的作用只有一个：把库清空重来。
--
-- 用法（会删掉两个库里的全部数据，本地教学库才可执行）：
--   mysql -uroot -p < init.sql
--   然后启动应用，Flyway 会重新建表，并留下 flyway_schema_history 记账表
--
-- 想确认表建得对不对：
--   mysql -uroot -p -e "SHOW TABLES FROM task_api;"
--   或在 VS Code 的 Database Client 插件里展开 task_api -> Tables
-- ============================================================

DROP DATABASE IF EXISTS task_api;
DROP DATABASE IF EXISTS task_api_test;

CREATE DATABASE task_api
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

-- 测试库：结构由同一套迁移脚本创建，自动化测试跑在这里，不碰开发库的数据
CREATE DATABASE task_api_test
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;

SELECT '数据库已重置，表结构将在应用启动时由 Flyway 创建' AS result,
       'src/main/resources/db/migration/V1__init_schema.sql' AS 建表脚本;
