# Task API 接口草稿 v0.3

第 0 周写下第一版，第 1 周照着写成 Controller，第 2 周补了错误码与统一响应，
第 3 周数据落库后补上分页、条件查询和两个事务接口。第 5～6 周会被 OpenAPI 文档和 README 取代，
在那之前它仍是前后端对齐的依据。

## 统一约定

- 所有响应最外层：`{"code":0,"message":"ok","data":...,"timestamp":"..."}`
- 成功 `code=0`；失败 `code` 非 0，`data` 为 `null`，`code` 前三位与 HTTP 状态码一致
- 时间格式：ISO-8601（`2026-12-10T21:40:00`）
- 分页结果：`{"records":[...],"total":37,"current":1,"size":10}`

## 资源

**Project（项目）**：`id`、`name`（唯一，≤50）、`description`（≤500）、`createdAt`、`updatedAt`

**Task（任务）**：`id`、`projectId`（必填，须存在）、`title`（≤50）、`description`（≤500）、
`status`（TODO/DOING/DONE，新增时服务端置 TODO）、`createdAt`、`updatedAt`

## 1. 项目管理

### 1.1 新增项目

- `POST /api/projects`
- 请求：`{"name":"Java 学习","description":"可选"}`
- 成功：`201`，返回项目
- 失败：`400` 名称空/超长；`409` `40901` 名称已存在

### 1.2 创建项目并添加首个任务（事务）

- `POST /api/projects/with-first-task`
- 请求：`{"name":"...","description":"可选","firstTaskTitle":"..."}`
- 成功：`201`，返回项目（首个任务可再用 `GET /api/tasks?projectId=` 查）
- 失败：`400` `40001` 首个任务标题为空 → **项目同时回滚，不留半成品**；`409` 项目重名
- 语义：两次写库在同一事务内，第二步失败则第一步撤销

### 1.3 分页查询项目

- `GET /api/projects?page=1&size=10&keyword=关键字`
- `page` 从 1 开始，`size` 1–100，`keyword` 对 `name` 模糊匹配
- 成功：`200`，返回分页结构
- 失败：`400` 分页参数越界

### 1.4 项目详情 / 修改 / 删除

- `GET /api/projects/{id}` → `200` / `404` `40403`
- `PUT /api/projects/{id}`：只传要改的字段 → `200` / `400` / `404` / `409`（改名撞别人）
- `DELETE /api/projects/{id}` → `204` 无 body；**级联删除该项目下所有任务**（同一事务）；`404` 不存在

## 2. 任务管理

### 2.1 新增任务

- `POST /api/tasks`
- 请求：`{"projectId":1,"title":"写周报","description":"可选"}`
- 成功：`201`，`status` 为 `TODO`
- 失败：`400` `40001` 标题空/超长、`projectId` 缺失；`404` `40403` 项目不存在

### 2.2 分页 + 条件查询

- `GET /api/tasks?page=1&size=10&status=DOING&projectId=1&keyword=周报`
- 条件之间是 **AND**；不传则不过滤；结果按 `id` 倒序
- 成功：`200`
- 失败：`400` `40001` status 非枚举值、分页参数越界

### 2.3 详情 / 修改 / 删除

- `GET /api/tasks/{id}` → `200` / `404` `40401`
- `PUT /api/tasks/{id}`：`{"title"?,"description"?,"status"?}`，**null 字段不更新**
  - 成功 `200` / `400` / `404`
  - 注意：`projectId` 不可改（任务不换项目），传了也不生效
- `DELETE /api/tasks/{id}` → `204` / `404`

## 3. 错误码表

| code | HTTP | 含义 |
|---|---|---|
| 0 | 200 / 201 / 204 | 成功 |
| 40001 | 400 | 参数校验失败 |
| 40002 | 400 | 请求体不是合法 JSON |
| 40003 | 400 | 参数类型不对 |
| 40401 | 404 | 任务不存在 |
| 40402 | 404 | 接口不存在 |
| 40403 | 404 | 项目不存在 |
| 40501 | 405 | 方法不支持 |
| 40901 | 409 | 项目名称已存在 |
| 50000 | 500 | 服务器内部错误 |

## 4. 变更记录

| 版本 | 周次 | 变更 |
|---|---|---|
| v0.1 | 第 0 周 | 5 个任务接口的初步设计 |
| v0.2 | 第 2 周 | 补统一响应、错误码、校验规则 |
| v0.3 | 第 3 周 | 新增 Project 资源、分页与条件查询、两个事务接口；任务列表从"全量"改为"分页" |
