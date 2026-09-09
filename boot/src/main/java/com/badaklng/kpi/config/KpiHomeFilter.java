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
