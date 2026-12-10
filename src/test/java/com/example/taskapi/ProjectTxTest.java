package com.example.taskapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.taskapi.common.BusinessException;
import com.example.taskapi.common.ErrorCode;
import com.example.taskapi.dto.ProjectResponse;
import com.example.taskapi.dto.ProjectWithTaskRequest;
import com.example.taskapi.mapper.ProjectMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Project;
import com.example.taskapi.model.Task;
import com.example.taskapi.service.ProjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 事务回滚测试 —— 本周清单点名要的那一个用例。
 *
 * <p><b>这个类上没有 @Transactional，这是故意的。</b>
 * 如果加上它，Spring 测试框架会用外层事务包住整个测试、结束后统一回滚，
 * 于是无论被调用方法回滚没回滚，数据最后都会消失，断言永远通过，什么也没验证到。
 *
 * <p>正确做法：测试自身不开事务，靠 @BeforeEach 清表保证数据干净，
 * 然后直接查库断言"项目有没有残留"。
 */
@SpringBootTest
class ProjectTxTest {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ProjectMapper projectMapper;

    @Autowired
    private TaskMapper taskMapper;

    @BeforeEach
    void cleanTables() {
        taskMapper.delete(new LambdaQueryWrapper<Task>());
        projectMapper.delete(new LambdaQueryWrapper<Project>());
    }

    @Test
    @DisplayName("事务：首个任务标题为空 → 抛异常，项目必须一起回滚（不留空项目）")
    void createWithFirstTask_blankTitle_rollsBackProject() {
        long projectCountBefore = projectMapper.selectCount(null);

        assertThatThrownBy(() -> projectService.createWithFirstTask(
                new ProjectWithTaskRequest("半成品项目", "描述", "  ")))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));

        // 关键断言：项目没有落库。没有 @Transactional 的话这里会是 1，脏数据就留下了
        assertThat(projectMapper.selectCount(null)).isEqualTo(projectCountBefore);
        assertThat(projectMapper.selectOne(
                new LambdaQueryWrapper<Project>().eq(Project::getName, "半成品项目"))).isNull();
        assertThat(taskMapper.selectCount(null)).isZero();
    }

    @Test
    @DisplayName("事务：两步都成功 → 项目与首个任务同时落库")
    void createWithFirstTask_ok() {
        ProjectResponse response = projectService.createWithFirstTask(
                new ProjectWithTaskRequest("完整项目", "描述", "需求梳理"));

        assertThat(response.id()).isNotNull();
        assertThat(projectMapper.selectById(response.id())).isNotNull();

        Task firstTask = taskMapper.selectOne(
                new LambdaQueryWrapper<Task>().eq(Task::getProjectId, response.id()));
        assertThat(firstTask).isNotNull();
        assertThat(firstTask.getTitle()).isEqualTo("需求梳理");
        assertThat(firstTask.getStatus()).isEqualTo("TODO");
    }
}
