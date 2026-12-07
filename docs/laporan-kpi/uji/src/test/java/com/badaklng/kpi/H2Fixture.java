package com.badaklng.kpi;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;

/**
 * Menyalin snapshot data lokal (local/data/kpi.mv.db.clean) ke direktori sementara;
 * berkas asli tidak disentuh.
 */
public final class H2Fixture implements AutoCloseable {
    public final Path dir;
    public final JdbcTemplate jdbc;

    public H2Fixture() throws IOException {
        Path snapshot = resolveSnapshot();
        dir = Files.createTempDirectory("kpi-uji-");
        Files.copy(snapshot, dir.resolve("kpi.mv.db"), StandardCopyOption.REPLACE_EXISTING);
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:file:" + dir.resolve("kpi").toString().replace('\\', '/')
                        + ";MODE=Oracle;DATABASE_TO_UPPER=TRUE;DEFAULT_NULL_ORDERING=HIGH");
        ds.setUsername("sa");
        ds.setPassword("");
        jdbc = new JdbcTemplate(ds);
    }

    private static Path resolveSnapshot() {
        String custom = System.getProperty("kpi.snapshot");
        if (custom != null && !custom.isBlank()) {
            Path p = Paths.get(custom).toAbsolutePath().normalize();
            if (Files.exists(p)) return p;
        }
        Path[] candidates = {
                Paths.get("local/data/kpi.mv.db.clean"),
                Paths.get("../local/data/kpi.mv.db.clean"),
                Paths.get("../../../local/data/kpi.mv.db.clean")
        };
        for (Path c : candidates) {
            Path norm = c.toAbsolutePath().normalize();
            if (Files.exists(norm)) return norm;
        }
        throw new IllegalStateException("Snapshot kpi.mv.db.clean tidak ditemukan.");
    }

    @Override
    public void close() throws IOException {
        try {
            jdbc.execute("SHUTDOWN");
        } catch (Exception ignored) {
            // basis data sudah tertutup
        }
        try (var s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }
}
