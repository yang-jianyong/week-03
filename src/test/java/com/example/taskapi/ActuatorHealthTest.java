package com.example.taskapi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * actuator 健康检查验收：引入 spring-boot-starter-actuator 后，
 * 运维/负载均衡可以直接探 /actuator/health，不用依赖业务接口。
 *
 * <p>只验两件事：
 * <ol>
 *   <li>默认暴露的 /actuator/health 返回 200 且 status=UP</li>
 *   <li>未配置暴露的端点不对外，访问返回 404（默认只开 health）</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
class ActuatorHealthTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("健康检查：/actuator/health 返回 200，status=UP")
    void healthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("暴露范围受控：未配置的 /actuator/info 返回 404，不是 200")
    void infoIsNotExposed() throws Exception {
        mvc.perform(get("/actuator/info"))
                .andExpect(status().isNotFound());
    }
}
