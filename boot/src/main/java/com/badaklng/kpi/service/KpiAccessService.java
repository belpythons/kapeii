package com.badaklng.kpi.service;

import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.platform.security.SecurityUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Pengganti KpiAuthService milik portal 8117.
 *
 * <p>Portal lama memakai "badge-only auth": nomor badge dikirim sebagai field
 * form dan dipercaya apa adanya. Di sini identitas SELALU diambil dari
 * SecurityContext — nomor badge tidak pernah lagi datang dari request, sehingga
 * seorang PIC tidak bisa mengunggah atas nama PIC lain hanya dengan mengganti
 * satu field. app_user.username memang berisi nomor badge (atribut LDAP
 * badgeNumber), jadi nilainya identik dengan KPI_ACL_USER_T.USERNAME.
 *
 * <p>Hak per department/section tetap dibaca dari KPI_ACL_TARGET_T yang sudah
 * ada — tabel yang sama yang dipakai portal 8117, sehingga PIC yang disetujui
 * di sini langsung berlaku di sana.
 *
 * <p>Fail closed: bila DB error, {@link KpiDao#aclCan} mengembalikan false dan
 * tombol menghilang. Gating harus menyembunyikan, tidak pernah membocorkan.
 */
@Service
public class KpiAccessService {

    private final KpiDao dao;

    public KpiAccessService(KpiDao dao) {
        this.dao = dao;
    }

    /** Nomor badge user yang sedang login; "SYSTEM" di luar konteks web. */
    public String currentUsername() {
        return SecurityUtils.getCurrentUsername();
    }

    /** ADMIN dan SYSADM melewati seluruh pembatasan per-target. */
    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String r = ga.getAuthority();
            if ("ROLE_ADMIN".equals(r) || "ROLE_SYSADM".equals(r)) {
                return true;
            }
        }
        return false;
    }

    public boolean canUpload(String targetName, int year) {
        return isAdmin() || dao.aclCan(currentUsername(), year, targetName, "UPLOAD");
    }

    public boolean canDelete(String targetName, int year) {
        return isAdmin() || dao.aclCan(currentUsername(), year, targetName, "DELETE");
    }

    /**
     * Department/section yang menjadi tanggung jawab user pada satu tahun.
     * Kosong berarti user belum punya penanggungan sama sekali — inilah yang
     * memicu blank state "silakan request PIC" di halaman Upload File.
     *
     * <p>Untuk admin sengaja TIDAK mengembalikan seluruh target: pemanggilnya
     * yang memutuskan, karena "semua target" bentuknya pohon KPI_TARGET_T,
     * bukan daftar ACL.
     */
    public List<String> myTargets(int year) {
        List<String> t = dao.aclTargets(currentUsername(), year);
        return t == null ? new ArrayList<String>() : t;
    }
}
