package com.example.taskapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.taskapi.mapper.ProjectMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Project;
import com.example.taskapi.model.Task;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 分页接口专项验收（不涉及搜索条件，只验"分页"本身）。
 *
 * <p>验四件事：
 * <ol>
 *   <li>接口契约：默认 page=1 / size=10，返回体恰好 4 个字段</li>
 *   <li>切片正确：多页拼起来等于全量，不重不漏</li>
 *   <li>total 恒定：换页只改 records，不改 total</li>
 *   <li>边界：size 上限 100、page 最小 1、空表返回 0 而不是 null</li>
 * </ol>
 *
 * <p>数据固定 10 条，期望值写成常量，任何人跑都是同一组数字。
 */
@SpringBootTest
@AutoConfigureMockMvc
class PagingApiTest {

    private static final int TOTAL = 10;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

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
        project.setName("分页接口测试项目");
        projectMapper.insert(project);
        projectId = project.getId();

        for (int i = 1; i <= TOTAL; i++) {
            Task task = new Task();
            task.setProjectId(projectId);
            task.setTitle("分页任务" + i);
            task.setStatus("TODO");
            taskMapper.insert(task);
        }
    }

    @Test
    @DisplayName("默认参数：不传 page/size 时按 page=1、size=10 返回")
    void defaultParamsApplied() throws Exception {
        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.current").value(1))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.total").value(TOTAL))
                .andExpect(jsonPath("$.data.records.length()").value(TOTAL));
    }

    @Test
    @DisplayName("返回结构：data 里恰好 4 个字段，不泄漏 IPage 的 pages/orders 等内部字段")
    void responseShapeHasExactlyFourFields() throws Exception {
        String body = mvc.perform(get("/api/tasks").param("page", "1").param("size", "3"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> root = objectMapper.readValue(
                body, new TypeReference<Map<String, Object>>() { });

        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) root.get("data");

        // 恰好这四个：多一个说明把 IPage 直接暴露出去了
        assertThat(data).containsOnlyKeys("records", "total", "current", "size");
    }

    @Test
    @DisplayName("切片正确：size=4 的三页拼起来，等于全量 10 条，不重不漏")
    void pagesSliceWithoutOverlapOrMissing() throws Exception {
        List<Long> merged = new ArrayList<>();
        merged.addAll(fetchIds(1, 4));   // 4 条
        merged.addAll(fetchIds(2, 4));   // 4 条
        merged.addAll(fetchIds(3, 4));   // 2 条

        assertThat(merged).hasSize(TOTAL).doesNotHaveDuplicates();

        List<Long> expected = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                        .orderByDesc(Task::getId))
                .stream().map(Task::getId).toList();
        assertThat(merged).containsExactlyElementsOf(expected);
    }

    @Test
    @DisplayName("total 恒定：第1页和第3页的 total 都是 10，只有 records 在变")
    void totalStaysConstantAcrossPages() throws Exception {
        mvc.perform(get("/api/tasks").param("page", "1").param("size", "4"))
                .andExpect(jsonPath("$.data.total").value(TOTAL))
                .andExpect(jsonPath("$.data.records.length()").value(4));

        // 最后一页只剩 2 条，但 total 还是 10
        mvc.perform(get("/api/tasks").param("page", "3").param("size", "4"))
                .andExpect(jsonPath("$.data.total").value(TOTAL))
                .andExpect(jsonPath("$.data.records.length()").value(2));

        // 超出范围：空数组，total 依然是 10（不是 0)
        mvc.perform(get("/api/tasks").param("page", "99").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(TOTAL))
                .andExpect(jsonPath("$.data.records.length()").value(0));
    }

    @Test
    @DisplayName("参数边界：size=100 放行，size=101 / page=0 / size=0 一律 400")
    void sizeAndPageBoundaries() throws Exception {
        // 上限 100 本身是合法的
        mvc.perform(get("/api/tasks").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(100));

        mvc.perform(get("/api/tasks").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        mvc.perform(get("/api/tasks").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        mvc.perform(get("/api/tasks").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("空表：total=0、records 是空数组而不是 null")
    void emptyTableReturnsZeroAndEmptyArray() throws Exception {
        taskMapper.delete(new LambdaQueryWrapper<Task>());

        mvc.perform(get("/api/tasks").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records.length()").value(0));
    }

    // ---------- 工具方法 ----------

    /** 取某一页的 id 列表（按接口返回顺序） */
    private List<Long> fetchIds(int page, int size) throws Exception {
        String body = mvc.perform(get("/api/tasks")
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.current").value(page))
                .andExpect(jsonPath("$.data.total").value(TOTAL))
                .andReturn().getResponse().getContentAsString();

        List<Number> raw = com.jayway.jsonpath.JsonPath.read(body, "$.data.records[*].id");
        return raw.stream().map(Number::longValue).toList();
    }
}
