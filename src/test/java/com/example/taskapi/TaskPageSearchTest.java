package com.example.taskapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.taskapi.mapper.ProjectMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Project;
import com.example.taskapi.model.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 分页搜索专项验收：关键字、状态、翻页、组合条件、空串、参数边界。
 *
 * <p>数据固定为 10 条：6 条标题含"分页"（其中 2 条 DOING），4 条不含。
 * 期望值全部写死成常量，任何人跑都是同一组数字，便于逐条对照。
 *
 * <p>最关键的一条是 {@link #page_twoPagesHaveNoOverlapAndNoMissing()}：
 * 把两页的 id 拼起来，必须正好等于"全量前 6 条"，证明翻页不重不漏。
 */
@SpringBootTest
@AutoConfigureMockMvc
class TaskPageSearchTest {

    /** 全表条数 */
    private static final int TOTAL = 10;
    /** 标题含"分页"的条数，也就是 keyword=分页 时的 total */
    private static final int MATCH_KEYWORD = 6;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectMapper projectMapper;

    @Autowired
    private TaskMapper taskMapper;

    private Long projectId;

    @BeforeEach
    void setUp() {
        taskMapper.delete(new LambdaQueryWrapper<Task>());
        projectMapper.delete(new LambdaQueryWrapper<Project>());

        Project project = new Project();
        project.setName("分页搜索测试项目");
        project.setDescription("TaskPageSearchTest 专用");
        projectMapper.insert(project);
        projectId = project.getId();

        // 6 条含"分页"，前 2 条是 DOING
        for (int i = 1; i <= 6; i++) {
            insertTask("分页数据" + i, i <= 2 ? "DOING" : "TODO");
        }
        // 4 条不含"分页"，全是 TODO
        for (String title : List.of("任务甲", "任务乙", "任务丙", "任务丁")) {
            insertTask(title, "TODO");
        }
    }

    @Test
    @DisplayName("搜索：keyword=分页 → total 从 10 缩到 6，本页只返回匹配项")
    void search_keywordNarrowsTotal() throws Exception {
        // 先证明不筛是全量
        mvc.perform(get("/api/tasks").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(TOTAL));

        // 加上关键字后 total 必须变小，且返回的每条标题都含"分页"
        mvc.perform(get("/api/tasks")
                        .param("keyword", "分页")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(MATCH_KEYWORD))
                .andExpect(jsonPath("$.data.records.length()").value(MATCH_KEYWORD))
                .andExpect(jsonPath("$.data.records[0].title").value(
                        org.hamcrest.Matchers.containsString("分页")));

        // total 与数据库真实条数一致（防止 total 写死或算错）
        long dbCount = taskMapper.selectCount(
                new LambdaQueryWrapper<Task>().like(Task::getTitle, "分页"));
        assertThat(dbCount).isEqualTo(MATCH_KEYWORD);
    }

    @Test
    @DisplayName("分页：第1页4条、第2页2条，total 恒为 6 —— 换页换数据、总数不变")
    void page_twoPagesHaveNoOverlapAndNoMissing() throws Exception {
        // 第 1 页
        List<Long> page1 = fetchIds("/api/tasks", "keyword", "分页", "page", "1", "size", "4");
        assertThat(page1).hasSize(4);

        // 第 2 页
        List<Long> page2 = fetchIds("/api/tasks", "keyword", "分页", "page", "2", "size", "4");
        assertThat(page2).hasSize(2);   // 6 条 ÷ 每页 4 条，最后一页只剩 2 条

        // 两页拼起来 = 全量前 6 条，且互不重复（不重不漏）
        List<Long> merged = new ArrayList<>(page1);
        merged.addAll(page2);
        assertThat(merged).doesNotHaveDuplicates();

        List<Long> expected = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                        .like(Task::getTitle, "分页")
                        .orderByDesc(Task::getId))
                .stream().map(Task::getId).toList();
        assertThat(merged).containsExactlyElementsOf(expected);

        // 每一页的 total 都必须是 6，不随页码变
        mvc.perform(get("/api/tasks").param("keyword", "分页")
                        .param("page", "2").param("size", "4"))
                .andExpect(jsonPath("$.data.total").value(MATCH_KEYWORD))
                .andExpect(jsonPath("$.data.current").value(2))
                .andExpect(jsonPath("$.data.size").value(4));
    }

    @Test
    @DisplayName("组合条件：status=DOING + keyword=分页 → total=2，两个条件同时生效")
    void search_statusAndKeywordCombined() throws Exception {
        mvc.perform(get("/api/tasks")
                        .param("status", "DOING")
                        .param("keyword", "分页")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(2));

        // 只给 status，total 会更大：说明关键字确实又筛掉了一批
        mvc.perform(get("/api/tasks").param("status", "DOING").param("size", "100"))
                .andExpect(jsonPath("$.data.total").value(2));

        // 只给关键字，total=6
        mvc.perform(get("/api/tasks").param("keyword", "分页").param("size", "100"))
                .andExpect(jsonPath("$.data.total").value(MATCH_KEYWORD));
    }

    @Test
    @DisplayName("空串关键字：等同于不筛，total 回到 10 而不是 0")
    void search_blankKeywordIgnored() throws Exception {
        mvc.perform(get("/api/tasks").param("keyword", "").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(TOTAL));

        // 纯空格也一样
        mvc.perform(get("/api/tasks").param("keyword", "   ").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(TOTAL));
    }

    @Test
    @DisplayName("搜不到：keyword=zzzz → total=0，records 是空数组而不是报错")
    void search_noMatchReturnsEmpty() throws Exception {
        mvc.perform(get("/api/tasks").param("keyword", "zzzz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.records.length()").value(0));
    }

    @Test
    @DisplayName("超出范围：page=99 → 空数组，但 total 仍是 6")
    void page_outOfRangeReturnsEmptyButKeepsTotal() throws Exception {
        mvc.perform(get("/api/tasks").param("keyword", "分页")
                        .param("page", "99").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(MATCH_KEYWORD))
                .andExpect(jsonPath("$.data.records.length()").value(0));
    }

    @Test
    @DisplayName("参数边界：page=0 → 400，size=101 → 400")
    void page_invalidParamsReturn400() throws Exception {
        mvc.perform(get("/api/tasks").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        mvc.perform(get("/api/tasks").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("按项目查：只返回本项目任务，别的项目的同名词任务不串进来")
    void page_byProjectIsolated() throws Exception {
        // 另建一个项目，塞 3 条标题也含"分页"的任务
        Project other = new Project();
        other.setName("另一个项目");
        projectMapper.insert(other);
        for (int i = 1; i <= 3; i++) {
            Task task = new Task();
            task.setProjectId(other.getId());
            task.setTitle("分页数据-他项目" + i);
            task.setStatus("TODO");
            taskMapper.insert(task);
        }

        // 本项目下就只有自己的 10 条，不受他项目 3 条影响
        mvc.perform(get("/api/projects/" + projectId + "/tasks")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(TOTAL));

        // 他项目下只有 3 条
        mvc.perform(get("/api/projects/" + other.getId() + "/tasks")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));

        // 不指定项目时，含"分页"的变成 6 + 3 = 9 条
        mvc.perform(get("/api/tasks").param("keyword", "分页").param("size", "100"))
                .andExpect(jsonPath("$.data.total").value(9));
    }

    // ---------- 工具方法 ----------

    private Task insertTask(String title, String status) {
        Task task = new Task();
        task.setProjectId(projectId);
        task.setTitle(title);
        task.setStatus(status);
        taskMapper.insert(task);
        return task;
    }

    /** 发一次请求，把 records 里的 id 按返回顺序取出来 */
    private List<Long> fetchIds(String url, String... params) throws Exception {
        var request = get(url);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        String body = mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // JsonPath 解析出来的是 Integer，转成 Long 才能和实体 id 比较
        List<Number> raw = com.jayway.jsonpath.JsonPath.read(body, "$.data.records[*].id");
        return raw.stream().map(Number::longValue).toList();
    }
}
