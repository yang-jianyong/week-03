package com.example.taskapi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.taskapi.model.Task;

/**
 * 任务 Mapper。
 *
 * <p>整个数据访问层就这四行——BaseMapper&lt;T&gt; 已经提供了
 * insert / updateById / deleteById / selectById / selectList / selectPage / selectCount 等 17 个方法，
 * 一条 SQL 都不用写。需要复杂 SQL 时再在这个接口里加方法 + 注解或 XML。
 *
 * <p>没有 @Mapper 注解：启动类上的 @MapperScan("com.example.taskapi.mapper") 已经统一扫描。
 */
public interface TaskMapper extends BaseMapper<Task> {
}
