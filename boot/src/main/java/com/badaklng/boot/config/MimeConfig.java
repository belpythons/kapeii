package com.badaklng.boot.config;

import org.springframework.boot.web.servlet.server.ConfigurableServletWebServerFactory;
import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.stereotype.Component;

/**
 * Mendaftarkan tipe MIME untuk berkas {@code .mjs}.
 *
 * <p>PDF.js 4.x mengirimkan viewer-nya sebagai ES module ({@code viewer.mjs},
 * {@code pdf.mjs}, {@code pdf.worker.mjs}). Daftar MIME bawaan Spring Boot
 * belum mengenal ekstensi itu, sehingga berkasnya disajikan sebagai
 * {@code application/octet-stream} — dan setiap browser modern MENOLAK
 * menjalankan module script dengan tipe MIME yang salah. Akibatnya viewer
 * gagal dimuat tanpa pesan yang jelas selain error di console.
 *
 * <p>Diperbaiki di sini, bukan dengan mengganti nama berkas {@code .mjs} menjadi
 * {@code .js} di dalam {@code static/vendor/pdfjs/}: menyunting pohon vendor
 * berarti 14 rujukan lintas berkas harus ikut diubah dan salinannya menyimpang
 * dari rilis resmi, sehingga memutakhirkan PDF.js tidak lagi cukup dengan
 * mengekstrak ulang zip-nya.
 *
 * <p>Berfungsi karena {@code ResourceHttpRequestHandler} menanyakan
 * {@code ServletContext.getMimeType()} lebih dulu sebelum menebak sendiri.
 */
@Component
public class MimeConfig implements WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> {

    @Override
    public void customize(ConfigurableServletWebServerFactory factory) {
        MimeMappings mappings = new MimeMappings(MimeMappings.DEFAULT);
        mappings.add("mjs", "text/javascript");
        factory.setMimeMappings(mappings);
    }
}
