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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 任务接口集成测试：覆盖新增、参数校验、父资源不存在、分页筛选、部分更新、删除。
 */
@SpringBootTest
@AutoConfigureMockMvc
class TaskApiTest {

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
        project.setName("测试项目");
        project.setDescription("分页测试用");
        projectMapper.insert(project);
        projectId = project.getId();
    }

    @Test
    @DisplayName("新增任务：201，状态默认 TODO，自增 id 与时间戳自动回填")
    void create_ok() throws Exception {
        mvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":%d,"title":"写周报","description":"周五前"}
                                """.formatted(projectId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.projectId").value(projectId.intValue()))
                .andExpect(jsonPath("$.data.title").value("写周报"))
                .andExpect(jsonPath("$.data.status").value("TODO"))
                .andExpect(jsonPath("$.data.createdAt").exists());

        assertThat(taskMapper.selectCount(null)).isEqualTo(1L);
    }

    @Test
    @DisplayName("新增任务：标题为空白 → 400，code=40001，且不落库")
    void create_blankTitle_returns400() throws Exception {
        mvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":%d,"title":"   "}
                                """.formatted(projectId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("标题不能为空")));

        assertThat(taskMapper.selectCount(null)).isZero();
    }

    @Test
    @DisplayName("新增任务：所属项目不存在 → 404，code=40403")
    void create_projectNotFound_returns404() throws Exception {
        mvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":999999,"title":"孤儿任务"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40403));
    }

    @Test
    @DisplayName("分页查询：按状态筛选只返回匹配项，total 跟着变")
    void page_filterByStatus() throws Exception {
        insertTask("任务1", "TODO");
        insertTask("任务2", "DOING");
        insertTask("任务3", "DOING");

        mvc.perform(get("/api/tasks")
                        .param("page", "1")
                        .param("size", "10")
                        .param("status", "DOING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(2))
                .andExpect(jsonPath("$.data.records[0].status").value("DOING"));
    }

    @Test
    @DisplayName("修改任务：只传 status，标题等其它字段保持不变")
    void update_partial_onlyChangesStatus() throws Exception {
        Task task = insertTask("待改任务", "TODO");

        mvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"DOING"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DOING"))
                .andExpect(jsonPath("$.data.title").value("待改任务"));

        Task reloaded = taskMapper.selectById(task.getId());
        assertThat(reloaded.getStatus()).isEqualTo("DOING");
        assertThat(reloaded.getTitle()).isEqualTo("待改任务");
    }

    @Test
    @DisplayName("删除任务：id 不存在 → 404，code=40401")
    void delete_notFound_returns404() throws Exception {
        mvc.perform(delete("/api/tasks/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    private Task insertTask(String title, String status) {
        Task task = new Task();
        task.setProjectId(projectId);
        task.setTitle(title);
        task.setStatus(status);
        taskMapper.insert(task);
        return task;
    }
}
