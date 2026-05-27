# SaaS 短链接系统项目说明

## 1. 项目概述

本项目是一个 SaaS 短链接系统，提供用户注册登录、短链接创建、短链接跳转、分组管理、回收站、访问统计和前端控制台等能力。

项目采用前后端分离和 Spring Cloud 微服务架构。后端使用 Maven 多模块组织，核心服务包括网关服务、后台管理服务、短链接业务服务和聚合部署服务；前端使用 Vue 3 + Vite + Element Plus 实现控制台页面。

## 2. 技术栈

### 后端

- JDK 17
- Spring Boot 3.0.7
- Spring Cloud 2022.0.3
- Spring Cloud Alibaba Nacos
- Spring Cloud Gateway
- OpenFeign
- MyBatis-Plus
- ShardingSphere-JDBC
- MySQL
- Redis / Redisson
- RocketMQ
- Sentinel
- Fastjson2
- Hutool
- EasyExcel
- Jsoup
- Thymeleaf

### 前端

- Vue 3
- Vite
- Vue Router
- Vuex
- Axios
- Element Plus
- ECharts
- QRCode
- SortableJS
- Three.js / Vanta

## 3. 项目架构

### 3.1 整体架构

```mermaid
flowchart LR
    Browser["浏览器 / Vue 控制台"] --> Gateway["short-link-gateway<br/>端口 8000"]
    Gateway --> Admin["short-link-admin<br/>端口 8002"]
    Gateway --> Project["short-link-project<br/>端口 8001"]
    Gateway --> Aggregation["short-link-aggregation<br/>端口 8003"]

    Admin --> Redis["Redis"]
    Project --> Redis
    Gateway --> Redis

    Admin --> MySQL["MySQL / ShardingSphere"]
    Project --> MySQL
    Aggregation --> MySQL

    Project --> RocketMQ["RocketMQ"]
    RocketMQ --> Project

    Admin --> Nacos["Nacos 注册中心"]
    Project --> Nacos
    Gateway --> Nacos
    Aggregation --> Nacos
```

系统有两种运行形态：

- 微服务模式：`gateway` 分别路由到 `admin` 和 `project`。
- 聚合模式：`gateway` 路由到 `aggregation`，`aggregation` 同时依赖 `admin` 和 `project` 模块，适合本地或简化部署。

当前 `gateway/src/main/resources/application.yaml` 默认启用 `aggregation` profile。

### 3.2 请求链路

管理端请求链路：

```text
Vue 控制台
  -> Gateway TokenValidate 过滤器
  -> Admin 或 Aggregation
  -> User / Group / ShortLink / Stats 等接口
```

短链接跳转链路：

```text
用户访问 /{short-uri}
  -> Gateway
  -> Project.restoreUrl
  -> Redis 查询原始链接
  -> 未命中时查 MySQL
  -> 记录访问统计
  -> 302 跳转原始链接
```

统计写入链路：

```text
短链接访问
  -> 构建访问统计记录
  -> RocketMQ 异步投递
  -> Consumer 消费并落库
  -> 统计接口聚合查询 PV / UV / UIP / 浏览器 / 设备 / 地域等数据
```

## 4. 项目模块

### 4.1 根模块 `shortlink-all`

路径：`pom.xml`

根 Maven 聚合模块，定义统一版本和依赖管理。

包含子模块：

- `admin`
- `project`
- `gateway`
- `aggregation`

### 4.2 `admin` 后台管理服务

路径：`admin`

职责：

- 用户注册、登录、退出、用户信息维护
- 用户分组管理
- 管理端短链接创建、修改、分页查询
- 管理端回收站操作
- 管理端统计查询
- 通过 OpenFeign 调用 `project` 的实际短链接业务接口

主要包结构：

```text
admin
  common       通用结果、异常、上下文、过滤器、Redis 常量
  config       数据库、布隆过滤器、用户过滤器、风控配置
  controller   管理端 HTTP 接口
  dao          用户和分组数据访问
  dto          请求和响应 DTO
  remote       调用 project 服务的 Feign 客户端
  service      用户、分组、回收站业务逻辑
```

