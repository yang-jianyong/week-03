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
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 项目接口的集成测试：真实走 HTTP 层 + 真实 MySQL（task_api_test 库）。
 *
 * <p>为什么不用 @WebMvcTest：本周接口的成败依赖数据库行为
 * （自增主键回填、唯一索引冲突、分页 LIMIT、事务），
 * 把 Mapper mock 掉就等于什么都没测。
 *
 * <p>每个用例前清表，保证互不影响 —— 代价是不能用 @Transactional 测试级回滚（见 ProjectTxTest 的说明）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProjectApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectMapper projectMapper;

    @Autowired
    private TaskMapper taskMapper;

    @BeforeEach
    void cleanTables() {
        // 先删子表再删父表；没有外键约束也建议保持这个顺序
        taskMapper.delete(new LambdaQueryWrapper<Task>());
        projectMapper.delete(new LambdaQueryWrapper<Project>());
    }

    @Test
    @DisplayName("新增项目：名称合法 → 201，返回 id 与时间戳")
    void create_ok() throws Exception {
        mvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"项目A","description":"第一个项目"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.name").value("项目A"))
                .andExpect(jsonPath("$.data.createdAt").exists())
                .andExpect(jsonPath("$.data.updatedAt").exists());

        assertThat(projectMapper.selectCount(null)).isEqualTo(1L);
    }

    @Test
    @DisplayName("新增项目：名称重复 → 409，code=40901")
    void create_duplicateName_returns409() throws Exception {
        String body = """
                {"name":"重复项目"}
                """;
        mvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @DisplayName("分页查询：size 生效，total 是总数而不是本页条数")
    void page_ok() throws Exception {
        for (String name : new String[]{"项目A", "项目B", "项目C"}) {
            projectMapper.insert(newProject(name));
        }

        mvc.perform(get("/api/projects").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.current").value(1))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(2));
    }

    @Test
    @DisplayName("项目详情：id 不存在 → 404，code=40403")
    void detail_notFound_returns404() throws Exception {
        mvc.perform(get("/api/projects/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40403));
    }

    @Test
    @DisplayName("修改项目：只传描述，名称保持不变（updateById 跳过 null 字段）")
    void update_partial_keepsName() throws Exception {
        Project project = newProject("原名称");
        projectMapper.insert(project);

        mvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"只改描述"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("原名称"))
                .andExpect(jsonPath("$.data.description").value("只改描述"));

        // 再查一次数据库，确认真的落库了
        Project reloaded = projectMapper.selectById(project.getId());
        assertThat(reloaded.getName()).isEqualTo("原名称");
        assertThat(reloaded.getDescription()).isEqualTo("只改描述");
    }

    @Test
    @DisplayName("删除项目：204，且项目下的任务一起删掉（级联事务）")
    void delete_cascadesTasks() throws Exception {
        mvc.perform(post("/api/projects/with-first-task")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"待删项目","firstTaskTitle":"首个任务"}
                                """))
                .andExpect(status().isCreated());

        Project project = projectMapper.selectOne(
                new LambdaQueryWrapper<Project>().eq(Project::getName, "待删项目"));
        assertThat(taskMapper.selectCount(null)).isEqualTo(1L);

        mvc.perform(delete("/api/projects/" + project.getId()))
                .andExpect(status().isNoContent());

        assertThat(projectMapper.selectCount(null)).isZero();
        assertThat(taskMapper.selectCount(null)).isZero();
    }

    @Test
    @DisplayName("项目下的任务列表：只返回本项目任务，total 是该项目下的总数")
    void tasks_byProject_onlyOwnTasks() throws Exception {
        Project a = newProject("项目A");
        Project b = newProject("项目B");
        projectMapper.insert(a);
        projectMapper.insert(b);

        taskMapper.insert(newTask(a.getId(), "A-任务1", "TODO"));
        taskMapper.insert(newTask(a.getId(), "A-任务2", "DONE"));
        taskMapper.insert(newTask(b.getId(), "B-任务1", "TODO"));

        mvc.perform(get("/api/projects/" + a.getId() + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(2))
                .andExpect(jsonPath("$.data.records[*].projectId",
                        org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(a.getId().intValue()))));
    }

    @Test
    @DisplayName("项目下的任务列表：status 过滤生效")
    void tasks_byProject_filterByStatus() throws Exception {
        Project project = newProject("项目C");
        projectMapper.insert(project);

        taskMapper.insert(newTask(project.getId(), "待办任务", "TODO"));
        taskMapper.insert(newTask(project.getId(), "已完成任务", "DONE"));

        mvc.perform(get("/api/projects/" + project.getId() + "/tasks").param("status", "DONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].title").value("已完成任务"));
    }

    @Test
    @DisplayName("项目下的任务列表：项目不存在 → 404（不是空列表），code=40403")
    void tasks_projectNotFound_returns404() throws Exception {
        mvc.perform(get("/api/projects/999999/tasks"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40403));
    }

    @Test
    @DisplayName("事务-接口层：项目 + 首个任务一起创建 → 201，两条记录同时落库")
    void createWithFirstTask_throughHttp_ok() throws Exception {
        mvc.perform(post("/api/projects/with-first-task")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"事务正常项目","description":"走 HTTP 接口","firstTaskTitle":"需求梳理"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.name").value("事务正常项目"));

        assertThat(projectMapper.selectCount(null)).isEqualTo(1L);
        assertThat(taskMapper.selectCount(null)).isEqualTo(1L);

        Task firstTask = taskMapper.selectList(null).get(0);
        assertThat(firstTask.getTitle()).isEqualTo("需求梳理");
        assertThat(firstTask.getStatus()).isEqualTo("TODO");
    }

    @Test
    @DisplayName("事务-接口层：首个任务标题空白 → 400，且项目一行都不留（insert 被回滚）")
    void createWithFirstTask_throughHttp_blankTitleRollsBack() throws Exception {
        // firstTaskTitle 只标了 @Size，所以能进 Service，在"项目已 insert"之后才失败
        mvc.perform(post("/api/projects/with-first-task")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"半成品项目","description":"应该被一起回滚","firstTaskTitle":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("首个任务标题不能为空")));

        // 关键断言：接口报了 400 之后，项目表必须是空的
        assertThat(projectMapper.selectCount(null)).isZero();
        assertThat(taskMapper.selectCount(null)).isZero();
        assertThat(projectMapper.selectOne(
                new LambdaQueryWrapper<Project>().eq(Project::getName, "半成品项目"))).isNull();
    }

    private static Project newProject(String name) {
        Project project = new Project();
        project.setName(name);
        project.setDescription("测试用");
        return project;
    }

    private static Task newTask(Long projectId, String title, String status) {
        Task task = new Task();
        task.setProjectId(projectId);
        task.setTitle(title);
        task.setStatus(status);
        return task;
    }
}
