# Task API · 第 3 周（MySQL + MyBatis-Plus + 事务）

把第 2 周的内存版仓储换成 MySQL 的第 3 周交付物。项目结构、统一响应、全局异常、参数校验、OpenAPI 文档全部沿用第 2 周，只把「数据存哪」换了。

## 一句话说明改了什么

| | 第 2 周 | 第 3 周 |
|---|---|---|
| 数据存放 | JVM 里的 `ConcurrentHashMap` | MySQL 表 `project` / `task` |
| 重启后 | 全部清空 | 数据还在 |
| 主键 | `AtomicLong` 自增 | `AUTO_INCREMENT` 自增 |
| 数据访问层 | `TaskRepository`（手写 Map 操作） | `TaskMapper extends BaseMapper`（不写 SQL） |
| 业务对象 | `record Task` | `class Task`（实体）+ `record TaskResponse`（DTO） |
| 新增能力 | — | 分页、条件查询、事务 |

**Controller 的 5 个路由、DTO 字段、状态码、错误码全部保持不变**，前端不用改。

## 环境要求

- JDK 17+（实测 JDK 25 可编译运行，编译目标是 17）
- Maven 3.6+
- MySQL 8.0（实测 8.0.46）

## 快速开始

```bash
# 1. 构建（会自动跑 35 个测试，测试跑在 task_api_test 库）
mvn clean package

# 2. 启动 —— 建库建表都在这一步自动完成，不需要手工跑任何 SQL
java -jar target/task-api-0.3.0.jar
# 或者：mvn spring-boot:run
```

第一次启动时，控制台会出现这两行，说明表是应用自己建的：

```
Migrating schema `task_api` to version "1 - init schema"
Successfully applied 1 migration to schema `task_api`, now at version v1
```

第二次启动变成 `Schema 'task_api' is up to date. No migration necessary.`，不会再重建一遍。

> 建库靠 JDBC URL 上的 `createDatabaseIfNotExist=true`（库不存在时驱动自己建），
> 建表靠 `src/main/resources/db/migration/V1__init_schema.sql`（Flyway 启动时执行）。
> 想把库清空重来，再跑 `init.sql` 即可 —— 它现在只负责删库建库，表交给应用重建。

启动后：

- 首页接口 `http://localhost:8080/api/health`
- 接口文档 `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON `http://localhost:8080/v3/api-docs`

> **数据库密码**：`application.yml` 里用的是 `${DB_PASSWORD:123456}`，默认值只是本机教学库的口令。
> 换环境时用环境变量覆盖即可，不要把真实密码写进仓库：
> ```bash
> DB_PASSWORD=真实密码 java -jar target/task-api-0.3.0.jar
> ```

## 数据库设计

两张表，一个项目下多条任务（Project 1 —— N Task）。完整说明见 `docs/er.md`。

```mermaid
erDiagram
    PROJECT ||--o{ TASK : "包含"
    PROJECT {
        bigint id PK "自增主键"
        varchar name UK "项目名称，唯一"
        varchar description "描述"
        datetime created_at "创建时间"
        datetime updated_at "更新时间"
    }
    TASK {
        bigint id PK "自增主键"
        bigint project_id FK "所属项目"
        varchar title "标题"
        varchar description "描述"
        varchar status "TODO/DOING/DONE"
        datetime created_at "创建时间"
        datetime updated_at "更新时间"
    }
```

| 表 | 索引 | 为什么 |
|---|---|---|
| `project` | `uk_project_name(name)` 唯一 | 业务要求项目名不重复，顺便让 409 有依据 |
| `task` | `idx_task_project(project_id)` | 「查某个项目下的任务」是最热查询 |
| `task` | `idx_task_status(status)` | 状态筛选 |
| `task` | 不给 `description` 建 | 长文本，且 `LIKE '%x%'` 用不上索引 |

**没有加外键约束**：`project_id` 的有效性由 `TaskService.create()` 在应用层保证（项目不存在直接 404）。这样清库重建不用管删除顺序，以后拆表迁移也不被外键卡住。取舍见 `docs/er.md`。

