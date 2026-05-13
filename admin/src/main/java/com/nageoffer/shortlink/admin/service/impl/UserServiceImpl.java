

package com.nageoffer.shortlink.admin.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.UUID;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nageoffer.shortlink.admin.common.biz.user.UserContext;
import com.nageoffer.shortlink.admin.common.convention.exception.ClientException;
import com.nageoffer.shortlink.admin.common.convention.exception.ServiceException;
import com.nageoffer.shortlink.admin.common.enums.UserErrorCodeEnum;
import com.nageoffer.shortlink.admin.dao.entity.UserDO;
import com.nageoffer.shortlink.admin.dao.mapper.UserMapper;
import com.nageoffer.shortlink.admin.dto.req.UserLoginReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserRegisterReqDTO;
import com.nageoffer.shortlink.admin.dto.req.UserUpdateReqDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserLoginRespDTO;
import com.nageoffer.shortlink.admin.dto.resp.UserRespDTO;
import com.nageoffer.shortlink.admin.service.GroupService;
import com.nageoffer.shortlink.admin.service.UserService;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static com.nageoffer.shortlink.admin.common.constant.RedisCacheConstant.LOCK_USER_REGISTER_KEY;
import static com.nageoffer.shortlink.admin.common.constant.RedisCacheConstant.USER_LOGIN_KEY;
import static com.nageoffer.shortlink.admin.common.enums.UserErrorCodeEnum.USER_EXIST;
import static com.nageoffer.shortlink.admin.common.enums.UserErrorCodeEnum.USER_NAME_EXIST;
import static com.nageoffer.shortlink.admin.common.enums.UserErrorCodeEnum.USER_SAVE_ERROR;

