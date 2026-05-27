# 短链接项目源码学习路线

> 这份文档按课程开发顺序组织，用来把“课程章节”映射到当前仓库中的源码位置。当前仓库是项目最终形态，有些章节属于历史演进或问题修复，源码中已经合并到最终实现里，不一定存在独立的类或单独的提交。

## 阅读建议

建议先按业务主线读：

1. 用户登录与用户上下文：理解系统如何识别当前用户。
2. 分组管理：理解 SaaS 场景下用户数据隔离。
3. 短链接创建与跳转：理解核心业务闭环。
4. 回收站：理解短链接生命周期。
5. 监控统计：理解访问数据采集、异步写入和查询聚合。
6. 网关与微服务：理解调用链路和鉴权边界。

常用源码入口：

- 后端根模块：`pom.xml`
- 管理服务：`admin/src/main/java/com/nageoffer/shortlink/admin`
- 短链服务：`project/src/main/java/com/nageoffer/shortlink/project`
- 网关服务：`gateway/src/main/java/com/nageoffer/shortlink/gateway`
- 聚合服务：`aggregation/src/main/java/com/nageoffer/shortlink/aggregation`
- 前端控制台：`console-vue/src`
- 数据库脚本：`resources/database/link.sql`
- 初始化数据：`resources/database/link-data.sql`

## 1. 快速开始

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：从零到一创建短链接项目 | Maven 父工程、统一版本管理、多模块聚合 | `pom.xml` |
| 第02节：从零到一创建短链接子模块项目 | 子模块划分：`admin`、`project`、`gateway`、`aggregation` | `admin/pom.xml`、`project/pom.xml`、`gateway/pom.xml`、`aggregation/pom.xml` |
| 第03节：整体项目包目录介绍 | Controller、Service、DAO、DTO、Common、Config 的分层方式 | `admin/src/main/java/.../admin`、`project/src/main/java/.../project` |
| 第04节：项目接口文档工具介绍 | 当前仓库未看到独立接口文档配置，接口以 Controller 注解为准 | `UserController`、`ShortLinkController`、`GroupController`、`ShortLinkStatsController` |

重点先看这些启动类：

- `ShortLinkAdminApplication`
- `ShortLinkApplication`
- `GatewayServiceApplication`
- `AggregationServiceApplication`

