

package com.nageoffer.shortlink.admin.config;

import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * admin 模块布隆过滤器配置。
 *
 * <p>用户注册场景中，用户名是否存在会被频繁查询。如果大量不存在的用户名都打到数据库，
 * 就形成缓存穿透。布隆过滤器能快速判断“一定不存在”，降低数据库压力。</p>
 */
@Configuration(value = "rBloomFilterConfigurationByAdmin")
public class RBloomFilterConfiguration {

    /**
     * 用户名注册防穿透布隆过滤器。
     *
     * <p>预计容量 1 亿，误判率 0.001。布隆过滤器可能误判存在，但不会误判不存在；
     * 因此最终仍要靠数据库唯一索引兜底。</p>
     */
    @Bean
    public RBloomFilter<String> userRegisterCachePenetrationBloomFilter(RedissonClient redissonClient) {
        RBloomFilter<String> cachePenetrationBloomFilter = redissonClient.getBloomFilter("userRegisterCachePenetrationBloomFilter");
        cachePenetrationBloomFilter.tryInit(100000000L, 0.001);
        return cachePenetrationBloomFilter;
    }
}
