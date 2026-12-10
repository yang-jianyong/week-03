# ER 图与数据库设计（第 3 周）

## 1. ER 图

```mermaid
erDiagram
    PROJECT ||--o{ TASK : "包含"

    PROJECT {
        bigint id PK "自增主键"
        varchar name UK "项目名称，最多 50，唯一"
        varchar description "描述，最多 500"
        datetime created_at "创建时间"
        datetime updated_at "更新时间"
    }

    TASK {
        bigint id PK "自增主键"
        bigint project_id FK "所属项目 id"
        varchar title "标题，最多 50"
        varchar description "描述，最多 500"
        varchar status "TODO / DOING / DONE"
        datetime created_at "创建时间"
        datetime updated_at "更新时间"
    }
```

关系：**一个项目包含多条任务（1 : N）**，任务的 `project_id` 指向 `project.id`。
没有"任务属于多个项目"的需求，所以不需要中间表。

## 2. 建表语句

见根目录 `init.sql`。核心部分：

```sql
CREATE TABLE project (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50)     NOT NULL,
    description VARCHAR(500)             DEFAULT NULL,
    created_at  DATETIME        NOT NULL,
    updated_at  DATETIME        NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE task (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    project_id  BIGINT UNSIGNED NOT NULL,
    title       VARCHAR(50)     NOT NULL,
    description VARCHAR(500)             DEFAULT NULL,
    status      VARCHAR(10)     NOT NULL DEFAULT 'TODO',
    created_at  DATETIME        NOT NULL,
    updated_at  DATETIME        NOT NULL,
    PRIMARY KEY (id),
    KEY idx_task_project (project_id),
    KEY idx_task_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

## 3. 字段类型的选择理由

| 字段 | 类型 | 为什么不是别的 |
|---|---|---|
| `id` | `BIGINT UNSIGNED` | `INT` 到 21 亿就溢出；`UNSIGNED` 砍掉负数区间，容量翻倍 |
| `name` / `title` | `VARCHAR(50)` | 和 DTO 上的 `@Size(max = 50)` 对齐，校验与表结构一致才不会出现"校验通过但插入报错" |
| `description` | `VARCHAR(500)` | 500 以内能进索引、能整行存；真需要长文再换 `TEXT` |
| `status` | `VARCHAR(10)` | 可读性优先。用 `TINYINT` + 枚举更省空间，但要写转换器，本周不值得 |
| `created_at` / `updated_at` | `DATETIME` | **不用 `TIMESTAMP`**：TIMESTAMP 的值会随会话/服务器时区换算，换机器或改时区后数据会"漂"；DATETIME 存的是字面时间 |
| 字符集 | `utf8mb4` | MySQL 的 `utf8` 是最多 3 字节的阉割版，存不进 emoji 和部分生僻字 |

## 4. 索引设计

| 索引 | 服务哪个查询 |
|---|---|
| `PRIMARY KEY (id)` | 主键查询、`selectById`、`updateById`、`deleteById` |
| `uk_project_name (name)` | 业务唯一性：项目重名直接 409；顺带加速按名称精确查 |
| `idx_task_project (project_id)` | `WHERE project_id = ?`（某个项目下的任务，最高频） |
| `idx_task_status (status)` | `WHERE status = ?`（看板按状态分列） |

三条原则：

1. **给 WHERE / ORDER BY 用到的列建索引**，其他一律不建
2. **低区分度单列索引价值有限**：`status` 只有 3 个值，数据量大时 MySQL 可能直接全表扫；真到那一步应该建联合索引 `(project_id, status)`。本周数据量小，先不优化
3. **`LIKE '%关键字%'` 用不上索引**：前导 `%` 让 B+ 树无法定位起点，所以 `keyword` 查询在数据量大时会慢，这是设计取舍，不是 bug

## 5. 为什么没加外键约束

`task.project_id` 只建了普通索引，没有 `FOREIGN KEY ... REFERENCES project(id)`。

**加外键的好处**：数据库层面保证不会出现孤儿任务，删除父行时行为明确（`ON DELETE CASCADE` 或 `RESTRICT`）。

**不加的理由（本周的选择）**：

1. 清库重建简单：不用记 `DROP task` 必须早于 `DROP project`
2. 自动化测试清表简单：直接 `DELETE FROM task` 不会被约束挡住
3. 以后拆表 / 分库分表时，跨库外键根本不存在，早一点习惯"应用层保证一致性"更平滑

**代价**：一致性靠代码保证。所以 `TaskService.create()` 里有一句 `requireProject(projectId)` —— 项目不存在就抛 404，这条就是"应用层外键"。

**如果老师要求体现约束**，加上即可：

```sql
ALTER TABLE task
    ADD CONSTRAINT fk_task_project FOREIGN KEY (project_id)
    REFERENCES project (id) ON DELETE CASCADE;
```

加了之后必须记住两件事：`DROP TABLE` 顺序是 `task` → `project`；`init.sql` 里的 `DROP DATABASE` 不受影响，但单表操作要按顺序。

## 6. 时间字段怎么填

不靠 SQL 的 `DEFAULT CURRENT_TIMESTAMP`，而是靠应用层的 `MyMetaObjectHandler`：

- 实体上 `@TableField(fill = FieldFill.INSERT)` → insert 时填 `createdAt`
- 实体上 `@TableField(fill = FieldFill.INSERT_UPDATE)` → insert 和 update 都刷新 `updatedAt`

好处是时间来自应用服务器，时区统一由 JVM 决定；如果把 `DEFAULT CURRENT_TIMESTAMP` 交给 MySQL，应用和数据库时区不一致时会相差 8 小时。

代价是：绕过应用直接 `INSERT` 的 SQL（比如手工补数据）必须自己写时间，因为列是 `NOT NULL` 且没有默认值。
