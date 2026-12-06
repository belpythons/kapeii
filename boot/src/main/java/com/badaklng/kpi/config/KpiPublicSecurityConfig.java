package com.badaklng.kpi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Filter chain terpisah untuk permukaan publik Dashboard KPI: "/", "/dashboard",
 * "/dashboard/doc/**", dan "/api/kpi/file" -- semua GET-only (lihat
 * KpiDashboardController, KpiDocViewController, KpiFileController), tidak ada
 * endpoint tulis di antaranya. "/" ikut publik karena KpiHomeFilter (WebConfig)
 * mengalihkannya ke /dashboard sebelum request sampai ke handler mana pun.
 *
 * <p>SENGAJA berkas terpisah dari {@code SecurityConfig}: {@code @Order(1)}
 * membuat chain ini dievaluasi lebih dulu untuk keempat path itu, dan chain
 * aplikasi {@code @Order(2)} tetap jadi catch-all untuk semua request lain
 * persis seperti sebelumnya -- {@code /upload}, {@code /doc/**} (bukan
 * {@code /dashboard/doc/**}), {@code /admin/**}, dan semua endpoint POST tetap
 * memerlukan sesi lewat chain itu, tidak berubah sama sekali.
 */
@Configuration
public class KpiPublicSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain publicDashboardSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/", "/dashboard", "/dashboard-public", "/dashboard/doc/**", "/api/kpi/file")
                // SAMEORIGIN allows the PDF.js viewer iframe from this application
                // while protecting against embedding by other sites.
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll());
        return http.build();
    }
}
