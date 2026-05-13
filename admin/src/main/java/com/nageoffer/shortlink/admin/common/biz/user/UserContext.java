

package com.nageoffer.shortlink.admin.common.biz.user;

import com.alibaba.ttl.TransmittableThreadLocal;

import java.util.Optional;

/**
 * 当前请求的用户上下文。
 *
 * <p>在业务系统里，经常需要在 Service 层知道“当前是谁在操作”。
 * 如果每个 Controller 方法都把 userId、username 一层层传给 Service，会让方法签名变得很臃肿。
 * 因此这里用 ThreadLocal 保存当前请求的用户身份快照，业务代码通过静态方法读取。</p>
 *
 * <p>这个类本身不负责认证。认证发生在 Gateway，用户信息通过请求头传到 admin 服务，
 * 再由 {@link UserTransmitFilter} 写入这里。</p>
 */
public final class UserContext {

    /**
     * <a href="https://github.com/alibaba/transmittable-thread-local" />
     *
     * UserContext 是当前请求的“用户身份快照”。业务代码通过静态方法读取当前用户，
     * 避免 Controller、Service、Mapper 之间反复传递 username/userId。
     * 这里使用 TransmittableThreadLocal，是为了在异步或线程池场景中也能传递上下文。
     */
    private static final ThreadLocal<UserInfoDTO> USER_THREAD_LOCAL = new TransmittableThreadLocal<>();

    /**
     * 设置当前请求用户。
     *
     * <p>通常只应该在过滤器入口处调用一次。业务方法中不要随意修改上下文，
     * 否则后续调用链看到的“当前用户”会变得不可信。</p>
     *
     * @param user 用户详情信息
     */
    public static void setUser(UserInfoDTO user) {
        USER_THREAD_LOCAL.set(user);
    }

    /**
     * 获取当前登录用户 ID。
     *
     * <p>如果当前请求没有经过用户上下文过滤器，或者是白名单匿名请求，返回 null。</p>
     *
     * @return 用户 ID
     */
    public static String getUserId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getUserId).orElse(null);
    }

    /**
     * 获取当前登录用户名。
     *
     * <p>项目里很多数据隔离逻辑以 username 为维度，例如用户只能管理自己的分组。</p>
     *
     * @return 用户名称
     */
    public static String getUsername() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getUsername).orElse(null);
    }

    /**
     * 获取当前登录用户真实姓名。
     *
     * <p>realName 由网关注入请求头时做过 URL 编码，若前端展示出现编码文本，需要在合适位置解码。</p>
     *
     * @return 用户真实姓名
     */
    public static String getRealName() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getRealName).orElse(null);
    }

    /**
     * 清理用户上下文。
     *
     * <p>Servlet 容器会复用工作线程。如果请求结束后不 remove，
     * 下一个请求可能读到上一个请求的用户信息，这是 ThreadLocal 最常见的坑。</p>
     */
    public static void removeUser() {
        USER_THREAD_LOCAL.remove();
    }
}
