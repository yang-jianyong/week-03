package com.example.taskapi.model;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 任务实体，对应 task 表。
 *
 * <p>第 2 周这里是 record，本周必须改成"可变类"：
 * MyBatis-Plus 靠反射 + 无参构造 + setter 给字段赋值，
 * record 的字段都是 final、没有 setter，用它当实体会在 insert 时报错或查出来全是 null。
 * record 从此只用来做 DTO（入参/出参）。
 *
 * <p>字段名与列名的映射：
 * title / description / status 靠 map-underscore-to-camel-case 自动映射；
 * projectId 显式标 @TableField("project_id")，一是更直白，二是演示"名字对不上时怎么补救"。
 */
@TableName("task")
public class Task {

    /** 主键策略 AUTO = 用数据库的 AUTO_INCREMENT，insert 后自增 id 会回填到这个字段 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 所属项目，对应 project 表的 id */
    @TableField("project_id")
    private Long projectId;

    private String title;

    private String description;

    /** TODO / DOING / DONE */
    private String status;

    /** INSERT 时由 MyMetaObjectHandler 填充 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** INSERT 和 UPDATE 时都填充 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public Task() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
