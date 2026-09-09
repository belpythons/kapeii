package com.badaklng.kpi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

/**
 * Filter chain terpisah untuk permukaan publik Dashboard KPI: "/", "/dashboard",
 * "/dashboard/doc/**", dan "/api/kpi/file" -- semua GET-only (lihat
 * KpiDashboardController, KpiDocViewController, KpiFileController), tidak ada
 * endpoint tulis di antaranya. "/" ikut publik karena KpiHomeFilter (WebConfig)
 * mengalihkannya ke /dashboard sebelum request sampai ke handler mana pun.
 *
 * <p>SENGAJA berkas terpisah dari {@code SecurityConfig} (bukan menambah baris
 * di sana): {@code @Order(1)} membuat chain ini dievaluasi lebih dulu untuk
 * keempat path itu, dan {@code SecurityConfig} (tanpa {@code @Order}, default
 * {@code Integer.MAX_VALUE}) tetap jadi catch-all untuk semua request lain
 * persis seperti sebelumnya -- {@code /upload}, {@code /doc/**} (bukan
 * {@code /dashboard/doc/**}), {@code /admin/**}, dan semua endpoint POST tetap
 * memerlukan sesi lewat chain itu, tidak berubah sama sekali.
 */
@Configuration
@Order(1)
public class KpiPublicSecurityConfig extends WebSecurityConfigurerAdapter {

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                .requestMatchers()
                .antMatchers("/", "/dashboard", "/dashboard-public", "/dashboard/doc/**", "/api/kpi/file")
                .and()
                // Sama seperti alasan di SecurityConfig: X-Frame-Options default
                // Spring Security (DENY) memblokir iframe viewer.html milik PDF.js
                // sekalipun sama origin -- pratinjau dokumen gagal tampil tanpa
                // pesan apa pun selain error di console.
                .headers().frameOptions().sameOrigin().and()
                .authorizeRequests()
                .anyRequest().permitAll();
    }
}