主要接口：

- `UserController`
  - 注册用户
  - 登录
  - 退出登录
  - 检查登录状态
  - 查询用户信息
  - 修改用户信息
  - 检查用户名是否可用

- `GroupController`
  - 创建分组
  - 查询分组列表
  - 修改分组
  - 删除分组
  - 分组排序

- `ShortLinkController`
  - 创建短链接
  - 批量创建短链接
  - 修改短链接
  - 分页查询短链接

- `RecycleBinController`
  - 短链接移入回收站
  - 查询回收站分页
  - 恢复短链接
  - 删除回收站短链接

- `ShortLinkStatsController`
  - 查询单个短链接统计
  - 查询分组统计
  - 查询访问记录
  - 查询分组访问记录

- `UrlTitleController`
  - 根据 URL 抓取网页标题

### 4.3 `project` 短链接业务服务

路径：`project`

职责：

- 短链接生成
- 短链接跳转
- 短链接修改
- 短链接分页查询
- 分组短链接数量统计
- 回收站实际数据操作
- 短链接访问统计采集与查询
- 原始 URL 标题抓取
- 跳转缓存、空值缓存、布隆过滤器和分布式锁

主要包结构：

```text
project
  common       通用结果、异常、Redis Key、枚举
  config       数据库、白名单、布隆过滤器、Sentinel 配置
  controller   短链接业务 HTTP 接口
  dao          短链接、跳转关系、统计数据访问
  dto          请求、响应和统计业务 DTO
  handler      Sentinel 限流处理
  initialize   Redis Stream 初始化任务
  mq           RocketMQ 生产者、消费者、幂等处理
  service      短链接、统计、回收站、标题业务逻辑
  toolkit      哈希、链接工具
```

主要接口：

- `ShortLinkController`
  - `GET /{short-uri}`：访问短链接并跳转
  - 创建短链接
  - 基于锁创建短链接
  - 批量创建短链接
  - 修改短链接
  - 分页查询短链接
  - 查询分组短链接数量

- `RecycleBinController`
  - 保存到回收站
  - 查询回收站
  - 恢复短链接
  - 删除回收站短链接

- `ShortLinkStatsController`
  - 查询单链接统计
  - 查询分组统计
  - 查询访问记录
  - 查询分组访问记录

- `UrlTitleController`
  - 根据 URL 获取网页标题

核心实现点：

- 创建短链接时生成短码，写入 `t_link` 和 `t_link_goto`。
- Redis 缓存短链接跳转关系：`short-link:goto:%s`。
- Redis 空值缓存防止无效短链穿透：`short-link:is-null:goto_%s`。
- 布隆过滤器用于降低短链接查询穿透风险。
- Redisson 分布式锁用于短链创建、跳转缓存重建、分组变更等并发场景。
- 访问统计通过 RocketMQ 异步保存，降低跳转链路耗时。
- 统计维度包括 PV、UV、UIP、小时、星期、地域、浏览器、系统、设备、网络、Top IP、新老访客等。

### 4.4 `gateway` 网关服务

路径：`gateway`

职责：

- 统一请求入口
- 基于 Spring Cloud Gateway 做路由转发
- 使用 Nacos 服务发现和负载均衡
- 统一 token 校验
- 校验通过后向后端服务透传用户信息

主要过滤器：

- `TokenValidateGatewayFilterFactory`

鉴权逻辑：

```text
1. 判断请求是否在白名单
2. 非白名单请求读取 header 中的 username 和 token
3. 查询 Redis：short-link:login:{username} hash 中是否存在该 token
4. 存在则解析用户信息，并向请求头写入 userId、realName
5. 不存在则返回 401
```

路由配置：

- `application-dev.yaml`
  - `/api/short-link/admin/**` -> `short-link-admin`
  - `/api/short-link/**` -> `short-link-project`

