#!/usr/bin/env bash
# ============================================================
# 第 3 周接口冒烟脚本
#   用法：bash scripts/check-api.sh
#   前提：服务已启动（java -jar target/task-api-0.3.0.jar），MySQL 已按 init.sql 建好
#   可选：BASE_URL=http://127.0.0.1:8081/api bash scripts/check-api.sh
# ============================================================
set -u
B=${BASE_URL:-http://127.0.0.1:8080/api}
PASS=0
FAIL=0
NAME="验收项目$(date +%H%M%S)"

pass() { printf "  \033[32mPASS\033[0m %s\n" "$1"; PASS=$((PASS + 1)); }
fail() { printf "  \033[31mFAIL\033[0m %s  期望=%s 实际=%s\n" "$1" "$2" "$3"; FAIL=$((FAIL + 1)); }
check() { if [ "$2" = "$3" ]; then pass "$1"; else fail "$1" "$2" "$3"; fi; }

# 从 stdin 的 JSON 里取字段：jget "d['data']['id']"
jget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)" 2>/dev/null; }

echo "== 0. 服务是否在线 =="
CODE=$(curl -s -o /dev/null -w "%{http_code}" --max-time 3 "$B/health")
if [ "$CODE" != "200" ]; then
  echo "  服务没起来（$B/health 返回 $CODE）。先启动：java -jar target/task-api-0.3.0.jar"
  exit 1
fi
pass "健康检查 200"

echo "== 1. 项目管理 =="
R=$(curl -s -w '\n%{http_code}' -X POST "$B/projects" -H "Content-Type: application/json" \
  -d "{\"name\":\"$NAME\",\"description\":\"冒烟脚本创建\"}")
CODE=$(echo "$R" | tail -1)
PID=$(echo "$R" | head -n -1 | jget "d['data']['id']")
check "新增项目 → 201" "201" "$CODE"
[ -n "$PID" ] && pass "返回自增 id=$PID" || fail "返回自增 id" "非空" "空"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/projects" \
  -H "Content-Type: application/json" -d "{\"name\":\"$NAME\"}")
check "重名项目 → 409" "409" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/projects" \
  -H "Content-Type: application/json" -d '{"name":"  "}')
check "空名称 → 400" "400" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" "$B/projects/999999")
check "项目详情不存在 → 404" "404" "$CODE"

echo "== 2. 任务与分页 =="
for t in 任务甲 任务乙 任务丙; do
  curl -s -o /dev/null -X POST "$B/tasks" -H "Content-Type: application/json" \
    -d "{\"projectId\":$PID,\"title\":\"$t\"}"
done
TOTAL=$(curl -s "$B/tasks?projectId=$PID&size=100" | jget "d['data']['total']")
check "该项目下 3 条任务" "3" "$TOTAL"

SIZE1=$(curl -s "$B/tasks?projectId=$PID&page=1&size=2" | jget "len(d['data']['records'])")
TOTAL1=$(curl -s "$B/tasks?projectId=$PID&page=1&size=2" | jget "d['data']['total']")
check "size=2 只返回 2 条（分页真的生效）" "2" "$SIZE1"
check "total 是总数不是本页条数" "3" "$TOTAL1"

TID=$(curl -s "$B/tasks?projectId=$PID&size=1" | jget "d['data']['records'][0]['id']")
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X PUT "$B/tasks/$TID" \
  -H "Content-Type: application/json" -d '{"status":"DOING"}')
check "部分更新 status → 200" "200" "$CODE"

KEEP=$(curl -s "$B/tasks/$TID" | jget "d['data']['title']")
[ -n "$KEEP" ] && pass "只改 status，title 保留（$KEEP）" || fail "title 保留" "非空" "空"

DOING=$(curl -s "$B/tasks?projectId=$PID&status=DOING&size=100" | jget "d['data']['total']")
check "按状态筛选 DOING → 1 条" "1" "$DOING"

KW=$(curl -s -G --data-urlencode "keyword=任务乙" --data-urlencode "projectId=$PID" "$B/tasks" \
  | jget "d['data']['total']")
check "按标题关键字筛选 → 1 条" "1" "$KW"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/tasks" \
  -H "Content-Type: application/json" -d '{"projectId":999999,"title":"孤儿任务"}')
check "任务挂到不存在的项目 → 404" "404" "$CODE"

echo "== 3. 事务 =="
BAD="回滚项目$(date +%H%M%S)"
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/projects/with-first-task" \
  -H "Content-Type: application/json" -d "{\"name\":\"$BAD\",\"firstTaskTitle\":\"   \"}")
check "首个任务标题为空 → 400" "400" "$CODE"
LEFT=$(curl -s -G --data-urlencode "keyword=$BAD" "$B/projects" | jget "d['data']['total']")
check "中途失败后项目未残留（事务回滚）" "0" "$LEFT"

GOOD="事务项目$(date +%H%M%S)"
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/projects/with-first-task" \
  -H "Content-Type: application/json" -d "{\"name\":\"$GOOD\",\"firstTaskTitle\":\"需求梳理\"}")
check "正常路径 项目+首个任务 → 201" "201" "$CODE"
GTOTAL=$(curl -s -G --data-urlencode "keyword=$GOOD" "$B/projects" | jget "d['data']['total']")
check "项目已落库" "1" "$GTOTAL"

echo "== 4. 级联删除 =="
GID=$(curl -s -G --data-urlencode "keyword=$GOOD" "$B/projects" | jget "d['data']['records'][0]['id']")
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X DELETE "$B/projects/$GID")
check "删除项目 → 204" "204" "$CODE"
GTASKS=$(curl -s "$B/tasks?projectId=$GID&size=100" | jget "d['data']['total']")
check "项目下的任务一起删掉" "0" "$GTASKS"

echo "== 5. 文档 =="
CODE=$(curl -s -o /dev/null -w "%{http_code}" "http://127.0.0.1:8080/v3/api-docs")
check "/v3/api-docs → 200" "200" "$CODE"
CODE=$(curl -s -o /dev/null -w "%{http_code}" -L "http://127.0.0.1:8080/swagger-ui.html")
check "/swagger-ui.html → 200" "200" "$CODE"

# 清理：删掉脚本建的验收项目
[ -n "$PID" ] && curl -s -o /dev/null -X DELETE "$B/projects/$PID"

echo "----------------------------------------"
printf "总计：\033[32m%d 通过\033[0m / \033[31m%d 失败\033[0m\n" "$PASS" "$FAIL"
[ "$FAIL" -eq 0 ] || exit 1
