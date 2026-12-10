package com.example.taskapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自定义校验注解：任务状态只能是 TODO / DOING / DONE。
 *
 * <p>自定义校验三件套：@Constraint 指路 + 实现 ConstraintValidator + isValid 返回布尔。
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TaskStatusValidator.class)
public @interface ValidTaskStatus {

    String message() default "任务状态只能是 TODO、DOING 或 DONE";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
