

package com.nageoffer.shortlink.admin.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.nageoffer.shortlink.admin.dao.entity.UserDO;
import com.nageoffer.shortlink.admin.dto.req.UserLoginReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserRegisterReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserUpdateReqDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserLoginRespDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserRespDTO;

/**
 * 用户领域服务接口。
 *
 * <p>接口层描述“用户模块对外提供什么能力”，实现层再关心“怎么做”。
 * 这里继承 MyBatis-Plus 的 {@link IService}，因此默认拥有基础 CRUD 能力；
 * 下面声明的方法则是本项目自己的业务动作。</p>
 */
public interface UserService extends IService<UserDO> {

    /**
     * 根据用户名查询用户信息。
     *
     * <p>这是用户模块最基础的读接口。Controller 可以把它包装成脱敏响应，
     * 其他服务也可以通过 Feign 或聚合模块复用这份用户数据。</p>
     *
     * @param username 用户名
     * @return 用户返回实体
     */
    UserRespDTO getUserByUsername(String username);

    /**
     * 查询用户名是否可用。
     *
     * <p>注意返回值语义是“用户名是否可注册”，不是“数据库中是否存在”。
     * 当前实现用布隆过滤器快速判断：返回 true 表示可以尝试注册，返回 false 表示大概率已存在。</p>
     *
     * @param username 用户名
     * @return 用户名存在返回 True，不存在返回 False
     */
    Boolean hasUsername(String username);

    /**
     * 注册用户。
     *
     * <p>注册流程包含：用户名可用性校验、分布式锁防并发、写用户表、更新布隆过滤器、
     * 创建默认短链接分组。</p>
     *
     * @param requestParam 注册用户请求参数
     */
    void register(UserRegisterReqDTO requestParam);

    /**
     * 根据用户名修改用户。
     *
     * <p>实现层会结合 {@code UserContext} 校验当前登录用户，防止横向越权。</p>
     *
     * @param requestParam 修改用户请求参数
     */
    void update(UserUpdateReqDTO requestParam);

    /**
     * 用户登录。
     *
     * <p>认证成功后创建或复用 Redis 登录态，并返回 token 给客户端。</p>
     *
     * @param requestParam 用户登录请求参数
     * @return 用户登录返回参数 Token
     */
    UserLoginRespDTO login(UserLoginReqDTO requestParam);

    /**
     * 检查用户是否登录。
     *
     * <p>核心判断就是 Redis 中是否存在 short-link:login:{username} 这个 Hash，
     * 并且 Hash field 中存在传入 token。</p>
     *
     * @param username 用户名
     * @param token    用户登录 Token
     * @return 用户是否登录标识
     */
    Boolean checkLogin(String username, String token);

    /**
     * 退出登录。
     *
     * <p>当前实现是删除 username 维度的登录态 key。这个设计简单，但不支持多端 token 独立退出。</p>
     *
     * @param username 用户名
     * @param token    用户登录 Token
     */
    void logout(String username, String token);
}
