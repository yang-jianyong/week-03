package com.example.taskapi.controller;

import com.example.taskapi.common.ApiResponse;
import com.example.taskapi.dto.OnCreate;
import com.example.taskapi.dto.OnUpdate;
import com.example.taskapi.dto.PageResult;
import com.example.taskapi.dto.ProjectCreateRequest;
import com.example.taskapi.dto.ProjectResponse;
import com.example.taskapi.dto.ProjectUpdateRequest;
import com.example.taskapi.dto.ProjectWithTaskRequest;
import com.example.taskapi.dto.TaskResponse;
import com.example.taskapi.service.ProjectService;
import com.example.taskapi.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目接口层：Project 的 CRUD + 分页，以及本周的事务场景入口。
 */
@Tag(name = "项目管理", description = "项目的增删改查、分页，以及「创建项目并添加首个任务」事务示例")
@Validated
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final TaskService taskService;

    public ProjectController(ProjectService projectService, TaskService taskService) {
        this.projectService = projectService;
        this.taskService = taskService;
    }

    @Operation(summary = "新增项目", description = "name 唯一，重复会返回 409")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "创建成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "参数校验失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "项目名称已存在")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<ProjectResponse>> create(
            @Validated(OnCreate.class) @Valid @RequestBody ProjectCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(projectService.create(request)));
    }

    @Operation(summary = "创建项目并添加首个任务（事务）",
            description = "两次写库在一个事务内：任务创建失败时项目会一起回滚，不会留下空项目")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "项目与首个任务都创建成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "首个任务标题为空"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "项目名称已存在")
    })
    @PostMapping("/with-first-task")
    public ResponseEntity<ApiResponse<ProjectResponse>> createWithFirstTask(
            @Validated(OnCreate.class) @Valid @RequestBody ProjectWithTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(projectService.createWithFirstTask(request)));
    }

    @Operation(summary = "分页查询项目", description = "支持按名称关键字模糊搜索")
    @GetMapping
    public ApiResponse<PageResult<ProjectResponse>> page(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") @Min(1) long page,
            @Parameter(description = "每页条数，1-100") @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @Parameter(description = "项目名称关键字") @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(projectService.page(page, size, keyword));
    }

    @Operation(summary = "查询项目详情")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "项目不存在")
    })
    @GetMapping("/{id}")
    public ApiResponse<ProjectResponse> detail(
            @Parameter(description = "项目 ID", example = "1") @PathVariable Long id) {
        return ApiResponse.ok(projectService.find(id));
    }

    @Operation(summary = "查询项目下的任务列表", description = "项目不存在返回 404；可按状态过滤，分页")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "项目不存在")
    })
    @GetMapping("/{id}/tasks")
    public ApiResponse<PageResult<TaskResponse>> tasks(
            @Parameter(description = "项目 ID", example = "1") @PathVariable Long id,
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") @Min(1) long page,
            @Parameter(description = "每页条数，1-100") @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @Parameter(description = "任务状态过滤：TODO/DOING/DONE") @RequestParam(required = false) String status) {
        return ApiResponse.ok(taskService.pageByProject(id, page, size, status));
    }

    @Operation(summary = "修改项目", description = "只传要改的字段")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "修改成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "参数校验失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "项目不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "改后的名称与他人重复")
    })
    @PutMapping("/{id}")
    public ApiResponse<ProjectResponse> update(
            @Parameter(description = "项目 ID", example = "1") @PathVariable Long id,
            @Validated(OnUpdate.class) @Valid @RequestBody ProjectUpdateRequest request) {
        return ApiResponse.ok(projectService.update(id, request));
    }

    @Operation(summary = "删除项目", description = "同时删除该项目下的所有任务（同一事务）")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "删除成功，无返回体"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "项目不存在")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "项目 ID", example = "1") @PathVariable Long id) {
        projectService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
