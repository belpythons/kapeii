package com.badaklng.boot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;

import java.util.HashMap;
import java.util.Map;

/**
 * Provides LdapTemplate when app.ldap.enabled=true.
 * Set this property to true and configure spring.ldap.* to activate LDAP authentication.
 */
@Configuration
@ConditionalOnProperty(name = "app.ldap.enabled", havingValue = "true", matchIfMissing = false)
public class LdapConfig {

    @Value("${spring.ldap.urls:ldap://localhost:389}")
    private String ldapUrl;

    @Value("${spring.ldap.base:dc=example,dc=com}")
    private String ldapBase;

    @Value("${spring.ldap.username:}")
    private String ldapUsername;

    @Value("${spring.ldap.password:}")
    private String ldapPassword;

    /** Batas tunggu koneksi/baca ke server LDAP — tanpa ini, server yang tidak
     *  terjangkau (mis. jaringan korporat sedang down) menggantung permintaan
     *  HTTP tanpa batas alih-alih gagal cepat, baik untuk login maupun
     *  pencarian PIC. */
    @Value("${app.ldap.connect-timeout-ms:5000}")
    private String connectTimeoutMs;

    @Value("${app.ldap.read-timeout-ms:5000}")
    private String readTimeoutMs;

    @Bean
    public LdapContextSource ldapContextSource() {
        LdapContextSource ctx = new LdapContextSource();
        ctx.setUrl(ldapUrl);
        ctx.setBase(ldapBase);
        ctx.setUserDn(ldapUsername);
        ctx.setPassword(ldapPassword);
        Map<String, Object> env = new HashMap<>();
        env.put("com.sun.jndi.ldap.connect.timeout", connectTimeoutMs);
        env.put("com.sun.jndi.ldap.read.timeout", readTimeoutMs);
        ctx.setBaseEnvironmentProperties(env);
        return ctx;
    }

    @Bean
    public LdapTemplate ldapTemplate() {
        return new LdapTemplate(ldapContextSource());
    }
}
