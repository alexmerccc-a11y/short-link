

package com.nageoffer.shortlink.project;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 短链接核心服务启动类。
 *
 * <p>project 模块负责短链接创建、跳转、回收站状态变更、访问统计写入与查询。
 * 它是系统的核心业务服务。</p>
 *
 * <p>独立微服务部署时启动这个类；聚合部署时由 aggregation 模块扫描并加载 project 的 Bean。</p>
 */
@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.nageoffer.shortlink.project.dao.mapper")
public class ShortLinkApplication {

    /**
     * project 独立部署时的启动入口。
     */
    public static void main(String[] args) {
        SpringApplication.run(ShortLinkApplication.class, args);
    }
}
