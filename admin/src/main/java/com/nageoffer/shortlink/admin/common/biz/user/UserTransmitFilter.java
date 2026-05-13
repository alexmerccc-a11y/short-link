

package com.nageoffer.shortlink.admin.common.biz.user;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;

/**
 * 用户信息传输过滤器。
 *
 * <p>它位于 admin 服务内部，职责是把请求头中的用户信息转换成 {@link UserContext}。
 * 这和 Gateway 的认证过滤器是两层设计：</p>
 * <ul>
 *     <li>Gateway：校验 username + token 是否有效，并注入 userId/realName；</li>
 *     <li>admin 服务：读取这些请求头，放入 ThreadLocal，方便业务代码使用。</li>
 * </ul>
 *
 * <p>这种设计让业务 Service 不依赖 HTTP 对象，也不需要关心 token 校验细节。</p>
 */
@RequiredArgsConstructor
public class UserTransmitFilter implements Filter {

    /**
     * 每个请求进入 admin 服务时执行。
     *
     * <p>如果请求头里存在 username，就构造 UserInfoDTO 并写入 UserContext；
     * 请求结束后无论业务是否异常，都必须清理 ThreadLocal。</p>
     */
    @SneakyThrows
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain)
    {
        HttpServletRequest httpServletRequest = (HttpServletRequest) servletRequest;
        // username 来自前端请求头，userId/realName 通常由 Gateway 鉴权成功后注入。
        // 进入业务代码前把这些信息转成 UserContext，后续 Service 就不需要层层传递用户参数。
        String username = httpServletRequest.getHeader("username");
        if (StrUtil.isNotBlank(username)) {
            String userId = httpServletRequest.getHeader("userId");
            String realName = httpServletRequest.getHeader("realName");
            UserInfoDTO userInfoDTO = new UserInfoDTO(userId, username, realName);
            UserContext.setUser(userInfoDTO);
        }
        try {
            filterChain.doFilter(servletRequest, servletResponse);
        } finally {
            // ThreadLocal 必须在请求结束后清理，避免线程复用时串到下一个请求。
            UserContext.removeUser();
        }
    }
}
