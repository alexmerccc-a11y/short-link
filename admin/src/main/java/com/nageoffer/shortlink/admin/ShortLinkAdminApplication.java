

package com.nageoffer.shortlink.admin;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 短链接后管服务启动类。
 *
 * <p>admin 模块负责用户、分组、后管入口、回收站查询编排、统计查询转发等能力。
 * 它通过 Feign 调用 project 模块完成真实短链业务。</p>
 *
 * <p>{@code @EnableDiscoveryClient} 让服务可以注册到 Nacos；
 * {@code @EnableFeignClients} 开启 Feign 客户端扫描；
 * {@code @MapperScan} 扫描 admin 模块自己的 MyBatis Mapper。</p>
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients("com.nageoffer.shortlink.admin.remote")
@MapperScan("com.nageoffer.shortlink.admin.dao.mapper")
public class ShortLinkAdminApplication {

    /**
     * admin 独立部署时的启动入口。
     *
     * <p>如果你启动的是 aggregation 模块，则不需要单独启动这个类。</p>
     */
    public static void main(String[] args) {
        SpringApplication.run(ShortLinkAdminApplication.class, args);
    }
}
