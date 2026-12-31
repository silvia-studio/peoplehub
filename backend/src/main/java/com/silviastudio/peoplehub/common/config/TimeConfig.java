package com.silviastudio.peoplehub.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    /** 业务"今天"统一以该时钟为准（默认 Asia/Shanghai），测试中可替换为固定时钟。 */
    @Bean
    public Clock clock(AppProperties props) {
        String tz = props.timezone() == null || props.timezone().isBlank() ? "Asia/Shanghai" : props.timezone();
        return Clock.system(ZoneId.of(tz));
    }
}
