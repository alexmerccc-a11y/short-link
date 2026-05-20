

package com.nageoffer.shortlink.gateway.filter;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.nageoffer.shortlink.gateway.config.Config;
import com.nageoffer.shortlink.gateway.dto.GatewayErrorResult;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * Spring Cloud Gateway 的登录态校验过滤器工厂。
 *
 * <p>这个类继承的是 {@link AbstractGatewayFilterFactory}，所以它不是自动拦截所有请求的
 * {@code GlobalFilter}，而是“路由级过滤器”：只有在 gateway 的 route.filters 中配置了
 * TokenValidate 过滤器的路由，才会执行这里的逻辑。</p>
 *
 * <p>本项目的认证方案是 Redis Token：</p>
 * <ul>
 *     <li>客户端请求头携带 username 和 token；</li>
 *     <li>网关用 username 拼出 Redis key：short-link:login:{username}；</li>
 *     <li>再用 token 作为 Hash field 查询用户 JSON；</li>
 *     <li>查到说明登录态有效，查不到说明未登录或 token 过期。</li>
 * </ul>
 *
 * <p>它体现了一个常见微服务边界设计：认证在 Gateway 做，业务服务只接收网关注入的可信用户信息，
 * 不让每个业务服务都重复解析 token。</p>
 *
 * <p>请求链路可以按下面理解：</p>
 * <pre>
 * 浏览器/前端
 *   -> 请求头携带 username、token
 * Gateway TokenValidateGatewayFilterFactory
 *   -> 校验白名单
 *   -> 查询 Redis 登录态
 *   -> 注入 userId、realName
 * admin/project 服务
 *   -> UserTransmitFilter 读取请求头
 *   -> UserContext 保存当前登录用户
 *   -> Controller/Service 执行业务
 * </pre>
 *
 * <p>注意：token 不会继续放入 UserContext。token 是认证凭证，业务服务通常只需要知道“当前是谁”，
 * 不应该把业务逻辑建立在 token 字符串本身上。</p>
 */
@Component
public class TokenValidateGatewayFilterFactory extends AbstractGatewayFilterFactory<Config> {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 构造过滤器工厂，并声明配置对象类型。
     *
     * <p>{@code super(Config.class)} 是 GatewayFilterFactory 的关键写法。
     * Gateway 会根据这个类型把 YAML 中的配置绑定成 Config，再传给 {@link #apply(Config)}。</p>
     */
    public TokenValidateGatewayFilterFactory(StringRedisTemplate stringRedisTemplate) {
        super(Config.class);
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 根据路由配置创建真正执行请求过滤的 GatewayFilter。
     *
     * <p>你可以把这个方法理解成“过滤器工厂的组装阶段”：
     * apply 方法在路由加载时执行，返回的 lambda 才会在每次请求进来时执行。</p>
     *
     * @param config 当前路由的过滤器配置，主要包括白名单路径
     * @return 每次请求都会执行的过滤器逻辑
     */
    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            String requestPath = request.getPath().toString();
            String requestMethod = request.getMethod().name();
            // Gateway 是所有后端请求的统一入口：白名单接口放行，其余接口必须先校验登录态。
            // 这里做认证，后面的 admin/project 服务就可以只关注业务逻辑。
            if (!isPathInWhiteList(requestPath, requestMethod, config.getWhitePathList())) {
                // 当前项目的客户端会同时传 username 和 token。
                // token 的有效性由 Redis 中的 short-link:login:{username} 决定，而不是由 token 自身决定。
                // 这和 JWT 最大区别在于：Redis 中删除登录态后，token 会立即失效，天然支持主动退出。
                String username = request.getHeaders().getFirst("username");
                String token = request.getHeaders().getFirst("token");
                Object userInfo;
                if (StringUtils.hasText(username) && StringUtils.hasText(token) && (userInfo = stringRedisTemplate.opsForHash().get("short-link:login:" + username, token)) != null) {
                    JSONObject userInfoJsonObject = JSON.parseObject(userInfo.toString());
                    // 鉴权通过后，网关把可信用户信息注入请求头，业务服务再通过过滤器写入 UserContext。
                    // realName 可能包含中文，所以这里先 URL 编码，避免请求头传输时出现字符问题。
                    // 下游服务信任 userId/realName 的前提是：这些请求头只能由网关注入。
                    // 生产环境需要保证外部流量不能绕过网关直连 admin/project。
                    ServerHttpRequest.Builder builder = exchange.getRequest().mutate().headers(httpHeaders -> {
                        httpHeaders.set("userId", userInfoJsonObject.getString("id"));
                        httpHeaders.set("realName", URLEncoder.encode(userInfoJsonObject.getString("realName"), StandardCharsets.UTF_8));
                    });
                    return chain.filter(exchange.mutate().request(builder.build()).build());
                }
                // 只要缺少 username/token，或者 Redis 查不到对应登录态，就统一返回 401。
                ServerHttpResponse response = exchange.getResponse();
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return response.writeWith(Mono.fromSupplier(() -> {
                    DataBufferFactory bufferFactory = response.bufferFactory();
                    GatewayErrorResult resultMessage = GatewayErrorResult.builder()
                            .status(HttpStatus.UNAUTHORIZED.value())
                            .message("Token validation error")
                            .build();
                    return bufferFactory.wrap(JSON.toJSONString(resultMessage).getBytes());
                }));
            }
            return chain.filter(exchange);
        };
    }

    /**
     * 判断当前请求是否属于网关认证白名单。
     *
     * <p>这里同时支持两类白名单：</p>
     * <ul>
     *     <li>配置文件中的路径前缀白名单，适合登录、公开查询等接口；</li>
     *     <li>代码硬编码的注册接口，因为注册本身发生在登录前。</li>
     * </ul>
     *
     * <p>生产系统更推荐把硬编码注册接口也下沉到配置文件中，便于环境间调整。</p>
     */
    private boolean isPathInWhiteList(String requestPath, String requestMethod, List<String> whitePathList) {
        // 配置白名单用于登录、检查用户名等公开接口；注册接口在这里额外硬编码放行。
        // startsWith 匹配比较宽松：配置 /api/foo 会同时放行 /api/foo/bar。
        // 学习时要注意这种写法的便利性和风险；权限接口一般更适合精确匹配或 AntPathMatcher。
        return (!CollectionUtils.isEmpty(whitePathList) && whitePathList.stream().anyMatch(requestPath::startsWith)) || (Objects.equals(requestPath, "/api/short-link/admin/v1/user") && Objects.equals(requestMethod, "POST"));
    }
}
