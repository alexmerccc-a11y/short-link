

package com.nageoffer.shortlink.gateway.config;

import lombok.Data;

import java.util.List;

/**
 * 路由过滤器配置对象。
 *
 * <p>这个类会被 {@link com.nageoffer.shortlink.gateway.filter.TokenValidateGatewayFilterFactory}
 * 作为泛型参数使用。Spring Cloud Gateway 在解析 application.yaml 中的路由 filters 配置时，
 * 会把配置项绑定到这个对象里，再传给过滤器的 apply 方法。</p>
 *
 * <p>从系统设计角度看，这类 Config 对象的价值是：同一套过滤逻辑可以根据不同路由传入不同配置，
 * 比如不同服务拥有不同白名单，而不需要写多个几乎一样的过滤器。</p>
 */
@Data
public class Config {

    /**
     * 白名单前置路径。
     *
     * <p>当前网关实现使用 startsWith 判断，因此配置的是“路径前缀”，不是精确路径。
     * 例如配置 /api/short-link/admin/v1/user/login，可以放行登录接口；
     * 配置 /api/short-link/admin/v1/user，则会放行这个前缀下的一批接口，需要谨慎。</p>
     */
    private List<String> whitePathList;
}
