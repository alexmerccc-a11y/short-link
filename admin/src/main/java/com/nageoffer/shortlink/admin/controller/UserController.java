

package com.nageoffer.shortlink.admin.controller;

import cn.hutool.core.bean.BeanUtil;
import com.nageoffer.shortlink.admin.common.convention.result.Result;
import com.nageoffer.shortlink.admin.common.convention.result.Results;
import com.nageoffer.shortlink.admin.dto.req.UserLoginReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserRegisterReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserUpdateReqDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserActualRespDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserLoginRespDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserRespDTO;
import com.nageoffer.shortlink.admin.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 用户管理 HTTP 接口。
 *
 * <p>Controller 层只做三件事：</p>
 * <ul>
 *     <li>声明 URL、HTTP 方法、请求参数绑定；</li>
 *     <li>调用 Service 完成业务；</li>
 *     <li>用统一返回体 {@link Results} 包装响应。</li>
 * </ul>
 *
 * <p>这个类不要承载复杂业务判断。比如用户名是否存在、登录态如何存储、注册并发怎么处理，
 * 都放在 {@link UserService} 和它的实现类中。这样 HTTP 接入层和业务规则层边界更清晰。</p>
 */
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 根据用户名查询脱敏后的用户信息。
     *
     * <p>返回的是 {@link UserRespDTO}，手机号等敏感字段会通过序列化规则做脱敏。
     * 适合普通前端页面展示。</p>
     */
    @GetMapping("/api/short-link/admin/v1/user/{username}")
    public Result<UserRespDTO> getUserByUsername(@PathVariable("username") String username) {
        return Results.success(userService.getUserByUsername(username));
    }

    /**
     * 根据用户名查询完整用户信息。
     *
     * <p>这是内部接口语义，通常给聚合服务或服务间调用使用。
     * 它把 Service 返回的用户对象转换成 {@link UserActualRespDTO}，避免复用前端展示用 DTO。</p>
     */
    @GetMapping("/api/short-link/admin/v1/actual/user/{username}")
    public Result<UserActualRespDTO> getActualUserByUsername(@PathVariable("username") String username) {
        return Results.success(BeanUtil.toBean(userService.getUserByUsername(username), UserActualRespDTO.class));
    }

    /**
     * 查询用户名是否存在。
     *
     * <p>这个接口用于注册页实时校验。底层通过布隆过滤器先判断，降低大量无效用户名请求打到数据库的压力。</p>
     */
    @GetMapping("/api/short-link/admin/v1/user/has-username")
    public Result<Boolean> hasUsername(@RequestParam("username") String username) {
        return Results.success(userService.hasUsername(username));
    }

    /**
     * 注册用户。
     *
     * <p>注册接口在网关白名单中，因为用户注册时还没有 token。
     * 真正的防重复注册、防并发写入、创建默认分组等逻辑在 Service 中完成。</p>
     */
    @PostMapping("/api/short-link/admin/v1/user")
    public Result<Void> register(@RequestBody UserRegisterReqDTO requestParam) {
        userService.register(requestParam);
        return Results.success();
    }

    /**
     * 修改当前登录用户资料。
     *
     * <p>Service 层会校验请求中的 username 是否等于当前登录上下文中的 username，
     * 防止用户 A 修改用户 B 的资料。</p>
     */
    @PutMapping("/api/short-link/admin/v1/user")
    public Result<Void> update(@RequestBody UserUpdateReqDTO requestParam) {
        userService.update(requestParam);
        return Results.success();
    }

    /**
     * 用户登录。
     *
     * <p>登录成功后返回的是 Redis Token。客户端后续访问受保护接口时，需要把 username 和 token
     * 放到请求头中，由网关统一校验。</p>
     */
    @PostMapping("/api/short-link/admin/v1/user/login")
    public Result<UserLoginRespDTO> login(@RequestBody UserLoginReqDTO requestParam) {
        return Results.success(userService.login(requestParam));
    }

    /**
     * 检查用户是否登录。
     *
     * <p>这是一个显式查询登录态的接口。网关本身也会做类似校验，只是网关校验失败会直接返回 401。</p>
     */
    @GetMapping("/api/short-link/admin/v1/user/check-login")
    public Result<Boolean> checkLogin(@RequestParam("username") String username, @RequestParam("token") String token) {
        return Results.success(userService.checkLogin(username, token));
    }

    /**
     * 用户退出登录。
     *
     * <p>退出登录会删除 Redis 中的登录态。因为当前 Redis key 按 username 组织，
     * 所以删除的是该用户的整份登录态，而不是单个 token。</p>
     */
    @DeleteMapping("/api/short-link/admin/v1/user/logout")
    public Result<Void> logout(@RequestParam("username") String username, @RequestParam("token") String token) {
        userService.logout(username, token);
        return Results.success();
    }
}