## 接口清单

### 项目管理

| 方法 | 路径 | 说明 | 成功 |
|---|---|---|---|
| POST | `/api/projects` | 新增项目（名称唯一） | 201 / 409 |
| POST | `/api/projects/with-first-task` | **创建项目 + 首个任务（事务）** | 201 / 400 / 409 |
| GET | `/api/projects` | 分页查询，`page` `size` `keyword` | 200 |
| GET | `/api/projects/{id}` | 详情 | 200 / 404 |
| PUT | `/api/projects/{id}` | 部分更新 | 200 / 404 / 409 |
| DELETE | `/api/projects/{id}` | 删除项目并**级联删任务**（事务） | 204 / 404 |

### 任务管理

| 方法 | 路径 | 说明 | 成功 |
|---|---|---|---|
| POST | `/api/tasks` | 新增任务（`projectId` 必须存在） | 201 / 400 / 404 |
| GET | `/api/tasks` | 分页 + 条件查询：`page` `size` `status` `projectId` `keyword` | 200 |
| GET | `/api/tasks/{id}` | 详情 | 200 / 404 |
| PUT | `/api/tasks/{id}` | 部分更新（null 字段不改） | 200 / 404 |
| DELETE | `/api/tasks/{id}` | 删除 | 204 / 404 |

分页统一返回：

```json
{"code":0,"message":"ok","data":{"records":[...],"total":37,"current":1,"size":10},"timestamp":"..."}
```

### 错误码

| code | HTTP | 含义 |
|---|---|---|
| 0 | 200/201/204 | 成功 |
| 40001 | 400 | 参数校验失败 |
| 40002 | 400 | 请求体不是合法 JSON |
| 40003 | 400 | 路径/查询参数类型不对 |
| 40401 | 404 | 任务不存在 |
| 40402 | 404 | 接口不存在 |
| 40403 | 404 | 项目不存在 |
| 40501 | 405 | 方法不支持 |
| 40901 | 409 | 项目名称已存在 |
| 50000 | 500 | 服务器内部错误 |

## curl 示例

> 在 Git Bash 里执行。**带中文的查询参数要用 `-G --data-urlencode`**，
> 直接把中文写进 URL 会被 Tomcat 以 400 拒绝（它先于 Spring 拒绝非法 URI 字符），
> 返回的是 HTML 错误页而不是统一的 JSON 外壳。

```bash
B=http://localhost:8080/api

# 建项目
curl -i -X POST $B/projects -H "Content-Type: application/json" \
  -d '{"name":"Java 学习","description":"第3周"}'

# 建任务（projectId 用上一步返回的 id）
curl -i -X POST $B/tasks -H "Content-Type: application/json" \
  -d '{"projectId":1,"title":"写周报","description":"周五前"}'

# 分页
curl -s "$B/tasks?page=1&size=2"

# 按状态 / 项目 / 标题关键字筛选
curl -s "$B/tasks?status=DOING"
curl -s "$B/tasks?projectId=1"
curl -s -G --data-urlencode "keyword=周报" "$B/tasks"

# 部分更新：只改状态，标题不动
curl -i -X PUT $B/tasks/1 -H "Content-Type: application/json" -d '{"status":"DOING"}'

# 事务：首个任务标题为空 → 400，且项目不会留下
curl -i -X POST $B/projects/with-first-task -H "Content-Type: application/json" \
  -d '{"name":"半成品项目","firstTaskTitle":"   "}'
curl -s $B/projects   # 查一下：没有"半成品项目"

# 删除（204，无 body）
curl -i -X DELETE $B/tasks/1
```

## 事务（本周重点）

两个场景，都在 `ProjectService` 里，都是 `@Transactional(rollbackFor = Exception.class)`：

1. **创建项目并添加首个任务**：先 insert 项目，再校验/插入首个任务。第二步失败 → 项目一起撤销，不留空项目。
2. **删除项目**：先删该项目下所有任务，再删项目。

`@Transactional` 失效的 5 种情况（写代码时照着躲）：

