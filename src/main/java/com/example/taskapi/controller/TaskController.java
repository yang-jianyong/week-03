package com.example.taskapi.controller;

import com.example.taskapi.common.ApiResponse;
import com.example.taskapi.dto.OnCreate;
import com.example.taskapi.dto.OnUpdate;
import com.example.taskapi.dto.PageResult;
import com.example.taskapi.dto.TaskCreateRequest;
import com.example.taskapi.dto.TaskResponse;
import com.example.taskapi.dto.TaskUpdateRequest;
import com.example.taskapi.service.TaskService;
import com.example.taskapi.validation.ValidTaskStatus;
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
 * 任务接口层（MySQL 版）：只做三件事——收参数、调 Service、包状态码。
 *
 * <p>与第 2 周相比唯一的接口变化：列表接口从"返回全部"变成"分页 + 条件查询"。
 * 路由、方法、状态码完全不变，所以前端不用改。
 */
@Tag(name = "任务管理", description = "任务的增删改查、分页与条件查询（数据存 MySQL）")
@Validated
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "新增任务", description = "projectId 与 title 必填；status 由服务端置为 TODO")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "创建成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "参数校验失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "所属项目不存在")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<TaskResponse>> create(
            @Validated(OnCreate.class) @Valid @RequestBody TaskCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(taskService.create(request)));
    }

    @Operation(summary = "分页查询任务", description = "支持按状态、所属项目、标题关键字组合筛选")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "分页参数或 status 非法")
    })
    @GetMapping
    public ApiResponse<PageResult<TaskResponse>> page(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") @Min(1) long page,
            @Parameter(description = "每页条数，1-100") @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @Parameter(description = "任务状态，可选值 TODO / DOING / DONE")
            @RequestParam(required = false) @ValidTaskStatus String status,
            @Parameter(description = "所属项目 ID") @RequestParam(required = false) Long projectId,
            @Parameter(description = "标题关键字，模糊匹配") @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(taskService.page(page, size, status, projectId, keyword));
    }

    @Operation(summary = "查询任务详情")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "任务不存在")
    })
    @GetMapping("/{id}")
    public ApiResponse<TaskResponse> detail(
            @Parameter(description = "任务 ID", example = "1") @PathVariable Long id) {
        return ApiResponse.ok(taskService.find(id));
    }

    @Operation(summary = "修改任务", description = "只传要改的字段；null 字段不会被更新")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "修改成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "参数校验失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "任务不存在")
    })
    @PutMapping("/{id}")
    public ApiResponse<TaskResponse> update(
            @Parameter(description = "任务 ID", example = "1") @PathVariable Long id,
            @Validated(OnUpdate.class) @Valid @RequestBody TaskUpdateRequest request) {
        return ApiResponse.ok(taskService.update(id, request));
    }

    @Operation(summary = "删除任务")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "删除成功，无返回体"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "任务不存在")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "任务 ID", example = "1") @PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
