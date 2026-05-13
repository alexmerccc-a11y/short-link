

package com.nageoffer.shortlink.aggregation;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 短链接聚合应用启动类。
 *
 * <p>这个模块的定位比较特殊：它不是一个全新的业务域，而是把 admin 和 project 两个模块
 * 扫描到同一个 Spring Boot 应用里运行。课程后期做微服务改造时，admin、project 可以独立部署；
 * 本地学习或聚合部署时，则可以直接启动 aggregation，减少需要同时启动的进程数量。</p>
 *
 * <p>{@code scanBasePackages} 会扫描 admin/project 的 Controller、Service、配置类等 Bean；
 * {@code @MapperScan} 会扫描两个模块的 MyBatis Mapper。也正因为这样，如果你同时在不同模块中
 * 重复扫描 Mapper，启动日志里可能看到 “Bean already defined” 之类的提示。</p>
 */
@EnableDiscoveryClient
@SpringBootApplication(scanBasePackages = {
        "com.nageoffer.shortlink.admin",
        "com.nageoffer.shortlink.project"
})
@MapperScan(value = {
        "com.nageoffer.shortlink.project.dao.mapper",
        "com.nageoffer.shortlink.admin.dao.mapper"
})
public class AggregationServiceApplication {

    /**
     * 聚合服务入口。
     *
     * <p>本地调试时启动这个类，通常就同时具备用户管理、短链接管理、跳转、统计等后端能力。
     * 但 Redis、MySQL、RocketMQ、Nacos 等外部依赖仍然需要提前准备好。</p>
     */
    public static void main(String[] args) {
        SpringApplication.run(AggregationServiceApplication.class, args);
    }
}
