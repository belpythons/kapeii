package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiLdapPerson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.filter.LikeFilter;
import org.springframework.ldap.filter.OrFilter;
import org.springframework.stereotype.Service;

import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import java.util.ArrayList;
import java.util.List;

/**
 * Pencarian orang di LDAP untuk modul admin PIC Management — mencari
 * berdasarkan sebagian nama atau nomor badge, bukan bind sebagai satu DN yang
 * sudah diketahui seperti {@link KpiUserProvisioningProvider} saat login.
 *
 * <p>Butuh bind sebagai service account ({@code spring.ldap.username/password}
 * pada {@link com.badaklng.boot.config.LdapConfig}), berbeda dari login yang
 * bind langsung sebagai user bersangkutan. Tanpa {@code LdapTemplate} (mis.
 * profil H2 lokal tanpa LDAP) method ini diam-diam mengembalikan list kosong,
 * sama seperti pola fail-soft {@code KpiUserProvisioningProvider}.
 */
@Service
public class KpiLdapPicService {

    private static final Logger log = LoggerFactory.getLogger(KpiLdapPicService.class);

    @Autowired(required = false)
    private LdapTemplate ldapTemplate;

    @Value("${app.ldap.identity-attribute:}")
    private String identityAttribute;

    @Value("${app.ldap.name-attributes:displayName,cn,sn}")
    private String nameAttributes;

    public boolean enabled() {
        return ldapTemplate != null && identityAttribute != null && !identityAttribute.trim().isEmpty();
    }

    /** Cari orang dengan nama atau badge mengandung {@code query}; [] bila LDAP mati atau query terlalu pendek. */
    public List<KpiLdapPerson> search(String query) {
        List<KpiLdapPerson> out = new ArrayList<>();
        if (!enabled() || query == null || query.trim().length() < 2) {
            return out;
        }
        String q = "*" + query.trim() + "*";
        OrFilter filter = new OrFilter();
        for (String attr : nameAttributes.split(",")) {
            filter.or(new LikeFilter(attr.trim(), q));
        }
        filter.or(new LikeFilter(identityAttribute, q));

        try {
            List<KpiLdapPerson> found = ldapTemplate.search("", filter.encode(),
                    (AttributesMapper<KpiLdapPerson>) attrs -> {
                        String badge = value(attrs, identityAttribute);
                        if (badge == null) {
                            return null;
                        }
                        String name = firstNonNull(attrs, nameAttributes.split(","));
                        return new KpiLdapPerson(badge, name == null ? badge : name);
                    });
            for (KpiLdapPerson p : found) {
                if (p != null) {
                    out.add(p);
                }
            }
        } catch (Exception e) {
            log.warn("[kpi-ldap] pencarian PIC gagal untuk query '{}': {}", query, e.toString());
        }
        return out;
    }

    private static String firstNonNull(Attributes attrs, String[] names) {
        for (String n : names) {
            String v = value(attrs, n.trim());
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static String value(Attributes attrs, String name) {
        if (attrs == null || name == null || name.isEmpty()) {
            return null;
        }
        try {
            Attribute a = attrs.get(name);
            Object v = a == null ? null : a.get();
            String s = v == null ? null : v.toString().trim();
            return s == null || s.isEmpty() ? null : s;
        } catch (Exception e) {
            return null;
        }
    }
}
