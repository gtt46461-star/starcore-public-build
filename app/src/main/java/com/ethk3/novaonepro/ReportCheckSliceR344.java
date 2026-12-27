package com.ethk3.novaonepro;

import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;

/** Private, snapshot-bound prefix of completed checks. Only the normal publication owner emits a report. */
final class ReportCheckSliceR344 implements Closeable {
    static final long CHECK_MS = 20_000L;
    static final long SLICE_MS = 180_000L;
    static final String YIELD = "REPORT_CHECK_SLICE_SAVED";
    private final ReportReadContextCP4 context;
    private final java.util.function.LongSupplier clock;
    private final File directory, head, spool;
    private final String identity, nonce;
    private final FileOutputStream fd;
    private final Writer writer;
    private ReportArchiveVerifierCP12.LineReader previous;
    private int remaining, completed, executed;
    private long started;
    private String restoredGeneration;
    private String retryId;
    private int retries;
    private int lastAuditSection = -1;
    private long lastWindowPages;

    static final class OutputFailure extends RuntimeException {
        OutputFailure(IOException cause) { super("REPORT_CHECKPOINT_WRITE_FAILED",cause); }
    }

    // Input SQL errors may be catalogued and later checks can run. A failed
    // report sink must return to the existing export and recovery owner instead.
    static void requireOutput(Throwable failure) throws IOException {
        for (int depth=0; failure!=null && depth<16; depth++,failure=failure.getCause()) {
            if (failure instanceof StorageBudgetR31.Rejected)
                throw (StorageBudgetR31.Rejected)failure;
            if (failure instanceof OutputFailure) throw (IOException)failure.getCause();
            if (failure instanceof android.system.ErrnoException &&
                    ((android.system.ErrnoException)failure).errno==android.system.OsConstants.ENOSPC)
                throw new IOException("REPORT_STORAGE_FULL",failure);
            if (failure==failure.getCause()) break;
        }
    }

    // Each sealed section belongs to this immutable job, release and query implementation.
    // Retain the ordered contents (or the renderer's checked content-addressed reference).
    static String auditSection(ReportReadContextCP4 ctx, int section, ReportReadContextCP4.Factory<String> read) {
        ctx.checkpoint();
        ctx.currentAuditSection = section;
        ctx.checkStep("RSEC-018_AUDIT_" + section);
        String key = ctx.checkSliceIdentity()+"|RSEC-018|AUDIT_14_V1|"+section;
        try {
            File member = ReportArchiveVerifierCP12.inside(ctx.jobDirectory(), "audit-018-"+section+".json");
            if (member.exists() || new File(member.getPath()+".bak").exists()) {
                JSONObject saved = new JSONObject(ReportJobJournalCP12.readAtomic(member, 1024 * 1024));
                if (!key.equals(saved.getString("key"))) throw new IOException("AUDIT_CURSOR_SCOPE");
                String body = saved.getString("body");
                if (!V51ChecksumEngine.sha256(key+"|"+body).equals(saved.getString("sha256")))
                    throw new IOException("AUDIT_CURSOR_CHECKSUM");
                JSONObject content = new JSONObject(body);
                org.json.JSONArray failures = content.getJSONArray("sources");
                for (int n=0; n<failures.length(); n++) {
                    JSONObject failure = failures.getJSONObject(n);
                    if ("TRUNCATED".equals(failure.optString("sourceQueryStatus"))) {
                        ctx.restoreOmittedFailures(Integer.parseInt(failure.getString("reason")));
                    } else ctx.recordSourceFailureR341(failure.getString("sourceId"),failure.getString("reason"));
                }
                return content.getString("text");
            }
            long start=SystemClock.elapsedRealtime();
            String text = read.create();
            ctx.checkpoint();
            String body = new JSONObject().put("text",text).put("elapsedMs",SystemClock.elapsedRealtime()-start)
                .put("acceptanceWindow",section==2 ? ctx.acceptanceWindowInput : null)
                .put("sources",new org.json.JSONArray(ctx.sourceFailuresR341())).toString();
            JSONObject saved = new JSONObject().put("key",key).put("body",body)
                .put("sha256",V51ChecksumEngine.sha256(key+"|"+body));
            try { ReportJobJournalCP12.writeAtomic(member,saved.toString()); }
            catch (IOException error) { throw new OutputFailure(error); }
            return text;
        } catch (IOException | JSONException problem) {
            throw new ReportReadContextCP4.ReportReadFailureCP4("REPORT_AUDIT_CURSOR_INVALID",problem);
        }
    }

