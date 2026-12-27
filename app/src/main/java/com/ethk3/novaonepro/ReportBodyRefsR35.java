package com.ethk3.novaonepro;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/** Resolve CP12 text references independently of the catalog line and the ZIP manifest. */
final class ReportBodyRefsR35 {
    static final String RECEIPT_KEY = "reportTextSetSha256R35";
    private static final String LABEL = ReportTextCP12.REF_BEGIN.substring(1);
    private static final Pattern TOKEN = Pattern.compile(Pattern.quote(ReportTextCP12.REF_BEGIN)
            + "report-text-([0-9a-f]{64})[.]txt[|]\\1[|]([1-9][0-9]{0,18})" + ReportTextCP12.REF_END);
    private final TreeMap<String, Long> lengths = new TreeMap<>();

    static final class Reference {
        final String name, hash;
        final long bytes;

        Reference(String hash, long bytes) {
            this.hash = hash;
            this.name = nameOf(hash);
            this.bytes = bytes;
        }

        String location(String id) {
            return "正文附件 " + id + " " + name + " " + bytes + " 字节\n";
        }

        /** Hash and decode the very same bytes, in bounded blocks. */
        void verify(File directory, ReportNativeCP4.Control control) throws Exception {
            File file = ReportArchiveVerifierCP12.inside(directory, name);
            require(file.isFile() && file.length() == bytes, "SIZE");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            boolean meaningful = false;
            char[] buffer = new char[8192];
            try (Reader reader = new InputStreamReader(
                    new DigestInputStream(new FileInputStream(file), digest), StandardCharsets.UTF_8.newDecoder())) {
                int n;
                while ((n = reader.read(buffer)) >= 0) {
                    checkpoint(control);
                    for (int i = 0; !meaningful && i < n; i++)
                        meaningful = buffer[i] > ' ' && !Character.isWhitespace(buffer[i]) && !Character.isSpaceChar(buffer[i]);
                }
            }
            require(meaningful && hash.equals(ReportArchiveCP4.hex(digest.digest())), "CONTENT");
        }
    }

    static List<Reference> parse(String body) throws IOException {
        if (body.indexOf(LABEL) < 0 && body.indexOf(ReportTextCP12.REF_END) < 0) return Collections.emptyList();
        List<Reference> refs = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(body);
        for (int at = 0; at < body.length();) {
            int start = body.indexOf(ReportTextCP12.REF_END, at);
            int label = body.indexOf(LABEL, at);
            if (start < 0 && label < 0) break;
            require(start >= 0 && label == start + 1 && matcher.region(start, body.length()).lookingAt(), "TOKEN");
            try {
                refs.add(new Reference(matcher.group(1), Long.parseLong(matcher.group(2))));
            } catch (NumberFormatException overflow) {
                throw new IOException("REPORT_REFERENCE_LENGTH", overflow);
            }
            at = matcher.end();
        }
        return refs;
    }

    void observe(String name, long bytes, String hash) throws IOException {
        require(bytes > 0 && hash.matches("[0-9a-f]{64}") && name.equals(nameOf(hash)), "IDENTITY");
        Long old = lengths.put(hash, bytes);
        require((old == null || old.longValue() == bytes) && lengths.size() <= 200000, "CONFLICT");
    }

    void collect(String body) throws IOException {
        for (Reference r : parse(body)) observe(r.name, r.bytes, r.hash);
    }

    /** Include render-only members too. One original can support several distinct diagnostics. */
    String freeze(File directory, ReportNativeCP4.Control control) throws Exception {
        File plan = ReportArchiveVerifierCP12.inside(directory, "render-artifacts.jsonl");
        ReportBodyRefsR35 all = new ReportBodyRefsR35();
        if (plan.exists()) {
            try (ReportArchiveVerifierCP12.LineReader in = new ReportArchiveVerifierCP12.LineReader(
                    new FileInputStream(plan), ReportMemberPlanCP12.LINE_LIMIT)) {
                byte[] line;
                while ((line = in.next()) != null) {
                    checkpoint(control);
                    JSONObject row = new JSONObject(new String(line, StandardCharsets.UTF_8));
                    String name = row.getString("name");
                    Object size = row.get("bytes");
                    require(name.equals(row.get("path")) && (size instanceof Integer || size instanceof Long), "PLAN");
                    all.observe(name, ((Number) size).longValue(), row.getString("sha256"));
                }
            }
        }
        require(all.lengths.entrySet().containsAll(lengths.entrySet()), "UNPLANNED");
        return all.digest();
    }

    String digest() throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (Map.Entry<String, Long> entry : lengths.entrySet()) {
            String line = entry.getKey() + " " + entry.getValue() + "\n";
            digest.update(line.getBytes(StandardCharsets.UTF_8));
        }
        return ReportArchiveCP4.hex(digest.digest());
    }

    private static String nameOf(String hash) { return "report-text-" + hash + ".txt"; }
    private static void require(boolean condition, String reason) throws IOException {
        if (!condition) throw new IOException("REPORT_REFERENCE_" + reason);
    }
    private static void checkpoint(ReportNativeCP4.Control control) throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted() || !control.shouldContinue())
            throw new InterruptedIOException("REPORT_CANCELLED");
    }
}
