package com.badaklng.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@ComponentScan(basePackages = { "com.badaklng.platform", "com.badaklng.boot", "com.badaklng.kpi" })
@EntityScan(basePackages = "com.badaklng.platform.entity")
@EnableJpaRepositories(basePackages = "com.badaklng.platform.repository")
public class BootApplication {

    public static void main(String[] args) {
        SpringApplication.run(BootApplication.class, args);
    }
}
