package com.badaklng.kpi.service;

import com.badaklng.platform.entity.system.AppRole;
import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.entity.system.AppUserRole;
import com.badaklng.platform.entity.system.AppUserRoleId;
import com.badaklng.platform.repository.system.AppRoleRepository;
import com.badaklng.platform.repository.system.AppUserRepository;
import com.badaklng.platform.repository.system.AppUserRoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;

/**
 * Membuatkan baris {@code app_user} saat karyawan login LDAP untuk pertama kali.
 *
 * <p>Tanpa ini alur "request PIC" mustahil dipakai: platform hanya mengenali
 * user yang sudah punya baris di {@code app_user}, sedangkan seluruh premis
 * fitur ini adalah karyawan yang BELUM terdaftar bisa masuk lalu mengajukan
 * penanggungannya sendiri.
 *
 * <p>Cara kerjanya sengaja "provision lalu mengalah": provider ini didaftarkan
 * paling depan, tapi ia TIDAK PERNAH mengembalikan Authentication. Ia hanya
 * memastikan barisnya ada, lalu mengembalikan null sehingga
 * {@code CustomAuthenticationProvider} milik platform yang benar-benar
 * mengautentikasi. Dengan begitu tidak ada logika password/role yang
 * diduplikasi di sini — satu-satunya sumber kebenaran tetap platform.
 *
 * <p>Konsekuensinya bind LDAP terjadi dua kali pada login pertama seorang
 * karyawan. Itu sekali seumur akun, dan harganya jauh lebih murah daripada
 * menyalin ulang alur autentikasi platform.
 *
 * <p>{@code app.ldap.identity-attribute=badgeNumber} berarti
 * {@code app_user.username} berisi NOMOR BADGE, bukan uid LDAP — inilah yang
 * membuat "ID Request = nomor badge" di halaman admin cukup dibaca dari
 * username, tanpa kolom atau tabel tambahan.
 */
@Component
public class KpiUserProvisioningProvider implements AuthenticationProvider {

    private static final Logger log = LoggerFactory.getLogger(KpiUserProvisioningProvider.class);

    /** Role default untuk karyawan biasa; sudah ada di app_role (role_id 3). */
    private static final String DEFAULT_ROLE = "USER";

    private final AppUserRepository userRepository;
    private final AppRoleRepository roleRepository;
    private final AppUserRoleRepository userRoleRepository;

    @Autowired(required = false)
    private LdapTemplate ldapTemplate;

    @Value("${app.ldap.user-dn-pattern:cn={0},o=users}")
    private String userDnPattern;

    @Value("${app.ldap.identity-attribute:}")
    private String identityAttribute;

    /** Atribut yang dipakai sebagai nama lengkap, berurutan sampai ada isinya. */
    @Value("${app.ldap.name-attributes:displayName,cn,sn}")
    private String nameAttributes;

    public KpiUserProvisioningProvider(AppUserRepository userRepository,
                                       AppRoleRepository roleRepository,
                                       AppUserRoleRepository userRoleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        // LDAP mati (mis. profil lokal) atau tidak berbasis atribut: tidak ada
        // yang bisa di-provision, biarkan platform menangani seperti biasa.
        if (ldapTemplate == null || identityAttribute == null || identityAttribute.trim().isEmpty()) {
            return null;
        }
        String typed = authentication.getName();
        Object credentials = authentication.getCredentials();
        if (typed == null || typed.isEmpty() || credentials == null) {
            return null;
        }

        // Sudah dikenal dengan nama yang diketik -> bukan login pertama.
        if (userRepository.findByUsername(typed).isPresent()) {
            return null;
        }

        try {
            provision(typed, credentials.toString());
        } catch (Exception e) {
            // Kredensial salah atau LDAP bermasalah bukan urusan provider ini:
            // platform akan menolaknya sebentar lagi dengan pesan yang benar.
            log.debug("Auto-provisioning dilewati untuk '{}': {}", typed, e.toString());
        }
        // SELALU mengalah: autentikasi sebenarnya milik platform.
        return null;
    }