- `application-aggregation.yaml`
  - `/api/short-link/admin/**` -> `short-link-aggregation`
  - `/api/short-link/**` -> `short-link-aggregation`

### 4.5 `aggregation` 聚合服务

路径：`aggregation`

职责：

- 同时依赖 `shortlink-admin` 和 `shortlink-project`
- 将管理端和短链接业务聚合在同一个 Spring Boot 进程里
- 适合本地开发、演示环境或简化部署

配置中：

```yaml
aggregation:
  remote-url: http://127.0.0.1:${server.port}
```

`admin` 中的 Feign 客户端会通过该配置在聚合模式下调用同进程接口。

### 4.6 `console-vue` 前端控制台

路径：`console-vue`

职责：

- 用户登录和注册
- 短链接管理
- 分组管理
- 短链接创建、批量创建、编辑
- 二维码展示
- 回收站管理
- 访问统计图表展示
- 个人中心

主要页面：

- `/login`：登录、注册
- `/home/space`：我的空间，短链接列表、分组、创建链接、编辑链接、统计图表
- `/home/recycleBin`：回收站
- `/home/account`：个人中心

前端请求通过 `console-vue/src/api/axios.js` 统一设置：

```text
baseURL: /api/short-link/admin/v1
header:
  Token
  Username
```

登录成功后，前端会把 `token` 和 `username` 同时写入 Cookie 和 localStorage。

### 4.7 `resources`

路径：`resources`

职责：

- 保存数据库初始化脚本

主要文件：

- `resources/database/link.sql`
- `resources/database/link-data.sql`

## 5. 核心功能清单

### 5.1 用户体系

- 用户注册
- 用户登录
- 用户退出登录
- 登录态检查
- 用户名可用性检查
- 用户信息查询
- 用户信息修改
- 手机号和邮箱字段通过 ShardingSphere 加密配置处理

登录态实现：

```text
Redis Hash:
  key: short-link:login:{username}
  field: token
  value: 用户信息 JSON
  ttl: 30 分钟
```

### 5.2 分组管理

- 创建用户分组
- 查询当前用户分组列表
- 修改分组名称
- 删除分组
- 分组排序
- 新用户注册后创建默认分组
- 分组数量通过配置限制，默认 `short-link.group.max-num=20`

### 5.3 短链接管理

- 创建短链接
- 基于分布式锁创建短链接
- 批量创建短链接
- 修改短链接
- 分页查询短链接
- 查询分组下短链接数量
- 根据 URL 抓取网页标题
- 获取网页 favicon
- 目标域名白名单校验
- 支持有效期类型和有效期时间

### 5.4 短链接跳转

- 用户访问 `/{short-uri}` 时跳转到原始链接
- 优先查询 Redis 跳转缓存
- 缓存未命中时查数据库
- 对不存在短链接写入空值缓存，降低缓存穿透
- 使用布隆过滤器判断短链接是否可能存在
- 使用分布式锁避免缓存击穿
- 无效短链跳转到 `/page/notfound`

### 5.5 回收站

- 将短链接移入回收站
- 分页查询回收站短链接
- 从回收站恢复短链接
- 删除回收站中的短链接
- 管理端通过 `admin` 调用 `project` 的实际回收站接口

### 5.6 访问统计

统计采集：

- 访问短链接时构建统计记录
- 使用 Cookie / IP 判断 UV、UIP
- 解析浏览器、操作系统、设备、网络、地区等信息
- 通过 RocketMQ 异步落库
- 使用幂等组件处理消息重复消费风险

统计查询：

- 单个短链接统计
- 分组统计
- 访问记录分页
- 分组访问记录分页
- PV、UV、UIP
- 每日趋势
- 小时分布
- 星期分布
- 地域分布
- 浏览器分布
- 操作系统分布
- 设备分布
- 网络类型分布
- Top IP
- 新老访客

### 5.7 网关鉴权

- 登录、注册、用户名检查接口在白名单内
- 其他接口需要携带 `username` 和 `token`
- Gateway 查询 Redis 登录态
- 校验失败返回 401
- 校验成功后透传 `userId` 和 `realName`

