package com.example.taskapi;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 第 3 周入口（数据库版）。
 *
 * <p>{@code @MapperScan} 告诉 MyBatis 去哪里找 Mapper 接口，
 * 有了它就不必在每个接口上写 {@code @Mapper}。
 * ------
 * 注意：这个注解作用是"注册 Mapper 的 BeanDefinition"，
 * 它和 {@code @ComponentScan} 是两条独立的路径，所以放在启动类上最直观。
 */
@SpringBootApplication
@MapperScan("com.example.taskapi.mapper")
public class TaskApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaskApiApplication.class, args);
    }
}
