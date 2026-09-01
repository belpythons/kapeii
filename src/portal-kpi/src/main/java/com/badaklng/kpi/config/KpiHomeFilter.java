package com.badaklng.kpi.config;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Redirects the bare context root "/" to the static KPI mirror "/2025/index.html"
 * (master plan §4.4 rule 12) so URLs already in circulation such as
 * portal.badaklng.home/kpi/ keep working and land on the KPI grid instead of the
 * platform Dashboard.
 *
 * This must be a servlet filter (not a @Controller / WebMvcConfigurer view
 * controller): the platform library registers its own HomeController for "/"
 * with a higher handler-mapping precedence than any view controller, so a
 * WebConfig.addRedirectViewController("/", ...) is silently shadowed. A filter
 * runs before handler mapping and wins regardless of precedence.
 */
public class KpiHomeFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if ("/".equals(path) || "".equals(path)) {
            res.sendRedirect(req.getContextPath() + "/2025/index.html");
            return;
        }
        chain.doFilter(request, response);
    }
}
