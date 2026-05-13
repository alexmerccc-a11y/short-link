

package com.nageoffer.shortlink.admin.config;

import com.nageoffer.shortlink.admin.common.biz.user.UserFlowRiskControlFilter;
import com.nageoffer.shortlink.admin.common.biz.user.UserTransmitFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 用户模块 Web 过滤器配置。
 *
 * <p>Spring Boot 的 {@link FilterRegistrationBean} 可以手动注册 Servlet Filter，
 * 并指定 URL 匹配范围和执行顺序。本类把用户上下文传递、用户流量风控这两个横切能力挂到请求链路上。</p>
 */
@Configuration
public class UserConfiguration {

    /**
     * 注册用户信息传递过滤器。
     *
     * <p>order = 0，表示它应尽量早执行。后续过滤器和 Controller/Service 才能通过 UserContext
     * 读取当前用户。</p>
     */
    @Bean
    public FilterRegistrationBean<UserTransmitFilter> globalUserTransmitFilter() {
        FilterRegistrationBean<UserTransmitFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new UserTransmitFilter());
        registration.addUrlPatterns("/*");
        registration.setOrder(0);
        return registration;
    }

    /**
     * 注册用户操作流量风控过滤器。
     *
     * <p>通过 {@code short-link.flow-limit.enable=true} 控制是否启用。
     * 本地学习如果没有准备好 Redis 或不想开启限流，可以在配置中关闭它。</p>
     */
    @Bean
    @ConditionalOnProperty(name = "short-link.flow-limit.enable", havingValue = "true")
    public FilterRegistrationBean<UserFlowRiskControlFilter> globalUserFlowRiskControlFilter(
            StringRedisTemplate stringRedisTemplate,
            UserFlowRiskControlConfiguration userFlowRiskControlConfiguration) {
        FilterRegistrationBean<UserFlowRiskControlFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new UserFlowRiskControlFilter(stringRedisTemplate, userFlowRiskControlConfiguration));
        registration.addUrlPatterns("/*");
        registration.setOrder(10);
        return registration;
    }
}
