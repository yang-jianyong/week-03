package com.example.taskapi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.taskapi.common.BusinessException;
import com.example.taskapi.common.ErrorCode;
import com.example.taskapi.dto.PageResult;
import com.example.taskapi.dto.ProjectCreateRequest;
import com.example.taskapi.dto.ProjectResponse;
import com.example.taskapi.dto.ProjectUpdateRequest;
import com.example.taskapi.dto.ProjectWithTaskRequest;
import com.example.taskapi.mapper.ProjectMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Project;
import com.example.taskapi.model.Task;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 项目业务层。本周两处演示事务，都在这个类里。
 *
 * <p>事务能不能生效只有三条铁律：<b>public 方法 + 由 Spring 代理外部调用 + 异常穿出方法</b>。
 * 少一条就静默失效，见方法上的注释。
 */
@Service
public class ProjectService {

    private static final String DEFAULT_STATUS = "TODO";

    private final ProjectMapper projectMapper;
    private final TaskMapper taskMapper;

    public ProjectService(ProjectMapper projectMapper, TaskMapper taskMapper) {
        this.projectMapper = projectMapper;
        this.taskMapper = taskMapper;
    }

    public ProjectResponse create(ProjectCreateRequest request) {
        String name = request.name().trim();
        requireNameNotUsed(name);

        Project entity = new Project();
        entity.setName(name);
        entity.setDescription(request.description());
        projectMapper.insert(entity);
        return toResponse(entity);
    }

    public PageResult<ProjectResponse> page(long current, long size, String keyword) {
        Page<Project> page = new Page<>(current, size);
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<Project>()
                .like(keyword != null && !keyword.isBlank(), Project::getName, keyword)
                .orderByDesc(Project::getId);

        Page<Project> result = projectMapper.selectPage(page, wrapper);
        var records = result.getRecords().stream().map(ProjectService::toResponse).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public ProjectResponse find(Long id) {
        return toResponse(requireProject(id));
    }

    public ProjectResponse update(Long id, ProjectUpdateRequest request) {
        requireProject(id);

        Project entity = new Project();
        entity.setId(id);
        if (request.name() != null) {
            String name = request.name().trim();
            requireNameUsableBy(name, id);   // 注意要排除自己，否则"只改描述"也会撞 409
            entity.setName(name);
        }
        if (request.description() != null) {
            entity.setDescription(request.description());
        }

        projectMapper.updateById(entity);
        return toResponse(requireProject(id));
    }

    /**
     * 删除项目，同时删掉它下面的所有任务 —— 两次写操作，必须在一个事务里。
     *
     * <p>{@code rollbackFor = Exception.class} 是必写的：
     * 默认只回滚 RuntimeException 和 Error，受检异常不会回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireProject(id);
        taskMapper.delete(new LambdaQueryWrapper<Task>().eq(Task::getProjectId, id));
        projectMapper.deleteById(id);
    }

    /**
     * 本周的核心事务场景：创建项目 + 添加首个任务。
     *
     * <p>先 insert 项目，再校验任务标题；标题不合法就抛异常。
     * 没有 {@code @Transactional} 的话，第一条 insert 已经提交，
     * 数据库里会留下一个"没有任何任务"的半成品项目 —— 这就是脏数据。
     *
     * <p>注意这个方法必须由 Controller 从外部调用：
     * 如果在本类内部写成 {@code this.createWithFirstTask(...)}，注解会被完全跳过（自调用不走代理）。
     */
    @Transactional(rollbackFor = Exception.class)
    public ProjectResponse createWithFirstTask(ProjectWithTaskRequest request) {
        String name = request.name().trim();
        requireNameNotUsed(name);

        Project project = new Project();
        project.setName(name);
        project.setDescription(request.description());
        projectMapper.insert(project);       // 第 1 次写：项目已进库（事务未提交，外部还看不到）

        // 第 2 步的规则校验：故意放在 insert 之后，让"中途失败"这个场景真实发生
        String firstTaskTitle = request.firstTaskTitle();
        if (firstTaskTitle == null || firstTaskTitle.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "首个任务标题不能为空");
        }

        Task task = new Task();
        task.setProjectId(project.getId());
        task.setTitle(firstTaskTitle.trim());
        task.setStatus(DEFAULT_STATUS);
        taskMapper.insert(task);             // 第 2 次写

        return toResponse(project);
    }

    private Project requireProject(Long id) {
        Project project = projectMapper.selectById(id);
        if (project == null) {
            throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND, "项目 " + id + " 不存在");
        }
        return project;
    }

    /** 提前查一次给用户友好提示；数据库上的 uk_project_name 是并发下的最后一道保险 */
    private void requireNameNotUsed(String name) {
        requireNameUsableBy(name, null);
    }

    private void requireNameUsableBy(String name, Long excludeId) {
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<Project>()
                .eq(Project::getName, name);
        if (excludeId != null) {
            wrapper.ne(Project::getId, excludeId);
        }
        Long count = projectMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException(ErrorCode.PROJECT_NAME_DUPLICATE, "项目名称 " + name + " 已存在");
        }
    }

    private static ProjectResponse toResponse(Project project) {
        return new ProjectResponse(project.getId(), project.getName(), project.getDescription(),
                project.getCreatedAt(), project.getUpdatedAt());
    }
}
