

package com.nageoffer.shortlink.project.mq.idempotent;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * RocketMQ 消息消费幂等处理器。
 *
 * <p>消息队列通常只能保证“至少一次投递”，不能保证业务一定只执行一次。
 * 因此消费者必须自己做幂等：同一个 messageId/keys 只允许完整落库一次。</p>
 *
 * <p>当前实现用 Redis 记录两种状态：</p>
 * <ul>
 *     <li>0：消息正在处理；</li>
 *     <li>1：消息已经处理完成。</li>
 * </ul>
 *
 * <p>为什么不只记录“处理过”？
 * 因为消费者可能在写了一半数据库后异常退出。如果只要看到 key 存在就跳过，
 * 这条消息后续重试也不会再处理，统计数据就丢了。
 * 所以这里区分“处理中”和“已完成”，异常时删除处理中标识，让消息可以重试。</p>
 */
@Component
@RequiredArgsConstructor
public class MessageQueueIdempotentHandler {

    private final StringRedisTemplate stringRedisTemplate;

    private static final String IDEMPOTENT_KEY_PREFIX = "short-link:idempotent:";

    /**
     * 抢占当前消息的处理权。
     *
     * <p>返回 true 表示当前线程第一次拿到这条消息，可以继续处理；
     * 返回 false 表示这条消息已经被处理过或正在处理。</p>
     *
     * @param messageId 消息唯一标识
     * @return 消息是否消费过
     */
    public boolean isMessageProcessed(String messageId) {
        String key = IDEMPOTENT_KEY_PREFIX + messageId;
        // setIfAbsent 成功说明这是第一次处理该消息，值先置为 0，表示“处理中”。
        // 如果 RocketMQ 重复投递同一 keys，后续请求会因为 key 已存在而进入重复消费判断。
        // 这里设置 2 分钟 TTL，是为了防止消费者进程异常退出后 key 永久停留在“处理中”。
        return Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(key, "0", 2, TimeUnit.MINUTES));
    }

    /**
     * 判断消息消费流程是否执行完成。
     *
     * <p>如果值是 1，说明之前已经完整落库，重复投递可以直接忽略。</p>
     *
     * @param messageId 消息唯一标识
     * @return 消息是否执行完成
     */
    public boolean isAccomplish(String messageId) {
        String key = IDEMPOTENT_KEY_PREFIX + messageId;
        // 1 表示这条消息已经完整落库，重复消费时可以直接忽略。
        return Objects.equals(stringRedisTemplate.opsForValue().get(key), "1");
    }

    /**
     * 设置消息流程执行完成。
     *
     * <p>处理成功后从“处理中”改成“已完成”。</p>
     *
     * @param messageId 消息唯一标识
     */
    public void setAccomplish(String messageId) {
        String key = IDEMPOTENT_KEY_PREFIX + messageId;
        // 消费成功后把状态改成 1。TTL 不需要太长，只要覆盖 RocketMQ 可能重投的窗口即可。
        stringRedisTemplate.opsForValue().set(key, "1", 2, TimeUnit.MINUTES);
    }

    /**
     * 如果消息处理遇到异常情况，删除幂等标识。
     *
     * <p>删除后 RocketMQ 重试时可以重新抢占处理权，避免异常场景下消息永远卡在处理中。</p>
     *
     * @param messageId 消息唯一标识
     */
    public void delMessageProcessed(String messageId) {
        String key = IDEMPOTENT_KEY_PREFIX + messageId;
        // 业务处理异常时删除幂等标识，允许消息队列稍后重新投递并再次处理。
        stringRedisTemplate.delete(key);
    }
}
