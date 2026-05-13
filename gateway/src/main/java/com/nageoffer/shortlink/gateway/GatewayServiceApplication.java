

package com.nageoffer.shortlink.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 网关服务启动类。
 *
 * <p>Gateway 是所有后端接口的统一入口，负责路由转发和通用横切逻辑。
 * 当前项目最重要的横切逻辑是 token 校验：请求先经过网关，校验通过后再转发到 admin/project。</p>
 */
@SpringBootApplication
public class GatewayServiceApplication {

    /**
     * Gateway 独立部署时的启动入口。
     */
    public static void main(String[] args) {
        SpringApplication.run(GatewayServiceApplication.class, args);
    }
}
