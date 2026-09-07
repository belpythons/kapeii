package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Port of kpi_db.upsert_doc / soft_delete_doc. One slot transaction:
 * SELECT ... FOR UPDATE -> copy the old row (blob included) into history ->
 * UPDATE/INSERT the doc -> write the OK audit row on the SAME connection ->
 * single commit. On error: rollback, write a RESULT='ERROR' audit row on a
 * SEPARATE connection, then throw KpiDbError.
 *
 * Concurrency mirror of _upload_sem: a BoundedSemaphore limits parallel large
 * upload bodies; a timeout yields KpiBusyError.
 */
@Service
public class KpiDocService {

    private final KpiDao dao;
    private final KpiAuditService audit;
    private final TransactionTemplate tx;
    private final Semaphore uploadSem;
    private final double uploadSemTimeoutSec;

    public KpiDocService(KpiDao dao, KpiAuditService audit, KpiProps props,
                         PlatformTransactionManager transactionManager) {
        this.dao = dao;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactionManager);
        this.uploadSem = new Semaphore(props.getMaxConcurrentUpload());
        this.uploadSemTimeoutSec = props.getUploadSemTimeout();
    }

    public static final class UpsertResult {
        public final long docId;
        public final String action;

        public UpsertResult(long docId, String action) {
            this.docId = docId;
            this.action = action;
        }
    }

    /**
     * upsert_doc(...). Returns (doc_id, 'UPLOAD'|'REPLACE'). Throws
     * KpiBusyError when the upload semaphore times out, KpiDbError on DB error.
     */
    public UpsertResult upsertDoc(int year, String target, int periodIndex, String periodLabel,
                                  String docName, String contentType, byte[] content,
                                  String actor, String ip, String ua) {
        try {
            if (!uploadSem.tryAcquire((long) (uploadSemTimeoutSec * 1000L), TimeUnit.MILLISECONDS)) {
                throw new KpiBusyError("Slot upload penuh (maksimum upload besar berjalan bersamaan) "
                        + "- timeout menunggu giliran. Ini batas RAM, bukan masalah data; coba lagi sesaat lagi.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KpiBusyError("Interrupted waiting for an upload slot.");
        }
        try {
            return doUpsert(year, target, periodIndex, periodLabel, docName, contentType, content,
                    actor, ip, ua);
        } finally {
            uploadSem.release();
        }
    }

    private UpsertResult doUpsert(int year, String target, int periodIndex, String periodLabel,
                                  String docName, String contentType, byte[] content,
                                  String actor, String ip, String ua) {
        final long size = content.length;
        final long[] docId = {0L};
        final String[] actionWord = {"UPLOAD"};
        try {
            tx.execute(status -> {
                Map<String, Object> slot = dao.slotForUpdate(year, target, periodIndex);
                String sha256 = sha256Hex(content);
                // Stage 8: the PDF bytes live in APP_FILE, one row per slot.
                // The KPI_DOC_T metadata row points at it via APP_FILE_ID.
                String newFileId = UUID.randomUUID().toString();
                if (slot != null) {
                    Long existingId = (Long) slot.get("DOC_ID");
                    String oldStatus = (String) slot.get("STATUS");
                    actionWord[0] = "A".equals(oldStatus) ? "REPLACE" : "UPLOAD";
                    // Archive the OLD row's bytes into history: for migrated
                    // slots the blob is in APP_FILE (DOC_FILE is NULL), so pull
                    // it back out before the history copy.
                    String oldAppFileId = (String) slot.get("APP_FILE_ID");
                    if (oldAppFileId != null) {
                        byte[] oldBytes = dao.getAppFileBytes(oldAppFileId);
                        if (oldBytes != null) {
                            slot.put("DOC_FILE", oldBytes);
                        }
                    }
                    // Mirror kpi_db.py upsert_doc: the history row keeps the OLD
                    // row's metadata (blob, name, dates...) but records the NEW
                    // period_label — the label the slot carries going forward.
                    slot.put("PERIOD_LABEL", periodLabel);
                    dao.insertHistory(slot, "U");
                    dao.insertAppFile(newFileId, "KPI_DOC:" + existingId, docName, contentType,
                            content, size);
                    dao.updateDoc(existingId, periodLabel, docName, contentType, size,
                            sha256, newFileId, actor);
                    // Superseded file row is now unreferenced — drop it (the old
                    // bytes are safe in history). FK still points at it until the
                    // update above, so this delete must come AFTER updateDoc.
                    if (oldAppFileId != null) {
                        dao.deleteAppFile(oldAppFileId);
                    }
                    docId[0] = existingId;
                } else {
                    long newId = dao.nextDocId();
                    dao.insertAppFile(newFileId, "KPI_DOC:" + newId, docName, contentType,
                            content, size);
                    dao.insertDoc(newId, year, target, periodIndex, periodLabel, docName,
                            contentType, size, sha256, newFileId, actor);
                    docId[0] = newId;
                }
                // audit OK on the SAME connection/pending transaction
                audit.log(actionWord[0], "OK", null, null, actor, ip, year, target, periodIndex,
                        docId[0], docName, size, null, ua);
                return null;
            });
            return new UpsertResult(docId[0], actionWord[0]);
        } catch (Exception e) {
            // rollback already happened (TransactionTemplate); audit ERROR on a
            // fresh separate connection, mirroring conn=None in kpi_db.py
            audit.log(actionWord[0], "ERROR", null, null, actor, ip, year, target, periodIndex,
                    docId[0], null, null, first4000(e), ua);
            throw new KpiDbError("upsert_doc gagal: " + e, e);
        }
    }

    /**
     * soft_delete_doc(doc_id,...). Returns false (no exception) when the doc
     * is missing or already status 'D'; true when a row was soft-deleted.
     */
    public boolean softDeleteDoc(long docId, String actor, String ip, String ua) {
        try {
            return tx.execute(status -> {
                Map<String, Object> row = dao.docForDelete(docId);
                if (row == null || "D".equals(row.get("STATUS"))) {
                    // nothing to change; commit cleanly releases the FOR UPDATE lock
                    return Boolean.FALSE;
                }
                // Archive the current bytes into history first. Post-migration
                // the blob is in APP_FILE (DOC_FILE is NULL), so read it back
                // before softDeleteRow clears the reference.
                String appFileId = (String) row.get("APP_FILE_ID");
                if (appFileId != null) {
                    byte[] b = dao.getAppFileBytes(appFileId);
                    if (b != null) {
                        row.put("DOC_FILE", b);
                    }
                }
                dao.insertHistory(row, "D");
                dao.softDeleteRow(docId, actor);
                // softDeleteRow nulled KPI_DOC_T.APP_FILE_ID, so the FK no longer
                // protects the APP_FILE row — remove it (history has the bytes).
                if (appFileId != null) {
                    dao.deleteAppFile(appFileId);
                }
                audit.log("DELETE", "OK", null, null, actor, ip,
                        (Integer) row.get("KPI_YEAR"), (String) row.get("TARGET_NAME"),
                        (Integer) row.get("PERIOD_INDEX"), docId, (String) row.get("DOC_NAME"),
                        (Long) row.get("DOC_SIZE"), null, ua);
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            audit.log("DELETE", "ERROR", null, null, actor, ip, null, null, null, docId,
                    null, null, first4000(e), ua);
            throw new KpiDbError("soft_delete_doc gagal: " + e, e);
        }
    }

    private static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest(data)) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String first4000(Throwable e) {
        String s = String.valueOf(e);
        return s.length() > 4000 ? s.substring(0, 4000) : s;
    }
}