## 2. 用户管理

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：用户模块功能分析 | 用户注册、查询、修改、登录、退出的业务边界 | `UserController`、`UserService`、`UserServiceImpl` |
| 第02节：创建用户数据库表 | 用户表结构、用户名唯一索引、逻辑删除字段 | `resources/database/link.sql` 中 `t_user_0` 至 `t_user_15`、`UserDO` |
| 第03节：查询用户信息功能 | 根据用户名查询用户，并做不存在异常处理 | `UserController#getUserByUsername`、`UserServiceImpl#getUserByUsername`、`UserMapper` |
| 第04节：统一全局返回实体对象 | 统一响应结构和成功返回封装 | `Result`、`Results` |
| 第05节：业务全局异常码设计 | 错误码接口、基础错误码、用户错误码 | `IErrorCode`、`BaseErrorCode`、`UserErrorCodeEnum` |
| 第06节：业务全局异常拦截器 | 全局异常转统一响应 | `GlobalExceptionHandler`、`ClientException`、`ServiceException`、`RemoteException` |
| 第07节：用户敏感信息接口返回脱敏 | 手机号脱敏、实际用户信息 DTO 与普通用户 DTO 的区别 | `PhoneDesensitizationSerializer`、`UserRespDTO`、`UserActualRespDTO`、`UserController#getActualUserByUsername` |
| 第08节：检查用户名是否存在功能 | 注册前检查用户名是否可用 | `UserController#hasUsername`、`UserServiceImpl#hasUsername` |
| 第09节：如何防止检查用户名缓存穿透（理论篇） | 用布隆过滤器挡明显不存在的用户名 | `RBloomFilterConfiguration`、`userRegisterCachePenetrationBloomFilter` |
| 第10节：如何防止检查用户名缓存穿透（实战篇） | 检查用户名时走布隆过滤器，注册成功后写入布隆过滤器 | `UserServiceImpl#hasUsername`、`UserServiceImpl#register` |
| 第11节：用户如何实现海量请求注册功能 | 注册并发控制、分布式锁、唯一索引兜底 | `UserServiceImpl#register`、`RedisCacheConstant#LOCK_USER_REGISTER_KEY` |
| 第12节：海量用户如何分库分表（上） | ShardingSphere 分片配置、用户表按用户名分片 | `admin/src/main/resources/shardingsphere-config-dev.yaml` |
| 第13节：海量用户如何分库分表（下） | 用户分表测试和分片规则验证 | `UserTableShardingTest`、`t_user_0` 至 `t_user_15` |
| 第14节：用户敏感信息如何实现加密存储 | 手机号、邮箱 AES 加密配置 | `shardingsphere-config-dev.yaml` 中 `!ENCRYPT`、`UserDO` |
| 第15节：用户个人信息修改功能 | 只允许当前登录用户修改自己的信息 | `UserController#update`、`UserServiceImpl#update`、`UserContext` |
| 第16节：用户系统登录功能 | 用户名密码校验、Redis Token 登录态、30 分钟 TTL | `UserController#login`、`UserServiceImpl#login`、`UserLoginReqDTO`、`UserLoginRespDTO`、`RedisCacheConstant#USER_LOGIN_KEY` |
| 第17节：用户退出登录功能 | 校验 token 后删除 Redis 登录态 | `UserController#logout`、`UserServiceImpl#checkLogin`、`UserServiceImpl#logout` |

用户模块阅读主线：

```text
UserController
  -> UserService
  -> UserServiceImpl
  -> UserMapper / UserDO
  -> RedisCacheConstant / RBloomFilterConfiguration
```

## 3. 短链接分组

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：短链接分组模块功能分析 | 分组是用户维度下的短链接管理单元 | `GroupController`、`GroupService`、`GroupServiceImpl` |
| 第02节：创建短链接分组数据库表 | 分组表结构、`gid + username` 唯一索引 | `resources/database/link.sql` 中 `t_group_0` 至 `t_group_15`、`GroupDO` |
| 第03节：新增短链接分组功能 | 生成分组标识、创建分组、分布式锁 | `GroupController#saveGroup`、`GroupServiceImpl#saveGroup`、`RandomGenerator` |
| 第04节：查询短链接分组功能 | 查询当前用户分组列表，聚合分组短链数量 | `GroupController#listGroup`、`GroupServiceImpl#listGroup`、`ShortLinkActualRemoteService#listGroupShortLinkCount` |
| 第05节：拦截器封装用户上下文功能 | 从请求头读取用户信息并写入 ThreadLocal | `UserTransmitFilter`、`UserContext`、`UserInfoDTO`、`UserConfiguration` |
| 第06节：修改短链接分组功能 | 按当前用户和 gid 更新分组名称 | `GroupController#updateGroup`、`GroupServiceImpl#updateGroup` |
| 第07节：删除短链接分组功能 | 逻辑删除分组 | `GroupController#deleteGroup`、`GroupServiceImpl#deleteGroup` |
| 第08节：短链接分组排序功能 | 批量更新分组排序值 | `GroupController#sortGroup`、`GroupServiceImpl#sortGroup`、`ShortLinkGroupSortReqDTO` |

分组模块的关键是：业务代码不显式传用户 ID，而是通过 `UserContext.getUsername()` 获取当前用户。