| 写法 | 结果 |
|---|---|
| 同类内部 `this.方法()` 调用 | 不生效（不走 Spring 代理） |
| 方法不是 `public` | 不生效（CGLIB 拦不到） |
| 异常被自己 `catch` 住没抛 | **不回滚**（最常见） |
| 抛受检异常且没写 `rollbackFor` | 不回滚（默认只认 RuntimeException） |
| 异常发生在进方法之前（如 `@Valid` 失败） | 压根没进事务 |

### 怎么证明事务真的回滚了

```bash
# 1. 记下当前项目数
curl -s "$B/projects" | grep -o '"total":[0-9]*'

# 2. 制造中途失败
curl -i -X POST $B/projects/with-first-task -H "Content-Type: application/json" \
  -d '{"name":"半成品项目","firstTaskTitle":"  "}'
# → 400，{"code":40001,"message":"首个任务标题不能为空"}

# 3. 再查一次：total 没变，且搜不到"半成品项目"
curl -s -G --data-urlencode "keyword=半成品" "$B/projects"
```

真实的直接证据是那条自动化用例 `ProjectTxTest#createWithFirstTask_blankTitle_rollsBackProject`：
把 `ProjectService` 上的 `@Transactional` 注释掉再跑，它会红：

```
expected: 0L
 but was: 1L
```

—— `1` 就是那条被留在库里的脏项目。

## 测试

```
Tests run: 35, Failures: 0, Errors: 0, Skipped: 0
```

| 类 | 数量 | 覆盖 |
|---|---|---|
| `ProjectApiTest` | 11 | 创建 201 / 重名 409 / 分页 total 与 size / 详情 404 / 部分更新保留其它字段 / 删除级联 / 项目任务列表 / 事务接口层 2 个 |
| `ProjectTxTest` | 2 | **事务回滚**（清单要求的那一个）、事务两步都成功 |
| `TaskApiTest` | 6 | 创建默认 TODO / 空标题 400 / 父项目不存在 404 / 按状态筛选 / 部分更新 / 删除 404 |
| `PagingApiTest` | 6 | 默认 page/size / 返回结构恰好 4 字段 / 切片不重不漏 / total 恒定 / 参数越界 400 / 空表 |
| `TaskPageSearchTest` | 8 | 关键字收窄 total / 翻页不重不漏 / 状态+关键字 / 空串忽略 / 无结果 / 越界页 / 参数校验 / 项目隔离 |
| `ActuatorHealthTest` | 2 | `/actuator/health` 200 且 `status=UP` / 未暴露的 `/actuator/info` 404 |

测试跑在 `task_api_test` 库上，`@BeforeEach` 清表，不碰开发库。

> **注意**：`ProjectTxTest` 类上**不能**加 `@Transactional`。
> 加了之后 Spring 测试框架会用外层事务包住整个测试并统一回滚，
> 于是无论被测方法回滚没回滚，数据最后都"消失"，断言永远通过 —— 什么也没验证。

需要本地 MySQL 在跑，所以这套测试不适合直接丢给无数据库的 CI。要上 CI 就加 Testcontainers 起一个 MySQL 容器。

## 目录结构

```
week03/
├── init.sql                        重置数据库：只建库，表由应用启动时创建
├── pom.xml                         Boot 3.5.16 + MP 3.5.19 + MySQL 驱动 + Flyway
├── docs/
│   ├── er.md                       ER 图与索引/外键取舍
│   └── api-draft.md                接口契约（草稿，第 6 周会被 OpenAPI 取代）
├── scripts/
│   └── check-api.sh                一键冒烟：17 项断言全过才算通
└── src/
    ├── main/java/com/example/taskapi/
    │   ├── TaskApiApplication.java @MapperScan 在这里
    │   ├── common/                 ApiResponse / ErrorCode / 异常
    │   ├── config/                 分页插件、时间自动填充
    │   ├── controller/             Project / Task / Health
    │   ├── dto/                    请求响应 + PageResult
    │   ├── mapper/                 ProjectMapper / TaskMapper（空接口）
    │   ├── model/                  Project / Task（可变实体）
    │   ├── service/                业务 + 事务
    │   └── validation/             自定义状态校验
    ├── main/resources/
    │   ├── application.yml         数据源 + Flyway 配置
    │   └── db/migration/
    │       └── V1__init_schema.sql 建表脚本（启动时自动执行）
    └── test/
        ├── java/...                5 个测试类，31 个用例
        └── resources/application.yml  指向 task_api_test，同一套迁移脚本
```

