

package com.nageoffer.shortlink.project.config;

import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * project 模块布隆过滤器配置。
 *
 * <p>布隆过滤器适合回答“某个元素一定不存在，还是可能存在”。短链接跳转和创建都非常适合这个模型：
 * 大量随机短链请求如果直接查数据库，会形成缓存穿透；先查布隆过滤器可以把“一定不存在”的请求挡在数据库外。</p>
 */
@Configuration
public class RBloomFilterConfiguration {

    /**
     * 创建短链接布隆过滤器。
     *
     * <p>预计插入量 1 亿，误判率 0.001。误判的含义是：不存在的短链有极小概率被判断为“可能存在”，
     * 所以后续仍需要数据库唯一索引和空值缓存兜底。</p>
     */
    @Bean
    public RBloomFilter<String> shortUriCreateCachePenetrationBloomFilter(RedissonClient redissonClient) {
        RBloomFilter<String> cachePenetrationBloomFilter = redissonClient.getBloomFilter("shortUriCreateCachePenetrationBloomFilter");
        cachePenetrationBloomFilter.tryInit(100000000L, 0.001);
        return cachePenetrationBloomFilter;
    }
}