## 4. 短链接管理

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：短链接模块功能分析 | 短链创建、查询、修改、跳转、缓存、统计 | `project` 模块的 `ShortLinkController`、`ShortLinkService`、`ShortLinkServiceImpl` |
| 第02节：短链接跳转原始链接原理 | 访问短码后查原始链接并 `sendRedirect` | `ShortLinkController#restoreUrl`、`ShortLinkServiceImpl#restoreUrl` |
| 第03节：创建短链接数据库表 | 短链主体表和跳转表 | `resources/database/link.sql` 中 `t_link_*`、`t_link_goto_*`、`ShortLinkDO`、`ShortLinkGotoDO` |
| 第04节：新增短链接（上） | 接口、请求 DTO、响应 DTO | `ShortLinkController#createShortLink`、`ShortLinkCreateReqDTO`、`ShortLinkCreateRespDTO` |
| 第05节：新增短链接（中） | 短码生成、默认域名、完整短链构造 | `ShortLinkServiceImpl#createShortLink`、`ShortLinkServiceImpl#generateSuffix`、`HashUtil` |
| 第06节：新增短链接（下） | 落库、缓存预写、布隆过滤器写入 | `ShortLinkServiceImpl#createShortLink`、`ShortLinkMapper`、`ShortLinkGotoMapper`、`RedisKeyConstant#GOTO_SHORT_LINK_KEY` |
| 第07节：短链接海量数据分片分表 | `t_link` 按 gid 分片，`t_link_goto` 按 full_short_url 分片 | `project/src/main/resources/shardingsphere-config-dev.yaml` |
| 第08节：拦截器封装用户上下文（补充篇） | 微服务调用后通过网关注入用户信息，业务服务依赖请求上下文 | `gateway` 的 `TokenValidateGatewayFilterFactory`、`admin` 的 `UserTransmitFilter` |
| 第09节：分页查询短链接列表 | 分页查询当前分组短链 | `ShortLinkController#pageShortLink`、`ShortLinkServiceImpl#pageShortLink`、`ShortLinkPageReqDTO`、`ShortLinkPageRespDTO` |
| 第10节：后管联调中台短链接接口 | Admin 通过 Feign 调用 Project | `admin` 的 `ShortLinkController`、`ShortLinkActualRemoteService` |
| 第11节：创建用户后默认添加短链接分组（上） | 注册用户后的默认分组业务 | `UserServiceImpl#register` |
| 第12节：创建用户后默认添加短链接分组（下） | 默认分组写入分组表 | `GroupServiceImpl#saveGroup(String username, String groupName)` |
| 第13节：短链接信息修改 | 更新短链属性、有效期、分组变更、缓存删除 | `ShortLinkController#updateShortLink`、`ShortLinkServiceImpl#updateShortLink` |
| 第14节：短链接跳转原始链接功能（上） | 跳转接口入口、完整短链拼接 | `ShortLinkController#restoreUrl`、`ShortLinkServiceImpl#restoreUrl` |
| 第15节：短链接跳转原始链接功能（下） | 缓存命中直接跳转，未命中查库 | `ShortLinkServiceImpl#restoreUrl`、`ShortLinkGotoMapper`、`ShortLinkMapper` |
| 第16节：短链接跳转原始链接功能（缓存击穿） | 缓存重建锁，避免热点短链同时查库 | `ShortLinkServiceImpl#restoreUrl`、`RedisKeyConstant#LOCK_GOTO_SHORT_LINK_KEY` |
| 第17节：短链接跳转原始链接功能（缓存穿透） | 布隆过滤器与空值缓存 | `RBloomFilterConfiguration`、`RedisKeyConstant#GOTO_IS_NULL_SHORT_LINK_KEY`、`ShortLinkServiceImpl#restoreUrl` |
| 第18节：短链接跳转原始链接功能（缓存预热） | 创建短链时预写 Redis 跳转缓存 | `ShortLinkServiceImpl#createShortLink`、`LinkUtil#getLinkCacheValidTime` |
| 第19节：短链接跳转原始链接功能（区分过期短链） | 根据有效期判断缓存时间和跳转有效性 | `VailDateTypeEnum`、`LinkUtil#getLinkCacheValidTime`、`ShortLinkServiceImpl#restoreUrl` |
| 第20节：短链接不存在跳转指定页面功能 | 不存在或失效短链跳转到 notfound 页面 | `ShortLinkNotfoundController`、`project/src/main/resources/templates/notfound.html` |
| 第21节：获取目标网站标题功能 | 使用 Jsoup 抓取目标页面 title | `UrlTitleController`、`UrlTitleService`、`UrlTitleServiceImpl` |
| 第22节：获取目标网站图标功能 | 抓取 favicon 并保存到短链信息 | `ShortLinkServiceImpl#getFavicon`、`ShortLinkDO#favicon` |