    /**
     * Bind sebagai user, baca badge + nama, lalu pastikan baris app_user DAN
     * kaitan role-nya ada.
     *
     * <p>Sengaja TANPA {@code @Transactional}: method ini dipanggil dari dalam
     * kelas yang sama, jadi proxy Spring tidak akan pernah membungkusnya —
     * anotasinya hanya akan jadi janji palsu. Sebagai gantinya kedua langkah
     * dibuat idempoten dan keduanya SELALU dijalankan, sehingga provisioning
     * yang gagal separuh (user tercipta, role belum) sembuh sendiri pada login
     * berikutnya alih-alih meninggalkan akun tanpa menu selamanya.
     */
    private void provision(String typed, String password) throws Exception {
        String userDn = userDnPattern.replace("{0}", typed);
        String badge;
        String fullName;

        DirContext ctx = ldapTemplate.getContextSource().getContext(userDn, password);
        try {
            String[] wanted = wantedAttributes();
            Attributes attrs = ctx.getAttributes(userDn, wanted);
            badge = value(attrs, identityAttribute);
            if (badge == null) {
                throw new IllegalStateException(
                        "Entri LDAP " + userDn + " tidak punya atribut " + identityAttribute);
            }
            fullName = firstNonNull(attrs, nameAttributes.split(","));
        } finally {
            try {
                ctx.close();
            } catch (Exception ignored) {
                // menutup konteks yang gagal bukan alasan menggagalkan login
            }
        }

        // Bisa sudah ada karena login serentak, atau karena percobaan sebelumnya
        // berhasil membuat user tapi gagal mengaitkan role.
        AppUser user = userRepository.findByUsername(badge).orElse(null);
        boolean created = false;
        if (user == null) {
            user = new AppUser();
            user.setUsername(badge);
            user.setFullName(fullName == null ? badge : fullName);
            user.setAuthType("LDAP");
            user.setActiveFlag("Y");
            // password sengaja null: akun LDAP tidak boleh punya kata sandi lokal.
            user = userRepository.save(user);
            created = true;
        }

        // AppRoleRepository tidak punya findByRoleName; daftar role hanya
        // berisi beberapa baris, jadi menyaringnya di Java lebih murah daripada
        // menambah query turunan.
        AppRole role = null;
        for (AppRole r : roleRepository.findByActiveFlag("Y")) {
            if (DEFAULT_ROLE.equals(r.getRoleName())) {
                role = r;
                break;
            }
        }
        if (role == null) {
            // Tanpa role, user bisa login tapi tidak melihat menu apa pun —
            // gejala yang membingungkan, jadi dicatat dengan jelas.
            log.warn("Role '{}' tidak ada di app_role; {} dibiarkan tanpa role.", DEFAULT_ROLE, badge);
        } else if (!userRoleRepository.existsById(new AppUserRoleId(user.getUserId(), role.getRoleId()))) {
            AppUserRole link = new AppUserRole();
            link.setUser(user);
            link.setRole(role);
            userRoleRepository.save(link);
            log.info("Role {} dikaitkan ke badge {}", DEFAULT_ROLE, badge);
        }
        if (created) {
            log.info("Auto-provisioning app_user untuk badge {} (uid LDAP '{}')", badge, typed);
        }
    }

    private String[] wantedAttributes() {
        String[] names = nameAttributes.split(",");
        String[] wanted = new String[names.length + 1];
        wanted[0] = identityAttribute;
        for (int i = 0; i < names.length; i++) {
            wanted[i + 1] = names[i].trim();
        }
        return wanted;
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

    @Override
    public boolean supports(Class<?> authentication) {
        return org.springframework.security.authentication.UsernamePasswordAuthenticationToken.class
                .isAssignableFrom(authentication);
    }
}