/**
 * 用户领域服务实现。
 *
 * <p>这个类是学习项目用户模块时最值得精读的地方，因为它把几类典型后端设计问题放在一起：</p>
 * <ul>
 *     <li>读写数据库：通过 MyBatis-Plus 的 BaseMapper 完成用户表操作；</li>
 *     <li>缓存穿透：用 Redisson BloomFilter 过滤明显不存在的用户名；</li>
 *     <li>并发注册：用 Redisson 分布式锁 + 数据库唯一索引兜底；</li>
 *     <li>登录状态：用 Redis Hash 保存 token 与用户信息；</li>
 *     <li>模块联动：注册成功后调用 GroupService 创建默认分组。</li>
 * </ul>
 *
 * <p>从系统设计角度看，这里不是简单 CRUD，而是在用户生命周期里把缓存、并发、会话、
 * 默认资源初始化这些工程问题串了起来。</p>
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, UserDO> implements UserService {

    /*
     * 用户模块的几个关键协作对象：
     * 1. BloomFilter：判断用户名是否“可能存在”，降低无效用户名反复查库的压力。
     * 2. Redisson：在注册、分组创建等并发场景里做分布式锁。
     * 3. Redis：保存用户登录态，本项目使用的是 Redis Token，而不是 JWT。
     * 4. GroupService：用户注册成功后会自动创建默认分组，这是用户和短链分组模块的衔接点。
     */
    private final RBloomFilter<String> userRegisterCachePenetrationBloomFilter;
    private final RedissonClient redissonClient;
    private final StringRedisTemplate stringRedisTemplate;
    private final GroupService groupService;

    @Override
    public UserRespDTO getUserByUsername(String username) {
        // 查询用户资料直接走数据库：用户信息属于强一致性要求较高的数据，修改后应立即可见。
        LambdaQueryWrapper<UserDO> queryWrapper = Wrappers.lambdaQuery(UserDO.class)
                .eq(UserDO::getUsername, username);
        UserDO userDO = baseMapper.selectOne(queryWrapper);
        if (userDO == null) {
            throw new ServiceException(UserErrorCodeEnum.USER_NULL);
        }
        UserRespDTO result = new UserRespDTO();
        BeanUtils.copyProperties(userDO, result);
        return result;
    }

    @Override
    public Boolean hasUsername(String username) {
        // 布隆过滤器返回 true 表示“可能存在”，返回 false 表示“一定不存在”。
        // 所以这里取反：true 代表该用户名可注册，false 代表用户名大概率已存在。
        return !userRegisterCachePenetrationBloomFilter.contains(username);
    }

    @Override
    public void register(UserRegisterReqDTO requestParam) {
        // 第一层快速判断：布隆过滤器说“可能存在”时，直接拒绝注册，减少数据库压力。
        if (!hasUsername(requestParam.getUsername())) {
            throw new ClientException(USER_NAME_EXIST);
        }
        // 注册是高并发入口：同一用户名必须串行处理，避免多个请求同时插入。
        // 数据库唯一索引仍然保留，用于兜底处理锁失效、误判或并发边界问题。
        RLock lock = redissonClient.getLock(LOCK_USER_REGISTER_KEY + requestParam.getUsername());
        if (!lock.tryLock()) {
            throw new ClientException(USER_NAME_EXIST);
        }
        try {
            // BeanUtil 把请求 DTO 转成数据库 DO。这里依赖字段同名映射，适合简单对象转换。
            int inserted = baseMapper.insert(BeanUtil.toBean(requestParam, UserDO.class));
            if (inserted < 1) {
                throw new ClientException(USER_SAVE_ERROR);
            }
            // 注册成功后再写入布隆过滤器。布隆过滤器不能删除，所以只适合“已注册用户名”这种单向增长场景。
            userRegisterCachePenetrationBloomFilter.add(requestParam.getUsername());
            // SaaS 短链系统中，短链必须挂在某个分组下；新用户注册后先创建默认分组。
            groupService.saveGroup(requestParam.getUsername(), "默认分组");
        } catch (DuplicateKeyException ex) {
            throw new ClientException(USER_EXIST);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void update(UserUpdateReqDTO requestParam) {
        // 横向越权防护：只能修改自己的用户信息，不能在请求体里换个 username 修改别人资料。
        if (!Objects.equals(requestParam.getUsername(), UserContext.getUsername())) {
            throw new ClientException("当前登录用户修改请求异常");
        }
        LambdaUpdateWrapper<UserDO> updateWrapper = Wrappers.lambdaUpdate(UserDO.class)
                .eq(UserDO::getUsername, requestParam.getUsername());
        baseMapper.update(BeanUtil.toBean(requestParam, UserDO.class), updateWrapper);
    }

    @Override
    public UserLoginRespDTO login(UserLoginReqDTO requestParam) {
        // 登录必须先验证本次提交的用户名和密码。
        // 不能先查登录态缓存后直接返回 token，否则只要某个 username 已登录，错误密码也可能复用旧 token。
        LambdaQueryWrapper<UserDO> queryWrapper = Wrappers.lambdaQuery(UserDO.class)
                .eq(UserDO::getUsername, requestParam.getUsername())
                .eq(UserDO::getPassword, requestParam.getPassword())
                .eq(UserDO::getDelFlag, 0);
        UserDO userDO = baseMapper.selectOne(queryWrapper);
        if (userDO == null) {
            throw new ClientException("用户不存在");
        }
        // 登录态缓存结构：
        // Redis Hash key = short-link:login:{username}
        // Hash field    = token
        // Hash value    = 用户信息 JSON
        // 这里查询该用户是否已有可复用登录态。注意：这是“认证通过之后”的登录态复用。
        Map<Object, Object> hasLoginMap = stringRedisTemplate.opsForHash().entries(USER_LOGIN_KEY + requestParam.getUsername());
        if (CollUtil.isNotEmpty(hasLoginMap)) {
            // 重复登录时复用旧 token，并刷新登录态过期时间。
            stringRedisTemplate.expire(USER_LOGIN_KEY + requestParam.getUsername(), 30L, TimeUnit.MINUTES);
            String token = hasLoginMap.keySet().stream()
                    .findFirst()
                    .map(Object::toString)
                    .orElseThrow(() -> new ClientException("用户登录错误"));
            return new UserLoginRespDTO(token);
        }
        /**
         * Hash
         * Key：login_用户名
         * Value：
         *  Key：token标识
         *  Val：JSON 字符串（用户信息）
         */
        // 首次登录生成随机 token。token 本身不携带用户信息，真正的会话数据保存在 Redis。
        String uuid = UUID.randomUUID().toString();
        stringRedisTemplate.opsForHash().put(USER_LOGIN_KEY + requestParam.getUsername(), uuid, JSON.toJSONString(userDO));
        stringRedisTemplate.expire(USER_LOGIN_KEY + requestParam.getUsername(), 30L, TimeUnit.MINUTES);
        return new UserLoginRespDTO(uuid);
    }

    @Override
    public Boolean checkLogin(String username, String token) {
        // 该方法是登录态判断的最小单元；网关过滤器中也实现了同样的 Redis 查询逻辑。
        return stringRedisTemplate.opsForHash().get(USER_LOGIN_KEY + username, token) != null;
    }

    @Override
    public void logout(String username, String token) {
        if (checkLogin(username, token)) {
            // 当前实现按 username 删除整个登录态 key，因此会让该用户所有 token 同时失效。
            // 如果未来要支持多端独立退出，应把 Redis key 设计成 short-link:token:{token}。
            stringRedisTemplate.delete(USER_LOGIN_KEY + username);
            return;
        }
        throw new ClientException("用户Token不存在或用户未登录");
    }
}
