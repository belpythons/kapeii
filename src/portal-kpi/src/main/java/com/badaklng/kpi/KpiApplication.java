package com.badaklng.kpi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication(scanBasePackages = {
        "com.badaklng.kpi",
        "com.badaklng.platform"
})
@EntityScan(basePackages = {
        "com.badaklng.kpi",
        "com.badaklng.platform"
})
@EnableJpaRepositories(basePackages = {
        "com.badaklng.kpi",
        "com.badaklng.platform"
})
public class KpiApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
        return application.sources(KpiApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(KpiApplication.class, args);
    }
}
