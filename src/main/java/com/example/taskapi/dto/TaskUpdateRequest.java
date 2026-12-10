package com.example.taskapi.dto;

import com.example.taskapi.validation.ValidTaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 修改任务的入参：所有字段都可空，传了才改（部分更新）。
 *
 * <p>注意：这里所有约束都声明在 OnUpdate 分组下。
 * 因为控制器上用 @Validated(OnUpdate.class) 触发校验时，
 * 默认组（Default）的约束不会生效——这是分组校验最常见的坑。
 */
@Schema(description = "修改任务请求（只需传要改的字段）")
public record TaskUpdateRequest(

        @Schema(description = "任务标题", example = "写周报（改）")
        @Size(max = 50, groups = OnUpdate.class, message = "标题最长 50 个字符")
        @Pattern(regexp = "(?s).*\\S.*", groups = OnUpdate.class, message = "标题不能为空白")
        String title,

        @Schema(description = "任务描述", example = "周四前提交")
        @Size(max = 500, groups = OnUpdate.class, message = "描述最长 500 个字符")
        String description,

        @Schema(description = "任务状态", example = "DOING", allowableValues = {"TODO", "DOING", "DONE"})
        @ValidTaskStatus(groups = OnUpdate.class)
        String status
) {
}
