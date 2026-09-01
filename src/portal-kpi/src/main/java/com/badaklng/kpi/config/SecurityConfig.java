package com.badaklng.kpi.config;

import com.badaklng.platform.auth.CustomAuthenticationProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

/**
 * Security config (clone of engineering-base SecurityConfig) for the public KPI
 * portal surface. Only REST endpoints that validate LDAP/ACL credentials inside
 * the controller (upload/delete) and the public anonymous endpoints (docs/file/
 * targets/pics/health + the /kpi/2025 static mirror) are permitted at this layer;
 * the base-path and the platform shell (login/system pages) stay authenticated.
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    @Autowired
    private CustomAuthenticationProvider authenticationProvider;

    @Override
    protected void configure(AuthenticationManagerBuilder auth) {
        auth.authenticationProvider(authenticationProvider);
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                // KPI previews PDFs inline in a same-origin modal iframe (see
                // /api/kpi/file + kpi-preview.js). Spring Security's default
                // X-Frame-Options: DENY blocks ALL framing -- including same-origin
                // -- which silently broke the preview. SAMEORIGIN still blocks
                // cross-site clickjacking while letting our own modal render PDFs.
                .headers().frameOptions().sameOrigin().and()
                // The /api/kpi/** surface is stateless — upload/delete authenticate
                // via LDAP/ACL credentials carried in the request body (mirroring the
                // python hybrid, which had no CSRF). CSRF stays on for the platform
                // shell (form login) but must not gate these POSTs.
                .csrf().ignoringAntMatchers("/api/kpi/**").and()
                .authorizeRequests()
                .antMatchers("/login", "/css/**", "/js/**", "/image/**", "/fonts/**", "/vendor/**", "/webjars/**")
                .permitAll()
                // Public KPI surface. The /kpi/{year} mirror is anonymous exactly
                // like the python translate_path fallthrough; docs/file/targets/
                // health are anonymous by design (docs/file mirror uploads.json
                // behaviour, KPI_REQUIRE_VIEW_AUTH is honoured in the controller).
                // upload/delete do their own LDAP+ACL check in the controller.
                // "/" is public too so the WebConfig redirect / -> /2025/index.html
                // is reachable anonymously (URLs in circulation like
                // portal.badaklng.home/kpi/ must not bounce to the login shell).
                // "/????/**" (any 4-char segment) covers every year WebConfig/
                // KpiPageController serve, not just 2025 -- KpiPageController's
                // "/{year}/index.html" is now server-rendered from the DB rather
                // than a static file, but the security exposure is identical.
                .antMatchers("/????/**")
                .permitAll()
                .antMatchers("/")
                .permitAll()
                .antMatchers("/api/kpi/**")
                .permitAll()
                .antMatchers("/actuator/health", "/actuator/info", "/actuator/prometheus").permitAll()
                .antMatchers("/actuator/**").hasRole("SYSADM")
                .anyRequest().authenticated()
                .and()
                .formLogin()
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .failureUrl("/login?error")
                .permitAll()
                .and()
                .logout()
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
                .and()
                .sessionManagement()
                .maximumSessions(1)
                .maxSessionsPreventsLogin(false);
    }
}