短链接核心阅读主线：

```text
ShortLinkController
  -> ShortLinkService
  -> ShortLinkServiceImpl
  -> ShortLinkMapper / ShortLinkGotoMapper
  -> RedisKeyConstant / RBloomFilterConfiguration / LinkUtil / HashUtil
```

## 5. 回收站管理

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：回收站模块功能分析 | 短链接逻辑删除、恢复、彻底移除 | `RecycleBinController`、`RecycleBinService`、`RecycleBinServiceImpl` |
| 第02节：短链接移至回收站功能 | 修改短链删除状态，进入回收站 | `admin` 的 `RecycleBinController#saveRecycleBin`、`project` 的 `RecycleBinServiceImpl#saveRecycleBin` |
| 第03节：回收站分页查询功能（上） | Admin 接收请求并补充分组列表 | `admin` 的 `RecycleBinController#pageRecycleBinShortLink`、`RecycleBinServiceImpl#pageRecycleBinShortLink` |
| 第04节：回收站分页查询功能（下） | Project 实际分页查询回收站数据 | `project` 的 `RecycleBinController#pageRecycleBinShortLink`、`RecycleBinServiceImpl#pageShortLink` |
| 第05节：回收站恢复短链接功能 | 恢复删除标记并恢复可访问状态 | `RecycleBinController#recoverRecycleBin`、`RecycleBinServiceImpl#recoverRecycleBin` |
| 第06节：回收站移除短链接功能 | 从回收站移除短链 | `RecycleBinController#removeRecycleBin`、`RecycleBinServiceImpl#removeRecycleBin` |

回收站建议同时看 Admin 和 Project 两套 Controller：Admin 是后管入口，Project 是实际数据服务。

