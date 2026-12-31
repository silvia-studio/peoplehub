package com.silviastudio.peoplehub.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/** 应用自定义配置：peoplehub.* */
@ConfigurationProperties(prefix = "peoplehub")
public record AppProperties(
        Jwt jwt,
        Crypto crypto,
        Storage storage,
        Cors cors,
        boolean demoData,
        String timezone) {

    public record Jwt(String secret, Duration accessTtl, Duration refreshTtl) {
    }

    /**
     * @param key      AES-256 密钥（Base64，32 字节）
     * @param hashSalt 用于敏感字段等值检索的 HMAC 盐
     */
    public record Crypto(String key, String hashSalt) {
    }

    public record Storage(String dir) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
