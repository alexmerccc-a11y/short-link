

package com.nageoffer.shortlink.project.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 原始链接跳转域名白名单配置。
 *
 * <p>短链接系统天然具备“把短域名跳到任意 URL”的能力，如果不加限制，演示环境很容易被用于恶意跳转。
 * 这个配置类把 application.yaml 中的 short-link.goto-domain.white-list 绑定成 Java 对象，
 * 创建短链时由 ShortLinkServiceImpl 校验。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "short-link.goto-domain.white-list")
public class GotoDomainWhiteListConfiguration {

    /**
     * 是否开启跳转原始链接域名白名单验证
     */
    private Boolean enable;

    /**
     * 跳转原始域名白名单网站名称集合
     */
    private String names;

    /**
     * 可跳转的原始链接域名
     */
    private List<String> details;
}