## 6. 短链接监控

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：短链接统计模块功能分析 | 访问统计采集、异步保存、聚合查询 | `ShortLinkStatsController`、`ShortLinkStatsService`、`ShortLinkStatsServiceImpl` |
| 第02节：短链接统计模块数据库表设计 | 访问日志、基础统计、维度统计表 | `resources/database/link.sql` 中 `t_link_access_logs`、`t_link_access_stats`、`t_link_browser_stats`、`t_link_os_stats`、`t_link_device_stats`、`t_link_network_stats`、`t_link_locale_stats`、`t_link_stats_today_*` |
| 第03节：如何统计短链接PV访问 | 每次访问累计 PV | `ShortLinkServiceImpl#shortLinkStats`、`ShortLinkStatsRecordDTO`、`ShortLinkStatsSaveConsumer` |
| 第04节：如何统计短链接UV访问 | Cookie / 用户标识判断独立访客 | `ShortLinkServiceImpl#buildLinkStatsRecordAndSetUser`、`RedisKeyConstant#SHORT_LINK_STATS_UV_KEY` |
| 第05节：如何统计短链接IP访问 | 记录独立 IP 和访问 IP | `ShortLinkServiceImpl#buildLinkStatsRecordAndSetUser`、`RedisKeyConstant#SHORT_LINK_STATS_UIP_KEY` |
| 第06节：如何统计短链接地区访问 | 根据 IP 解析地区并写入地域统计 | `LinkLocaleStatsDO`、`LinkLocaleStatsMapper`、`ShortLinkStatsSaveConsumer` |
| 第07节：如何统计短链接操作系统访问 | User-Agent 解析 OS 维度 | `LinkOsStatsDO`、`LinkOsStatsMapper`、`ShortLinkStatsRespDTO#osStats` |
| 第08节：如何统计短链接浏览器访问 | User-Agent 解析浏览器维度 | `LinkBrowserStatsDO`、`LinkBrowserStatsMapper`、`ShortLinkStatsRespDTO#browserStats` |
| 第09节：如何统计短链接高频IP访问 | Top IP 聚合查询 | `LinkAccessLogsMapper`、`ShortLinkStatsTopIpRespDTO`、`ShortLinkStatsServiceImpl#oneShortLinkStats` |
| 第10节：如何统计短链接访客类型访问 | 新老访客统计 | `ShortLinkStatsUvRespDTO`、`LinkAccessLogsMapper#findUvTypeCntByShortLink`、`ShortLinkStatsServiceImpl` |
| 第11节：如何统计短链接访问设备访问 | 设备类型统计 | `LinkDeviceStatsDO`、`LinkDeviceStatsMapper`、`ShortLinkStatsDeviceRespDTO` |
| 第12节：如何统计短链接访问网络访问 | 网络类型统计 | `LinkNetworkStatsDO`、`LinkNetworkStatsMapper`、`ShortLinkStatsNetworkRespDTO` |
| 第13节：如何开发访问单个短链接监控统计功能 | 单短链统计聚合接口 | `ShortLinkStatsController#oneShortLinkStats`、`ShortLinkStatsServiceImpl#oneShortLinkStats` |
| 第14节：如何记录短链接访问日志 | 每次访问写入日志表 | `LinkAccessLogsDO`、`LinkAccessLogsMapper`、`ShortLinkStatsSaveConsumer` |
| 第15节：分页查询短链接访问日志 | 单短链访问日志分页 | `ShortLinkStatsController#shortLinkStatsAccessRecord`、`ShortLinkStatsServiceImpl#shortLinkStatsAccessRecord` |
| 第16节：分页查询短链接今日以及历史访问信息设计 | 今日统计表与历史统计表组合 | `LinkStatsTodayDO`、`LinkStatsTodayServiceImpl`、`ShortLinkPageRespDTO` |
| 第17节：如何统计短链接汇总访问数据 | 聚合 PV、UV、UIP 和维度统计 | `ShortLinkStatsRespDTO`、`ShortLinkStatsServiceImpl` |
| 第18节：如何统计短链接监控之今日数据访问 | 今日统计数据保存和查询 | `LinkStatsTodayService`、`LinkStatsTodayServiceImpl`、`LinkStatsTodayMapper` |
| 第19节：分页查询短链接监控数据排序功能 | 列表排序依赖分页查询参数 | `ShortLinkPageReqDTO#orderTag`、`ShortLinkServiceImpl#pageShortLink` |
| 第20节：如何统计短链接监控之指定时间内PV、UV、UIP数据 | 指定时间范围聚合查询 | `ShortLinkStatsReqDTO`、`ShortLinkStatsServiceImpl#oneShortLinkStats`、`LinkMapper.xml` |
| 第21节：如何统计分组短链接监控数据 | 按 gid 聚合统计 | `ShortLinkStatsController#groupShortLinkStats`、`ShortLinkStatsServiceImpl#groupShortLinkStats` |
| 第22节：分页查询分组短链接访问日志 | 分组访问日志分页 | `ShortLinkStatsController#groupShortLinkStatsAccessRecord`、`ShortLinkStatsServiceImpl#groupShortLinkStatsAccessRecord` |

统计模块阅读主线：

```text
ShortLinkServiceImpl#restoreUrl
  -> ShortLinkServiceImpl#buildLinkStatsRecordAndSetUser
  -> ShortLinkServiceImpl#shortLinkStats
  -> ShortLinkStatsSaveProducer
  -> ShortLinkStatsSaveConsumer
  -> ShortLinkStatsServiceImpl
```

