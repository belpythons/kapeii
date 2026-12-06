package com.badaklng.kpi.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Redirects the bare context root "/" to "/dashboard", the app's landing page.
 *
 * Must be a servlet filter, not a {@code @Controller}/view-controller redirect:
 * the platform library registers its own {@code HomeController} for "/" with
 * higher handler-mapping precedence than any view controller, so a
 * {@code WebMvcConfigurer.addViewControllers("/", ...)} redirect would be
 * silently shadowed. A filter runs before handler mapping and wins regardless
 * of precedence. Ported from the same pattern in the 8117 portal's
 * KpiHomeFilter (there redirecting to the static "/2025/index.html" mirror).
 */
public class KpiHomeFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if ("/".equals(path) || "".equals(path)) {
            res.sendRedirect(req.getContextPath() + "/dashboard");
            return;
        }
        chain.doFilter(request, response);
    }
}
