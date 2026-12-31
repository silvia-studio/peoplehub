package com.silviastudio.peoplehub;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
@MapperScan("com.silviastudio.peoplehub.**.mapper")
public class PeopleHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(PeopleHubApplication.class, args);
    }
}