## 7. 功能扩展

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：短链接创建时指定默认域名 | 默认短链域名从配置读取 | `project/src/main/resources/application.yaml` 中 `short-link.domain.default`、`ShortLinkServiceImpl#createShortLinkDefaultDomain` |
| 第02节：如何通过接口批量创建短链接 | 批量创建 DTO、循环创建、Excel 工具 | `ShortLinkController#batchCreateShortLink`、`ShortLinkServiceImpl#batchCreateShortLink`、`ShortLinkBatchCreateReqDTO`、`ShortLinkBatchCreateRespDTO`、`EasyExcelWebUtil` |
| 第03节：修复短链接跳转空指针问题 | 跳转链路中对缓存和数据库空值做保护 | `ShortLinkServiceImpl#restoreUrl` |
| 第04节：修复短链接修改有限期后无法跳转问题 | 修改有效期后删除旧缓存并重建缓存 | `ShortLinkServiceImpl#updateShortLink`、`RedisKeyConstant#GOTO_SHORT_LINK_KEY` |
| 第05节：短链接变更分组记录功能 | 分组变更时处理旧分组和新分组数据一致性 | `ShortLinkServiceImpl#updateShortLink`、`RedisKeyConstant#LOCK_GID_UPDATE_KEY` |
| 第06节：短链接创建和修改验证跳转链接白名单 | 只允许配置中的目标域名 | `GotoDomainWhiteListConfiguration`、`ShortLinkServiceImpl#verificationWhitelist`、`application.yaml` 中 `short-link.goto-domain.white-list` |
| 第07节：变更用户已登录状态下异常行为 | 登录态复用、退出登录和重复登录行为 | `UserServiceImpl#login`、`UserServiceImpl#logout` |
| 第08节：用户创建分组限制最大数量 | 分组上限配置和创建前校验 | `GroupServiceImpl#saveGroup`、`admin/src/main/resources/application.yaml` 中 `short-link.group.max-num` |
| 第09节：短链接验证布隆过滤器域名冲突 | 布隆过滤器使用完整短链 URL，避免不同域名短码冲突 | `ShortLinkServiceImpl#generateSuffix`、`RBloomFilterConfiguration` |
| 第10节：公网环境部署系统如何做流量风控（上） | 用户维度限流配置 | `UserFlowRiskControlConfiguration`、`admin/src/main/resources/application.yaml` 中 `short-link.flow-limit` |
| 第11节：公网环境部署系统如何做流量风控（下） | Filter 执行限流脚本并拦截过量请求 | `UserFlowRiskControlFilter`、`admin/src/main/resources/lua/user_flow_risk_control.lua`、`UserConfiguration` |
| 第12节：消息队列重构短链接监控功能 | 统计从同步保存重构为消息队列异步保存 | `ShortLinkStatsSaveProducer`、`ShortLinkStatsSaveConsumer`、`ShortLinkServiceImpl#shortLinkStats` |
| 第13节：消息队列重复消费问题如何解决（上） | 消息消费幂等设计 | `MessageQueueIdempotentHandler` |
| 第14节：消息队列重复消费问题如何解决（下） | Consumer 中围绕幂等状态处理重复消息 | `ShortLinkStatsSaveConsumer`、`DelayShortLinkStatsConsumer` |
| 第15节：短链接Redis缓存命名重构 | Redis Key 统一集中管理 | `RedisKeyConstant` |
| 第16节：短链接生成重复为什么要再查询数据库？ | 布隆过滤器有误判，唯一索引和数据库查询做最终兜底 | `ShortLinkServiceImpl#generateSuffix`、`ShortLinkServiceImpl#generateSuffixByLock`、`ShortLinkMapper`、`t_link_*` 唯一索引 |

扩展章节重点看“为什么这么做”：缓存防护、并发控制、消息幂等、白名单和限流都是项目可讲性最强的部分。

