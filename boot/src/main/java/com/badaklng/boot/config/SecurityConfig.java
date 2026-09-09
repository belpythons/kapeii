package com.badaklng.boot.config;

import com.badaklng.platform.auth.AppUserDetailsService;
import com.badaklng.platform.auth.CustomAuthenticationProvider;
import com.badaklng.kpi.service.KpiUserProvisioningProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    private final AppUserDetailsService userDetailsService;
    private final CustomAuthenticationProvider customAuthenticationProvider;
    private final KpiUserProvisioningProvider kpiUserProvisioningProvider;

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                // Spring Security default-nya X-Frame-Options: DENY, yang memblokir
                // iframe viewer.html milik PDF.js SEKALIPUN sama origin -- pratinjau
                // dokumen gagal tampil tanpa pesan apa pun selain error di console.
                // SAMEORIGIN tetap menutup clickjacking dari situs lain, dan inilah
                // yang dipakai portal 8117 dengan alasan yang sama.
                .headers().frameOptions().sameOrigin().and()
                .authorizeRequests()
                .antMatchers("/login", "/403", "/css/**", "/js/**", "/image/**", "/images/**", "/webjars/**",
                        "/vendor/**")
                .permitAll()
                .antMatchers("/admin/**").hasAnyRole("ADMIN", "SYSADM")
                .anyRequest().authenticated()
                .and()
                .formLogin()
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/upload", true)
                .failureUrl("/login?error=true")
                .usernameParameter("username")
                .passwordParameter("password")
                .and()
                .logout()
                .logoutUrl("/logout")
                .logoutSuccessUrl("/dashboard-public")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .and()
                .exceptionHandling()
                .accessDeniedPage("/403")
                .and()
                .sessionManagement()
                .maximumSessions(1)
                .expiredUrl("/login?expired=true");
    }

    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        // Provider KPI menangani LDAP (termasuk fallback o=users -> o=jkt dan
        // pemetaan cn -> badgeNumber). Provider platform tetap menangani akun
        // LOCAL dan menjadi fallback untuk konfigurasi LDAP lama.
        auth.authenticationProvider(kpiUserProvisioningProvider);
        auth.authenticationProvider(customAuthenticationProvider);
    }
}
