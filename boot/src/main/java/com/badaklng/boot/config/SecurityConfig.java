package com.badaklng.boot.config;

import com.badaklng.platform.auth.CustomAuthenticationProvider;
import com.badaklng.kpi.service.KpiUserProvisioningProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomAuthenticationProvider customAuthenticationProvider;
    private final KpiUserProvisioningProvider kpiUserProvisioningProvider;

    @Bean
    @Order(2)
    SecurityFilterChain applicationSecurityFilterChain(HttpSecurity http) throws Exception {
        // Provider KPI menangani LDAP (termasuk fallback o=users -> o=jkt dan
        // pemetaan cn -> badgeNumber). Provider platform tetap menangani akun
        // LOCAL dan menjadi fallback untuk konfigurasi LDAP lama.
        http.authenticationProvider(kpiUserProvisioningProvider)
                .authenticationProvider(customAuthenticationProvider)
                // SAMEORIGIN tetap membatasi penyematan lintas situs sambil
                // mengizinkan PDF.js membuka viewer di iframe satu origin.
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/login", "/403", "/css/**", "/js/**", "/image/**", "/images/**",
                                "/webjars/**", "/vendor/**")
                        .permitAll()
                        .requestMatchers("/admin/**").hasAnyRole("ADMIN", "SYSADM")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/upload", true)
                        .failureUrl("/login?error=true")
                        .usernameParameter("username")
                        .passwordParameter("password"))
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/dashboard-public")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(exceptions -> exceptions.accessDeniedPage("/403"))
                .sessionManagement(session -> session
                        .maximumSessions(1)
                        .expiredUrl("/login?expired=true"));

        return http.build();
    }
}