## 8. 微服务改造

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：如何改造为微服务架构？ | 从单应用拆成 admin、project、gateway、aggregation | 根 `pom.xml`、各子模块 `pom.xml` |
| 第02节：如何将项目改造为微服务调用（上） | Admin 不直接操作短链表，而是通过 Feign 调 Project | `ShortLinkActualRemoteService`、`admin` 的 `ShortLinkController` |
| 第03节：如何将项目改造为微服务调用（下） | Feign DTO 与 Project DTO 对齐 | `admin/remote/dto`、`project/dto` |
| 第04节：引入网关架构SpringCloud-Gateway（上） | 网关模块、路由依赖、服务发现 | `gateway/pom.xml`、`GatewayServiceApplication` |
| 第05节：引入网关架构SpringCloud-Gateway（下） | 路由配置和 token 校验过滤器 | `gateway/src/main/resources/application-dev.yaml`、`TokenValidateGatewayFilterFactory` |
| 第06节：开发短链接聚合服务（上） | 聚合服务依赖 admin 和 project | `aggregation/pom.xml`、`AggregationServiceApplication` |
| 第07节：开发短链接聚合服务（下） | 聚合模式下 Feign 通过本机 URL 调用 | `aggregation/src/main/resources/application.yaml`、`ShortLinkActualRemoteService` 的 `url = ${aggregation.remote-url:}` |
| 第08节：线上环境部署短链接服务（聚合服务） | 聚合服务端口、数据库、Redis、RocketMQ 配置 | `aggregation/src/main/resources/application.yaml` |
| 第09节：如何通过域名访问线上服务 | 网关路由、默认短链域名配置、前端代理 | `gateway/src/main/resources/application-aggregation.yaml`、`project/application.yaml`、`console-vue/vite.config.js` |

网关鉴权主线：

```text
console-vue axios 请求头
  -> TokenValidateGatewayFilterFactory
  -> Redis short-link:login:{username}
  -> 注入 userId / realName
  -> Admin / Project / Aggregation
```

## 9. 性能优化 & 问题修复

| 章节 | 学习重点 | 源码入口 |
| --- | --- | --- |
| 第01节：布隆过滤器比分布式锁性能高多少倍？ | 短链存在性优先用布隆过滤器判断，减少锁竞争和 DB 查询 | `RBloomFilterConfiguration`、`ShortLinkServiceImpl#restoreUrl`、`ShortLinkServiceImpl#generateSuffix` |
| 第02节：注册用户异常信息返回错误 | 注册异常、唯一索引冲突、统一异常返回 | `UserServiceImpl#register`、`GlobalExceptionHandler`、`UserErrorCodeEnum` |
| 第03节：重构读写锁&延迟队列功能 | 分组变更使用读写锁，延迟统计相关类仍可作为历史线索 | `ShortLinkServiceImpl#updateShortLink`、`DelayShortLinkStatsProducer`、`DelayShortLinkStatsConsumer` |
| 第04节：修复幂等&Redis-Stream消息队列线上消费停止问题 | 最终版已经转向 RocketMQ，但仍保留 Redis Stream 初始化类 | `ShortLinkStatsStreamInitializeTask`、`MessageQueueIdempotentHandler` |
| 第05节：Redis-Stream消息队列重构为RocketMQ | 当前最终版统计写入使用 RocketMQ | `project/src/main/resources/application.yaml` 中 `rocketmq`、`ShortLinkStatsSaveProducer`、`ShortLinkStatsSaveConsumer` |
| 第06节：重构短链接分组监控以及其他优化 | 分组维度统计接口和查询实现 | `ShortLinkStatsServiceImpl#groupShortLinkStats`、`ShortLinkStatsServiceImpl#groupShortLinkStatsAccessRecord` |
| 第07节：监控保存Gid错误&短链唯一 | 统计记录中 gid 传递、短链唯一索引兜底 | `ShortLinkServiceImpl#shortLinkStats`、`ShortLinkStatsRecordDTO`、`t_link_*` 唯一索引 |
| 第08节：优化大量空缓存查询数据库&修复后管限流逻辑 | 空值缓存、限流 Filter | `RedisKeyConstant#GOTO_IS_NULL_SHORT_LINK_KEY`、`ShortLinkServiceImpl#restoreUrl`、`UserFlowRiskControlFilter` |
| 第09节：修复用户访问短链接监控数据横向越权问题 | 管理端通过当前用户分组限制统计查询边界 | `admin` 的 `GroupServiceImpl#listGroup`、`RecycleBinServiceImpl#pageRecycleBinShortLink`、`ShortLinkStatsController` |
| 第10节：优化监控跨时间异常以及消息幂等方法命名 | 指定时间范围查询、日期范围补零、幂等类命名 | `ShortLinkStatsServiceImpl`、`MessageQueueIdempotentHandler` |
| 第11节：Redis-Stream消息队列问题答疑 | 对照最终 RocketMQ 实现理解为什么替换 | `ShortLinkStatsStreamInitializeTask`、`ShortLinkStatsSaveProducer`、`ShortLinkStatsSaveConsumer` |

