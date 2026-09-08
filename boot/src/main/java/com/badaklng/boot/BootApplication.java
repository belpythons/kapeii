package com.badaklng.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@ComponentScan(basePackages = { "com.badaklng.platform", "com.badaklng.boot", "com.badaklng.kpi" })
@EntityScan(basePackages = "com.badaklng.platform.entity")
@EnableJpaRepositories(basePackages = "com.badaklng.platform.repository")
public class BootApplication extends SpringBootServletInitializer {

    /**
     * Entry point when the WAR is deployed into an external container
     * (WebLogic). Ignored when the artifact is launched with `java -jar`,
     * which goes through main() instead.
     */
    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(BootApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(BootApplication.class, args);
    }
}