## 常见问题

| 现象 | 原因 | 处理 |
|---|---|---|
| 启动报 `Failed to configure a DataSource` | MySQL 没起 / url 写错 | 确认 3306 在跑，`mysql -uroot -p -e "SELECT 1"` |
| `Access denied for user` | 密码不对 | 改 `DB_PASSWORD` 环境变量 |
| 分页返回全表、total 是全量 | 分页插件没注册，或缺 `mybatis-plus-jsqlparser` | 检查 `MybatisPlusConfig` 和 pom |
| 查出来字段全 null | 实体用了 record / 缺 setter | 用 `model` 包里的可变类 |
| `@Transactional` 加了不回滚 | 自调用 / 非 public / 异常被吞 | 见上表 |
| 事务测试怎么都通过 | 测试类上加了 `@Transactional` | 去掉，改用 `@BeforeEach` 清表 |
| 中文参数返回 HTML 400 | URL 里直接写了中文 | 用 `-G --data-urlencode` |
| 删除项目后任务还在 | 没加 `@Transactional`，第一次删成功第二次失败 | 检查注解是否生效 |
| id 跳号（回滚后 id 不连续） | `AUTO_INCREMENT` 不参与回滚 | 正常现象，不是 bug |

## 分支与 PR 审查

功能一律走「拉分支 → 提交 → push → 开 PR → 审查 → 合并」，主干上保留合并节点：

| PR | 分支 | 内容 | 合并提交 |
|---|---|---|---|
| #1 | `feature/actuator-health` | actuator 健康检查 + 2 个契约测试 | `a790104` |

审查规则（GitHub 的硬限制）：**不能 approve 自己开的 PR**，`Review changes → Approve` 必须由另一个账号（协作者/师兄）提交；自己只能留 `Comment` 级审查。没有第二人时，在 PR 描述里贴「自审清单」（改动范围 / 测试证据 / 影响面 / 回滚方式），并如实标注为自审，不能写成"已审查"。

本地如何验收 PR：

```bash
git log --first-parent --oneline      # 主干上每个 merge 提交 = 一次已合并的 PR
git show --stat <merge>               # 等价于 PR 页的 Files changed 概览
git diff <merge>^1 <merge>            # 等价于 Files changed 的逐行 diff
```

## 与清单的对照

| 清单要求 | 交付 |
|---|---|
| 个人功能分支 | `feature/project-tasks`、`feature/flyway-schema` 两条，均已 `--no-ff` 合并回 `main` |
| 建表 SQL、init.sql | `db/migration/V1__init_schema.sql`（应用启动自动执行），`init.sql` 负责重置库 |
| 简单 ER 图 | `docs/er.md`（Mermaid） |
| Project/Task CRUD | 12 个接口，见上表 |
| 分页接口 | `GET /api/projects`、`GET /api/tasks`、`GET /api/projects/{id}/tasks` |
| 事务场景 | 创建项目+首个任务、删除项目级联 |
| 至少 8 个测试，含事务回滚 | 35 个，含 `ProjectTxTest` 2 个 + `ProjectApiTest` 接口层事务 2 个 |
| 验收：清空库能重建表 | 删库后只启动应用即可重建，`flyway_schema_history` 留下 v1 记录 |
| 验收：CRUD 与分页正确 | 35 个测试（`PagingApiTest` 6 + `TaskPageSearchTest` 8）+ `scripts/check-api.sh` |
| 验收：事务异常完整回滚 | 去掉注解测试即红，加上即绿（已实测） |