## 前端对应关系

虽然课程主体是后端，但前端能帮助你验证接口链路：

| 功能 | 前端入口 | 后端接口 |
| --- | --- | --- |
| 登录 / 注册 | `console-vue/src/views/login/LoginIndex.vue`、`api/modules/user.js` | `UserController` |
| 我的空间 / 短链列表 | `console-vue/src/views/mySpace/MySpaceIndex.vue`、`api/modules/smallLinkPage.js` | `admin` 的 `ShortLinkController` |
| 创建短链 | `components/createLink/CreateLink.vue`、`CreateLinks.vue` | `ShortLinkController#createShortLink`、`#batchCreateShortLink` |
| 编辑短链 | `components/editLink/EditLink.vue` | `ShortLinkController#updateShortLink` |
| 二维码 | `components/qrCode/QRCode.vue` | 使用短链地址生成二维码 |
| 分组 | `api/modules/group.js` | `GroupController` |
| 回收站 | `views/recycleBin/RecycleBinIndex.vue` | `RecycleBinController` |
| 统计图表 | `components/chartsInfo/*` | `ShortLinkStatsController` |
| 个人中心 | `views/mine/MineIndex.vue` | `UserController#getActualUserByUsername`、`#update` |

## 推荐源码阅读顺序

如果不完全跟课程走，可以用下面的源码顺序：

1. `pom.xml` 和四个子模块 `pom.xml`
2. `resources/database/link.sql`
3. `UserController` -> `UserServiceImpl`
4. `TokenValidateGatewayFilterFactory` -> `UserTransmitFilter` -> `UserContext`
5. `GroupController` -> `GroupServiceImpl`
6. `ShortLinkController` -> `ShortLinkServiceImpl#createShortLink`
7. `ShortLinkServiceImpl#restoreUrl`
8. `RecycleBinController` -> `RecycleBinServiceImpl`
9. `ShortLinkServiceImpl#shortLinkStats`
10. `ShortLinkStatsSaveProducer` -> `ShortLinkStatsSaveConsumer`
11. `ShortLinkStatsServiceImpl`
12. `gateway` 和 `aggregation` 的配置文件

## 学习时重点追问的问题

- 为什么登录态放 Redis，而不是纯 JWT？
- 为什么创建短链后要预写缓存和布隆过滤器？
- 为什么短链不存在要写空值缓存？
- 为什么布隆过滤器之后仍然需要数据库唯一索引兜底？
- 为什么访问统计要异步写入消息队列？
- 为什么 Admin 不直接操作短链表，而是通过 Feign 调 Project？
- Gateway 注入用户信息后，业务服务如何保证不能被绕过网关直接调用？
- 分库分表后，哪些查询必须带分片键？哪些查询会变得昂贵？
- 统计表的唯一索引如何支持幂等累加？

