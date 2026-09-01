package com.badaklng.kpi.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Serves the static mirror at internal /2025/** -> ${kpi.root} (external
 * /kpi/2025/**), matching the python translate_path fallthrough that served
 * KPI_ROOT as static files. The bare context root "/" is redirected to the
 * mirror by {@link KpiHomeFilter} (a filter, because the platform HomeController
 * would otherwise shadow a view-controller redirect).
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final KpiProps props;

    public WebConfig(KpiProps props) {
        this.props = props;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String path = Paths.get(props.getRoot()).toAbsolutePath().normalize().toString().replace('\\', '/');
        if (!path.endsWith("/")) {
            path += "/";
        }
        String[] locations = new String[]{
            "file:///" + path, "file:" + path,
            "classpath:/static/2025/", "classpath:/2025/"
        };
        // Register all year paths (2022-2026) pointing to the same static content.
        // The front-end JS detects the year from the URL path and uses it for API calls.
        for (int yr = 2022; yr <= 2026; yr++) {
            registry.addResourceHandler("/" + yr + "/**")
                    .addResourceLocations(locations)
                    .setCachePeriod(0);
        }
    }


    /** Redirects "/" -> "/2025/index.html" (see KpiHomeFilter). */
    @Bean
    public FilterRegistrationBean<KpiHomeFilter> kpiHomeFilter() {
        FilterRegistrationBean<KpiHomeFilter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new KpiHomeFilter());
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return reg;
    }

    /** Runs the Content-Length pre-check before the servlet ever parses the
     *  multipart body (see KpiUploadSizeFilter). Constructed inline so it stays
     *  a plain servlet filter scoped to /api/kpi/upload, never a Spring bean
     *  (a Filter bean would be auto-registered for every URL). */
    @Bean
    public FilterRegistrationBean<KpiUploadSizeFilter> kpiUploadSizeFilter(KpiProps props) {
        FilterRegistrationBean<KpiUploadSizeFilter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new KpiUploadSizeFilter(props));
        reg.addUrlPatterns("/api/kpi/upload");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return reg;
    }
}