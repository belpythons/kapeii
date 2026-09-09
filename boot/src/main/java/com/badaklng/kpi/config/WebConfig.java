package com.badaklng.kpi.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Registers {@link KpiHomeFilter} (see its javadoc for why it must be a filter). */
@Configuration
public class WebConfig {

    @Bean
    public FilterRegistrationBean<KpiHomeFilter> kpiHomeFilter() {
        FilterRegistrationBean<KpiHomeFilter> reg = new FilterRegistrationBean<KpiHomeFilter>();
        reg.setFilter(new KpiHomeFilter());
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return reg;
    }
}
