package com.example.taskapi.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Set;

/**
 * ValidTaskStatus 的实现。
 *
 * <p>约定：值为 null 时返回 true，把"必填"交给 @NotBlank 之类的注解，
 * 一个校验器只负责一件事。
 */
public class TaskStatusValidator implements ConstraintValidator<ValidTaskStatus, String> {

    private static final Set<String> ALLOWED = Set.of("TODO", "DOING", "DONE");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || ALLOWED.contains(value);
    }
}