    boolean retryAfterTimeout(String id) throws IOException {
        if (!id.equals(retryId)) { retryId=id; retries=0; }
        // A 20s attempt gets one retry. Renew only on a new section or
        // after a strictly later verified checkpoint on this same snapshot.
        if ("RSEC-018".equals(id) && (context.currentAuditSection > lastAuditSection ||
                context.currentAuditSection == 2 && lastAuditSection == 2 &&
                context.auditWindowPages > lastWindowPages)) {
            lastAuditSection=context.currentAuditSection;
            lastWindowPages=context.auditWindowPages;
            retries=0;
        }
        if (retries >= 1) return false;
        retries++;
        try { seal(); } catch (JSONException problem) { throw new IOException("REPORT_SLICE_RETRY",problem); }
        return true;
    }

    ReportCheckSliceR344(ReportReadContextCP4 context) throws IOException {
        this(context,SystemClock::elapsedRealtime);
    }
    ReportCheckSliceR344(ReportReadContextCP4 context, java.util.function.LongSupplier clock) throws IOException {
        this.context = context;
        this.clock = clock;
        directory = context.jobDirectory();
        identity = context.checkSliceIdentity();
        head = ReportArchiveVerifierCP12.inside(directory, "check-slice.json");
        nonce = UUID.randomUUID().toString();
        spool = member(nonce, ".rows");
        if (!spool.createNewFile()) throw new IOException("REPORT_SLICE_EXCLUSIVE");
        fd = new FileOutputStream(spool);
        writer = new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(spool, fd, null), StandardCharsets.UTF_8));
        try {
            File provisional = ReportArchiveVerifierCP12.inside(directory,"render-artifacts.jsonl");
            if (provisional.exists() && !provisional.delete()) throw new IOException("REPORT_SLICE_PROVISIONAL_MANIFEST");
            if (head.exists()) restore(new JSONObject(ReportJobJournalCP12.readAtomic(head, 8192)));
        } catch (IOException | RuntimeException | JSONException failure) {
            try { close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw new IOException("REPORT_CHECK_SLICE_OPEN",failure);
        }
    }

    private File member(String generation, String suffix) throws IOException {
        if (!generation.matches("[0-9a-f-]{36}")) throw new IOException("REPORT_SLICE_GENERATION");
        return ReportArchiveVerifierCP12.inside(directory, "check-slice-"+generation+suffix);
    }
    private String hash(File file) throws IOException {
        try { return ReportArchiveCP4.hash(file, () -> { context.checkpoint(); return true; }); }
        catch (RuntimeException | IOException failure) { throw failure; }
        catch (Exception failure) { throw new IOException("REPORT_SLICE_HASH", failure); }
    }

    private void restore(JSONObject receipt) throws IOException, JSONException {
        if (!identity.equals(receipt.getString("identity"))) return;
        String gen = receipt.getString("generation");
        File rows = member(gen, ".rows");
        remaining = receipt.getInt("completed");
        retryId = receipt.optString("retryId",null);
        retries = receipt.optInt("retries",0);
        lastAuditSection = receipt.optInt("auditSection",-1);
        lastWindowPages = receipt.optLong("windowPages",0);
        if (lastWindowPages<0 || lastAuditSection < -1 || lastAuditSection >= 14 || retries < 0 || retries > 1 || (retries > 0 && (retryId == null || !retryId.matches("RSEC-[0-9]{3}"))))
            throw new IOException("REPORT_SLICE_RETRY_IDENTITY");
        if (remaining < (retries > 0 ? 0 : 1) || remaining > 96 || !hash(rows).equals(receipt.getString("rowsSha256")))
            throw new IOException("REPORT_SLICE_PREFIX_IDENTITY");
        if (receipt.has("renderSha256")) {
            File refs = member(gen, ".renders");
            if (!hash(refs).equals(receipt.getString("renderSha256"))) throw new IOException("REPORT_SLICE_RENDER_MANIFEST");
            java.util.Set<String> verified = new java.util.HashSet<>();
            try (ReportArchiveVerifierCP12.LineReader reader = lines(refs)) {
                byte[] raw;
                while ((raw=reader.next()) != null) {
                    JSONObject ref=json(raw);
                    String name=ref.getString("name"), digest=ref.getString("sha256");
                    if (!digest.matches("[0-9a-f]{64}") || !name.equals("report-text-"+digest+".txt") || !name.equals(ref.getString("path")))
                        throw new IOException("REPORT_SLICE_RENDER_REF");
                    File artifact=ReportArchiveVerifierCP12.inside(directory,name);
                    boolean newBody = !verified.contains(digest);
                    if (!artifact.isFile() || artifact.length()!=ref.getLong("bytes") || newBody && !digest.equals(hash(artifact)))
                        throw new IOException("REPORT_SLICE_RENDER_IDENTITY");
                    if (newBody) {
                        context.recordTextArtifact(artifact,digest,artifact.length());
                        verified.add(digest);
                    }
                }
            }
        }
        previous=lines(rows);
        restoredGeneration=gen;
    }

    private static ReportArchiveVerifierCP12.LineReader lines(File file) throws IOException {
        return new ReportArchiveVerifierCP12.LineReader(new FileInputStream(file),131072);
    }
    private static JSONObject json(byte[] bytes) throws JSONException {
        return new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    }

    JSONObject next(String checkId) throws IOException {
        context.checkpoint();
        try {
            if (remaining > 0) {
                byte[] raw=previous.next();
                if (raw==null) throw new IOException("REPORT_SLICE_SHORT_PREFIX");
                JSONObject row=json(raw);
                if (!"check_result".equals(row.getString("kind")) || !checkId.equals(row.getString("id")))
                    throw new IOException("REPORT_SLICE_CHECK_SEQUENCE");
                remaining--;
                return row;
            }
            restoreFailures();
            long now=clock.getAsLong();
            if (executed>0 && now-started>=SLICE_MS) {
                seal();
                started=now;
            }
            if (executed==0) started=now;
            executed++;
            return null;
        } catch (JSONException error) { throw new IOException("REPORT_SLICE_FORMAT",error); }
    }

    private void restoreFailures() throws IOException, JSONException {
        if (previous == null) return;
        byte[] raw;
        while ((raw = previous.next()) != null) {
            JSONObject source = json(raw);
            if (source.has("omitted")) context.restoreOmittedFailures(source.getInt("omitted"));
            else context.recordSourceFailureR341(source.getString("sourceId"), source.getString("reason"));
        }
        previous.close();
        previous = null;
    }

    void finishCatalog() throws IOException {
        if (remaining != 0 || completed != 96) throw new IOException("REPORT_SLICE_CATALOG_COUNT");
        try {
            restoreFailures();
            if (executed > 0) seal();
        } catch (JSONException error) {
            throw new IOException("REPORT_SLICE_FORMAT", error);
        }
    }

    void append(String line) throws IOException {
        writer.write(line);
        writer.write('\n');
        completed++;
    }
    private void seal() throws IOException, JSONException {
        // The active spool stays appendable. Publish a separate immutable generation before
        // continuing on the same SQLite read handle, including across local check retries.
        writer.flush();
        String generation = UUID.randomUUID().toString();
        File rows = member(generation, ".rows"), renders = member(generation, ".renders");
        boolean published = false;
        try {
            try (FileOutputStream output = new FileOutputStream(rows);
                 OutputStream reserved = ReportIoR31.protect(rows, output, null)) {
                copyTo(spool, reserved);
                Writer footer = new OutputStreamWriter(reserved, StandardCharsets.UTF_8);
                for (Map<String,Object> source : context.sourceFailuresR341()) {
                    JSONObject row = new JSONObject();
                    if ("TRUNCATED".equals(source.get("sourceQueryStatus")))
                        row.put("omitted", Integer.parseInt(String.valueOf(source.get("reason"))));
                    else row.put("sourceId",source.get("sourceId")).put("reason",source.get("reason"));
                    footer.write(row.toString());
                    footer.write('\n');
                }
                footer.flush();
                output.getFD().sync();
            }
            JSONObject receipt = new JSONObject().put("identity",identity).put("generation",generation)
                    .put("completed",completed).put("rowsSha256",hash(rows));
            if (retries > 0) receipt.put("retryId",retryId).put("retries",retries).put("auditSection",lastAuditSection).put("windowPages",lastWindowPages);
            context.flushArtifacts();
            File refs=ReportArchiveVerifierCP12.inside(directory,"render-artifacts.jsonl");
            if (refs.isFile()) {
                try (FileOutputStream output = new FileOutputStream(renders);
                     OutputStream reserved = ReportIoR31.protect(renders,output,null)) {
                    copyTo(refs,reserved);
                    reserved.flush();
                    output.getFD().sync();
                }
                receipt.put("renderSha256",hash(renders));
            }
            context.checkpoint();
            ReportJobJournalCP12.writeAtomic(head,receipt.toString());
            published=true;
            if (restoredGeneration!=null) {
                member(restoredGeneration,".rows").delete();
                member(restoredGeneration,".renders").delete();
            }
            restoredGeneration=generation;
        } finally {
            if (!published) {
                rows.delete();
                renders.delete();
            }
        }
    }

    private void copyTo(File source, OutputStream destination) throws IOException {
        try (InputStream input = new FileInputStream(source)) {
            byte[] buffer = new byte[16384];
            for (int count; (count=input.read(buffer))!=-1;) {
                context.checkpoint();
                destination.write(buffer,0,count);
            }
        }
    }

    public void close() throws IOException {
        try { writer.close(); }
        finally {
            try { if (previous!=null) previous.close(); }
            finally {
                spool.delete();
            }
        }
    }
}
