package com.example.taskapi.dto;

/**
 * 校验分组：新增场景。
 *
 * <p>为什么要分组：新增要求 title 必填，修改允许只传要改的字段，
 * 同一套规则无法同时满足，所以用分组把"场景"显式化。
 */
public interface OnCreate {
}
