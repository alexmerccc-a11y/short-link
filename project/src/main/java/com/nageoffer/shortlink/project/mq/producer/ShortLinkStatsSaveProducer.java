

package com.nageoffer.shortlink.project.mq.producer;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.MessageConst;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * 短链接访问统计消息生产者。
 *
 * <p>短链跳转接口对响应时间非常敏感，不能在请求线程里同步更新多张统计表。
 * 因此跳转时只构造统计消息并发送到 RocketMQ，由消费者异步落库。</p>
 *
 * <p>这是一种典型的“主链路快返回，旁路链路异步处理”的设计。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShortLinkStatsSaveProducer {

    private final RocketMQTemplate rocketMQTemplate;

    @Value("${rocketmq.producer.topic}")
    private String statsSaveTopic;

    /**
     * 发送短链接访问统计消息。
     *
     * <p>producerMap 中包含 fullShortUrl、gid、statsRecord 等字段。
     * 这里额外生成 keys 作为消息幂等标识，消费者会用它防止重复消费导致统计重复累加。</p>
     */
    public void send(Map<String, String> producerMap) {
        // keys 是这条统计消息的业务幂等标识，消费者会用它防止 RocketMQ 重复投递导致重复累加。
        String keys = UUID.randomUUID().toString();
        producerMap.put("keys", keys);
        Message<Map<String, String>> build = MessageBuilder
                .withPayload(producerMap)
                .setHeader(MessageConst.PROPERTY_KEYS, keys)
                .build();
        SendResult sendResult;
        try {
            // 跳转接口只等待消息投递结果，不在用户请求线程里同步写统计表。
            sendResult = rocketMQTemplate.syncSend(statsSaveTopic, build, 2000L);
            log.info("[消息访问统计监控] 消息发送结果：{}，消息ID：{}，消息Keys：{}", sendResult.getSendStatus(), sendResult.getMsgId(), keys);
        } catch (Throwable ex) {
            log.error("[消息访问统计监控] 消息发送失败，消息体：{}", JSON.toJSONString(producerMap), ex);
            // 自定义行为...
        }
    }
}