### 5.8 流量控制和并发控制

- `admin` 有用户维度流量风控过滤器
- `project` 集成 Sentinel
- Redisson 用于分布式锁
- 布隆过滤器用于缓存穿透防护
- Redis 空值缓存用于无效短链防护
- RocketMQ 用于削峰和异步统计写入

## 6. 数据库设计概览

数据库脚本位于 `resources/database/link.sql`。

主要表：

- `t_user_0` 到 `t_user_15`：用户表分片
- `t_group_0` 到 `t_group_15`：用户分组表分片
- `t_link_0` 到 `t_link_15`：短链接主体表分片
- `t_link_goto_0` 到 `t_link_goto_15`：短链接跳转关系表分片
- `t_link_stats_today_0` 到 `t_link_stats_today_15`：今日统计表分片
- `t_link_access_logs`：访问日志
- `t_link_access_stats`：访问基础统计
- `t_link_browser_stats`：浏览器统计
- `t_link_os_stats`：操作系统统计
- `t_link_device_stats`：设备统计
- `t_link_network_stats`：网络统计
- `t_link_locale_stats`：地域统计

ShardingSphere 分片规则：

- `admin`
  - `t_user` 按 `username` hash 分 16 张表
  - `t_group` 按 `username` hash 分 16 张表
  - `phone`、`mail` 字段使用 AES 加密

- `project`
  - `t_link` 按 `gid` hash 分 16 张表
  - `t_link_goto` 按 `full_short_url` hash 分 16 张表
  - `t_link_stats_today` 按 `gid` hash 分 16 张表
  - `t_link` 与 `t_link_stats_today` 配置为绑定表

## 7. 关键缓存和消息 Key

### Admin Redis Key

- `short-link:login:`：用户登录态
- `short-link:lock_user-register:`：用户注册锁
- `short-link:lock_group-create:%s`：分组创建锁

### Project Redis Key

- `short-link:goto:%s`：短链接跳转缓存
- `short-link:is-null:goto_%s`：短链接空值缓存
- `short-link:lock:goto:%s`：短链接跳转缓存重建锁
- `short-link:lock:update-gid:%s`：短链接分组变更锁
- `short-link:stats:uv:`：UV 统计集合
- `short-link:stats:uip:`：UIP 统计集合
- `short-link:stats-stream`：统计消息 Stream
- `short-link:stats-stream:only-group`：统计消息 Stream 消费组
- `short-link:lock:create`：短链接创建锁

### RocketMQ

配置位于 `project/src/main/resources/application.yaml`：

- NameServer：`127.0.0.1:9876`
- Producer Group：`short-link_project-service_stats-save_pg`
- Topic：`short-link_project-service_topic`
- Consumer Group：`short-link_project-service_stats-save_cg`

## 8. 运行环境依赖

本地运行依赖：

- JDK 17
- Maven
- Node.js / npm
- MySQL
- Redis
- Nacos
- RocketMQ

默认端口：

- Gateway：`8000`
- Project：`8001`
- Admin：`8002`
- Aggregation：`8003`
- Redis：`6379`
- Nacos：`8848`
- RocketMQ NameServer：`9876`

## 9. 后端开发关注点

当前项目里有几处值得后续优化：

- 用户密码当前按明文等值查询，生产环境应改为 BCrypt 等哈希校验。
- 登录态 Redis 中保存完整 `UserDO`，建议只保存必要 Session 字段，避免保存密码等敏感字段。
- Gateway 校验 token 成功后没有滑动续期，长时间使用可能仍在 30 分钟后过期。
- Gateway 鉴权依赖前端传 `username + token`，更稳的设计是只传 `Authorization: Bearer {token}`，再通过 token 查询 Session。
- `UserTransmitFilter` 信任请求头中的用户信息，服务部署时应确保业务服务不能被绕过 Gateway 直接访问。
- README 和部分源码注释存在编码显示异常，建议统一检查文件编码为 UTF-8。

