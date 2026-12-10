package com.example.taskapi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.taskapi.common.BusinessException;
import com.example.taskapi.common.ErrorCode;
import com.example.taskapi.dto.PageResult;
import com.example.taskapi.dto.TaskCreateRequest;
import com.example.taskapi.dto.TaskResponse;
import com.example.taskapi.dto.TaskUpdateRequest;
import com.example.taskapi.mapper.ProjectMapper;
import com.example.taskapi.mapper.TaskMapper;
import com.example.taskapi.model.Task;
import org.springframework.stereotype.Service;

/**
 * 任务业务层：第 2 周的内存 Map 换成了 TaskMapper，业务规则一行没改。
 *
 * <p>三个值得注意的点：
 * <ol>
 *   <li>insert 之后不需要再 selectById 一次：自增主键和自动填充的时间都已回填到实体里</li>
 *   <li>部分更新直接靠 {@code updateById}：它默认跳过 null 字段（FieldStrategy.NOT_NULL），
 *       所以"没传的字段保持不变"这条语义是框架给的，不用自己拼 SQL</li>
 *   <li>分页必须走 selectPage + Page，不能自己 selectList 再内存截断——
 *       那样 total 是错的，而且数据量一大就撑爆内存</li>
 * </ol>
 */
@Service
public class TaskService {

    private static final String DEFAULT_STATUS = "TODO";

    private final TaskMapper taskMapper;
    private final ProjectMapper projectMapper;

    public TaskService(TaskMapper taskMapper, ProjectMapper projectMapper) {
        this.taskMapper = taskMapper;
        this.projectMapper = projectMapper;
    }

    public TaskResponse create(TaskCreateRequest request) {
        // 任务必须挂在存在的项目下：先查父，再插子
        requireProject(request.projectId());

        Task entity = new Task();
        entity.setProjectId(request.projectId());
        entity.setTitle(request.title().trim());
        entity.setDescription(request.description());
        entity.setStatus(DEFAULT_STATUS);

        taskMapper.insert(entity);   // 这一步之后 entity.getId() 已有值（自增回填）
        return toResponse(entity);
    }

    /**
     * 分页 + 条件查询。
     *
     * <p>Wrapper 的第一个参数是"条件是否生效"的开关：
     * 传 false 时这段条件不会拼进 SQL，这正是动态查询的标准写法。
     */
    public PageResult<TaskResponse> page(long current, long size,
                                         String status, Long projectId, String keyword) {
        return queryPage(current, size, status, projectId, keyword);
    }

    /**
     * 查某个项目下的任务列表（项目详情页的"任务清单"）。
     *
     * <p>先校验项目存在，再查任务：项目不存在要返回 404，
     * 不能返回一个空列表 —— 那会让调用方误以为"项目在，只是还没建任务"。
     */
    public PageResult<TaskResponse> pageByProject(Long projectId, long current, long size, String status) {
        requireProject(projectId);
        return queryPage(current, size, status, projectId, null);
    }

    /** 分页查询的唯一实现：上面两个方法只是入口不同，拼条件、算 total 的逻辑只有这一份 */
    private PageResult<TaskResponse> queryPage(long current, long size,
                                               String status, Long projectId, String keyword) {
        Page<Task> page = new Page<>(current, size);

        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<Task>()
                .eq(status != null && !status.isBlank(), Task::getStatus, status)
                .eq(projectId != null, Task::getProjectId, projectId)
                .like(keyword != null && !keyword.isBlank(), Task::getTitle, keyword)
                .orderByDesc(Task::getId);

        Page<Task> result = taskMapper.selectPage(page, wrapper);
        var records = result.getRecords().stream().map(TaskService::toResponse).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public TaskResponse find(Long id) {
        return toResponse(requireTask(id));
    }

    public TaskResponse update(Long id, TaskUpdateRequest request) {
        // 先把要改的字段装进实体，只 set 客户端真的传了的字段
        Task entity = new Task();
        entity.setId(id);
        if (request.title() != null) {
            entity.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            entity.setDescription(request.description());
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }

        // null 字段不会出现在 SET 里；updatedAt 由 MyMetaObjectHandler 自动刷新
        int rows = taskMapper.updateById(entity);
        if (rows == 0) {
            throw notFound(id);
        }
        return toResponse(requireTask(id));
    }

    public void delete(Long id) {
        if (taskMapper.deleteById(id) == 0) {
            throw notFound(id);
        }
    }

    private Task requireTask(Long id) {
        Task task = taskMapper.selectById(id);
        if (task == null) {
            throw notFound(id);
        }
        return task;
    }

    private void requireProject(Long projectId) {
        if (projectMapper.selectById(projectId) == null) {
            throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND, "项目 " + projectId + " 不存在");
        }
    }

    private static BusinessException notFound(Long id) {
        return new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务 " + id + " 不存在");
    }

    private static TaskResponse toResponse(Task task) {
        return new TaskResponse(task.getId(), task.getProjectId(), task.getTitle(),
                task.getDescription(), task.getStatus(), task.getCreatedAt(), task.getUpdatedAt());
    }
}
