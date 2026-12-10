package com.example.taskapi.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 自动填充时间字段：省掉在每个 Service 里手写 setCreatedAt(now) / setUpdatedAt(now)。
 *
 * <p>配合实体上的 {@code @TableField(fill = FieldFill.INSERT / INSERT_UPDATE)} 生效：
 * <ul>
 *   <li>insert 时：createdAt、updatedAt 都填当前时间</li>
 *   <li>update 时：只刷新 updatedAt</li>
 * </ul>
 *
 * <p>strictInsertFill 的第一个参数是实体属性名（驼峰），不是列名。
 */
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
    }
}
