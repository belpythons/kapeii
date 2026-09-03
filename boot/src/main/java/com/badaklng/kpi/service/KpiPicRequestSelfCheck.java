package com.badaklng.kpi.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Self-check untuk aturan persetujuan PIC.
 *
 * <p>Jalankan dengan assertion aktif:
 * <pre>java -ea -cp boot/target/classes com.badaklng.kpi.service.KpiPicRequestSelfCheck</pre>
 *
 * <p>Repo ini belum punya kerangka test, jadi pemeriksaannya ditulis sebagai
 * {@code main} ber-assert daripada menarik JUnit hanya untuk satu berkas.
 *
 * <p>Yang diperiksa hanya {@link KpiPicRequestService#resolveApproved} — bagian
 * yang murni logika dan paling mahal bila salah: form approve mengirim balik
 * nilai checkbox dari browser, jadi kalau penyaringannya bocor seseorang bisa
 * memberi dirinya penanggungan unit kerja mana pun. Sisi SQL-nya (hibah lintas
 * tahun dan idempotensinya) diverifikasi lewat sql/90_check_pic_idempotent.sql
 * karena bentuknya Oracle-spesifik dan tidak bisa dijalankan tanpa database.
 */
public final class KpiPicRequestSelfCheck {

    private KpiPicRequestSelfCheck() {
    }

    public static void main(String[] args) {
        Set<String> requested = set("TECHNOLOGY", "IT Section");

        // Admin menyetujui apa adanya.
        assertEquals(set("TECHNOLOGY", "IT Section"),
                KpiPicRequestService.resolveApproved(requested, Arrays.asList("TECHNOLOGY", "IT Section")),
                "menyetujui seluruh yang diajukan");

        // Admin meng-uncheck salah satu -> hanya sisanya yang disetujui.
        assertEquals(set("TECHNOLOGY"),
                KpiPicRequestService.resolveApproved(requested, Collections.singletonList("TECHNOLOGY")),
                "admin boleh mengurangi");

        // Target yang TIDAK diajukan user disaring, bukan diberikan. Ini
        // pertahanan terhadap HTML yang disunting sebelum submit.
        assertEquals(set("TECHNOLOGY"),
                KpiPicRequestService.resolveApproved(requested,
                        Arrays.asList("TECHNOLOGY", "PRESIDENT DIRECTOR & CEO")),
                "target selundupan diabaikan");

        // Tidak ada yang tersisa -> ditolak, bukan menyetujui nol unit kerja.
        assertThrows(requested, Collections.singletonList("PRESIDENT DIRECTOR & CEO"),
                "semua pilihan di luar pengajuan");
        assertThrows(requested, Collections.<String>emptyList(), "daftar kosong");
        assertThrows(requested, null, "daftar null");

        System.out.println("KpiPicRequestSelfCheck: 6 pemeriksaan lulus.");
    }

    private static Set<String> set(String... values) {
        return new LinkedHashSet<String>(Arrays.asList(values));
    }

    private static void assertEquals(Set<String> expected, Set<String> actual, String what) {
        assert expected.equals(actual) : what + " -- diharapkan " + expected + ", didapat " + actual;
    }

    private static void assertThrows(Set<String> requested, java.util.Collection<String> selected,
                                     String what) {
        boolean threw = false;
        try {
            KpiPicRequestService.resolveApproved(requested, selected);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : what + " -- seharusnya ditolak, tapi lolos";
    }
}
