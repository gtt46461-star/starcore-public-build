package com.ethk3.novaonepro;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Source-aware raw draw resolver. Conflicting permutations are quarantined, never last-write-wins. */
public final class DrawCanonicalizerR811 {
    private final Map<String, List<Observation>> byIssue = new HashMap<String, List<Observation>>();

    public synchronized Resolution observeRaw(String source, String rawPayload, Models.Draw draw) {
        if (draw == null || !draw.isValid()) return new Resolution("INVALID_RAW_DRAW", null, true, "");
        String issue = safe(draw.issue), drawHash = DrawHashR36.sha256V2(draw);
        String rawHash = V51ChecksumEngine.sha256(safe(rawPayload));
        List<Observation> rows = byIssue.get(issue); if (rows == null) { rows = new ArrayList<Observation>(); byIssue.put(issue, rows); }
        for (int i = 0; i < rows.size(); i++) {
            Observation old = rows.get(i);
            if (old.source.equals(safe(source)) && old.rawHash.equals(rawHash)) return resolve(issue);
        }
        rows.add(new Observation(safe(source), rawHash, drawHash, copy(draw), TimeSourceR811.wallNowMs()));
        return resolve(issue);
    }

    /** Durable overload used by API/draw storage. The raw payload itself is never duplicated. */
    public Resolution observeRaw(
            final DbStore store,
            String endpointId,
            String rawPayload,
            Models.Draw draw) {
        if (store == null || draw == null || !draw.isValid())
            return new Resolution("INVALID_RAW_DRAW", null, true, "");
        final Models.Draw frozen = copy(draw);
        frozen.sourceLine = safe(endpointId);
        frozen.rawJson = safe(rawPayload);
        PersistenceDecision decision =
                store.coordinatorR36()
                        .runWrite(
                                "R811_DRAW_CANONICALIZE",
                                new DatabaseCoordinator.WriteCallable<PersistenceDecision>() {
                                    public PersistenceDecision call(SQLiteDatabase db) {
                                        return observeWithinWrite(db, frozen);
                                    }
                                },
                                PersistenceDecision.invalid("WRITE_FAILED"));
        return new Resolution(
                decision.status,
                decision.confirmed ? copy(frozen) : null,
                decision.conflict,
                decision.evidenceHash);
    }

    static PersistenceDecision observeWithinWrite(SQLiteDatabase db, Models.Draw draw) {
        if (db == null || draw == null || !draw.isValid())
            return PersistenceDecision.invalid("INVALID_RAW_DRAW");
        String issue = safe(draw.issue);
        String source = safe(draw.sourceLine);
        if (source.length() == 0) source = "UNKNOWN_ENDPOINT";
        String rawHash = V51ChecksumEngine.sha256(safe(draw.rawJson));
        String drawHash = DrawHashR36.sha256V2(draw);
        long observedAt = draw.fetchTime > 0L ? draw.fetchTime : TimeSourceR811.wallNowMs();
        String provenanceId =
                V51ChecksumEngine.sha256(
                        "R811_DRAW_PROVENANCE|"
                                + issue
                                + '|'
                                + source
                                + '|'
                                + rawHash
                                + '|'
                                + drawHash);
        // An HTTP poll has its own immutable request and two binding events, even
        // when it proves the same draw again. Avoid re-importing that source twice.
        // Every poll still examines ALL permutations below, including new disputes.
        if (!retainExistingProvenance(db, draw, source, rawHash, drawHash, provenanceId)) {
            ContentValues provenance = new ContentValues();
            provenance.put("provenance_id", provenanceId);
            provenance.put("endpoint_id", source);
            provenance.put("request_at", observedAt);
            provenance.put("response_at", observedAt);
            provenance.put("result_code", "PARSED_OK");
            provenance.put("raw_payload_sha256", rawHash);
            provenance.put("parsed_issue", issue);
            provenance.put("permutation", draw.numbersText());
            provenance.put("server_open_time", draw.openTime);
            provenance.put("parser_version", "R815_DRAW_CANONICALIZER_V2");
            provenance.put("source_line", source);
            provenance.put("draw_hash", drawHash);
            provenance.put("observed_at", observedAt);
            db.insertWithOnConflict(
                    DbHelper.TABLE_R811_DRAW_PROVENANCE,
                    null,
                    provenance,
                    SQLiteDatabase.CONFLICT_IGNORE);
        }

        Cursor cursor = null;
        Set<String> hashes = new LinkedHashSet<String>();
        StringBuilder evidence = new StringBuilder();
        int sourceCount = 0;
        boolean found=false;
        // The first version of an issue normally has exactly one source.
        // Match the stored tuple, including the original permutation bytes.
        // Any mismatch or second row requires the full ordered conflict scan.
        String permutation=draw.numbersText();
        if(db.inTransaction()&&singleSourceWithinWrite(db,issue,source,rawHash,drawHash,permutation,provenanceId)
                &&drawHash.equals(hashFromPermutation(issue,permutation))){
            sourceCount=1;
            found=true;
            hashes.add(drawHash);
            evidence.append(source).append(':').append(drawHash).append(':').append(rawHash);
        }else try {
            cursor =
                    db.rawQuery(
                            "SELECT source_line,draw_hash,raw_payload_sha256,permutation,provenance_id FROM "
                                    + DbHelper.TABLE_R811_DRAW_PROVENANCE
                                    + " WHERE parsed_issue=? ORDER BY observed_at,source_line,provenance_id",
                            new String[] {issue});
            while (cursor.moveToNext()) {
                if (sourceCount++ > 0) evidence.append('|');
                String observedHash = hashFromPermutation(issue, cursor.getString(3));
                // INSERT OR IGNORE is not a receipt. Recompute the permutation
                // from the persisted bytes and require the exact source tuple.
                if(provenanceId.equals(cursor.getString(4))&&drawHash.equals(observedHash)
                        &&drawHash.equals(cursor.getString(1))&&source.equals(safe(cursor.getString(0)))
                        &&rawHash.equals(cursor.getString(2)))found=true;
                hashes.add(observedHash);
                evidence.append(safe(cursor.getString(0)))
                        .append(':')
                        .append(observedHash)
                        .append(':')
                        .append(safe(cursor.getString(2)));
            }
        } finally {
            if (cursor != null) cursor.close();
        }
        boolean conflict = hashes.size() > 1;
        // A real conflict must still persist its hard block and revocation.
        if(!conflict&&!found)throw new IllegalStateException("DRAW_PROVENANCE_NOT_DURABLE");
        String evidenceHash = V51ChecksumEngine.sha256(evidence.toString());
        ContentValues canonical = new ContentValues();
        canonical.put("target_issue", issue);
        String status=conflict?"DRAW_CONFLICT_HARD_BLOCK":"CONFIRMED_CANONICAL_DRAW";
        String acceptedHash=conflict?"":drawHash;
        canonical.put("status",status);
        canonical.put("canonical_draw_hash",acceptedHash);
        canonical.put("evidence_hash", evidenceHash);
        canonical.put("source_count", sourceCount);
        canonical.put("conflict_count", Math.max(0, hashes.size() - 1));
        canonical.put("updated_at", TimeSourceR811.wallNowMs());
        // A repeated provider response is not a new canonical state. REPLACE
        // allocated a new rowid on every poll and invalidated retention generations
        // even when all provenance was unchanged. Keep the existing row identity;
        // updated_at now records an evidence/state change, not a polling heartbeat.
        // Classify the exact current row with one scalar; never replace a
        // matching identity. Missing (0) and changed (1) stay distinct.
        long previous=android.database.DatabaseUtils.longForQuery(db,
                "SELECT COALESCE((SELECT CASE WHEN status=? COLLATE BINARY AND canonical_draw_hash=? COLLATE BINARY"
                        +" AND evidence_hash=? COLLATE BINARY AND source_count=CAST(? AS INTEGER)"
                        +" AND conflict_count=CAST(? AS INTEGER) THEN 2 ELSE 1 END FROM "
                        +DbHelper.TABLE_R811_DRAW_CANONICAL+" WHERE target_issue=? LIMIT 1),0)",
                new String[]{status,acceptedHash,evidenceHash,
                        Integer.toString(sourceCount),Integer.toString(Math.max(0,hashes.size()-1)),issue});
        boolean present=previous!=0,unchanged=previous==2;
        if(!present)db.insertOrThrow(DbHelper.TABLE_R811_DRAW_CANONICAL,null,canonical);
        else if(!unchanged&&db.update(DbHelper.TABLE_R811_DRAW_CANONICAL,canonical,
                "target_issue=?",new String[]{issue})!=1)
            throw new IllegalStateException("DRAW_CANONICAL_UPDATE_CARDINALITY");
        if (conflict) hardBlock(db, issue, evidenceHash);
        if (conflict) SettlementEngine.revokeCertificatesForDrawWithinR30(db,issue,"CANONICAL_DRAW_HASH_CONFLICT",evidenceHash);
        return new PersistenceDecision(
                !conflict,
                conflict,
                conflict ? "DRAW_CONFLICT_HARD_BLOCK" : "CONFIRMED_CANONICAL_DRAW",
                drawHash,
                evidenceHash,
                sourceCount,
                Math.max(0, hashes.size() - 1));
    }

    static boolean isConfirmedWithinRead(SQLiteDatabase db, Models.Draw draw) {
        if (db == null || draw == null || !draw.isValid()) return false;
        if(TargetIssueResolver.isValid(draw.issue)){
            // Exact, current-format rows need no cursor. The compatibility
            // reader below still accepts the original V1 and trimmed values.
            if(android.database.DatabaseUtils.longForQuery(db,
                    "SELECT EXISTS(SELECT 1 FROM "+DbHelper.TABLE_R811_DRAW_CANONICAL
                            +" WHERE target_issue=? AND status='CONFIRMED_CANONICAL_DRAW' COLLATE BINARY"
                            +" AND canonical_draw_hash=? COLLATE BINARY)",
                    new String[]{draw.issue,DrawHashR36.sha256V2(draw)})==1)return true;
        }
        Cursor cursor = null;
        try {
            cursor =
                    db.rawQuery(
                            "SELECT status,canonical_draw_hash FROM "
                                    + DbHelper.TABLE_R811_DRAW_CANONICAL
                                    + " WHERE target_issue=? LIMIT 1",
                            new String[] {draw.issue});
            return cursor.moveToFirst()
                    && "CONFIRMED_CANONICAL_DRAW".equals(safe(cursor.getString(0)))
                    && (DrawHashR36.sha256V2(draw).equals(safe(cursor.getString(1)))
                            || DrawHashR36.sha256(draw).equals(safe(cursor.getString(1))));
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private static boolean singleSourceWithinWrite(SQLiteDatabase db,String issue,String source,
            String rawHash,String drawHash,String permutation,String id){
        // The second row alone rules out this path, regardless of its values.
        // Both the cardinality and the matching row are tested by one SQLite statement.
        String query="SELECT CASE WHEN COUNT(*)=1 AND SUM(matched)=1 THEN 1 ELSE 0 END FROM ("
                +"SELECT CASE WHEN provenance_id=? COLLATE BINARY AND source_line=? COLLATE BINARY"
                +" AND raw_payload_sha256=? COLLATE BINARY AND draw_hash=? COLLATE BINARY"
                +" AND permutation=? COLLATE BINARY THEN 1 ELSE 0 END AS matched FROM "
                +DbHelper.TABLE_R811_DRAW_PROVENANCE+" WHERE parsed_issue=? LIMIT 2)";
        return android.database.DatabaseUtils.longForQuery(db,query,
                new String[]{id,source,rawHash,drawHash,permutation,issue})==1;
    }

    /** A per-statement absence check, never cached across triggers or transaction boundaries. */
    static boolean needsExistingRead(SQLiteDatabase db,String issue){
        return !db.inTransaction()||android.database.DatabaseUtils.longForQuery(db,
                "SELECT EXISTS(SELECT 1 FROM "+DbHelper.TABLE_DRAWS+" WHERE issue=?)",
                new String[]{issue})!=0;
    }

    private static boolean retainExistingProvenance(SQLiteDatabase db, Models.Draw incoming,
            String incomingSource, String incomingRaw, String incomingHash, String incomingId) {
        String issue=safe(incoming.issue);
        if(!needsExistingRead(db,issue))return false;
        Cursor cursor = null;
        try {
            cursor =
                    db.rawQuery(
                            "SELECT d.open_time,d.fetch_time,d.source_line,d.raw_json,"
                                    + "d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,"
                                    + "d.first_seen_at,d.draw_hash_v2,p.raw_payload_sha256,"
                                    + "p.permutation,p.server_open_time,p.source_line"
                                    + " FROM " + DbHelper.TABLE_DRAWS + " d LEFT JOIN "
                                    + DbHelper.TABLE_R811_DRAW_PROVENANCE + " p ON p.provenance_id=?"
                                    + " AND p.parsed_issue=d.issue AND p.draw_hash=d.draw_hash_v2"
                                    + " WHERE d.issue=? LIMIT 1",
                            new String[] {incomingId,issue});
            if (!cursor.moveToFirst()) return false;
            Models.Draw existing = new Models.Draw();
            existing.issue = issue;
            existing.openTime = cursor.getLong(0);
            existing.fetchTime = cursor.getLong(1);
            existing.sourceLine = safe(cursor.getString(2));
            existing.rawJson = safe(cursor.getString(3));
            for (int i = 0; i < 10; i++) existing.numbers[i] = cursor.getInt(4 + i);
            if (!existing.isValid()) return false;
            String source =
                    existing.sourceLine.length() == 0
                            ? "LEGACY_DB36"
                            : existing.sourceLine;
            String rawHash = V51ChecksumEngine.sha256(existing.rawJson);
            // Never skip an import on issue or hash alone. In particular, a
            // restored row can have a V2 hash but no evidence or first receipt.
            if (cursor.getLong(14)>0 && existing.fetchTime>0 && existing.openTime>0
                    && existing.openTime==incoming.openTime && existing.sourceLine.length()>0
                    && source.equals(incomingSource) && rawHash.equals(incomingRaw)
                    && java.util.Arrays.equals(existing.numbers,incoming.numbers)
                    && incomingHash.equals(cursor.getString(15)) && rawHash.equals(cursor.getString(16))
                    && incoming.numbersText().equals(cursor.getString(17)) && existing.openTime==cursor.getLong(18)
                    && source.equals(cursor.getString(19))) return true;
            String drawHash = DrawHashR36.sha256V2(existing);
            long observedAt =
                    existing.fetchTime > 0L
                            ? existing.fetchTime
                            : TimeSourceR811.wallNowMs();
            String id =
                    V51ChecksumEngine.sha256(
                            "R811_DRAW_PROVENANCE|"
                                    + issue
                                    + '|'
                                    + source
                                    + '|'
                                    + rawHash
                                    + '|'
                                    + drawHash);
            ContentValues values = new ContentValues();
            values.put("provenance_id", id);
            values.put("endpoint_id", source);
            values.put("request_at", observedAt);
            values.put("response_at", observedAt);
            values.put("result_code", "LEGACY_DB_IMPORTED");
            values.put("raw_payload_sha256", rawHash);
            values.put("parsed_issue", issue);
            values.put("permutation", existing.numbersText());
            values.put("server_open_time", existing.openTime);
            values.put("parser_version", "R815_LEGACY_DB_IMPORT_V2");
            values.put("source_line", source);
            values.put("draw_hash", drawHash);
            values.put("observed_at", observedAt);
            db.insertWithOnConflict(
                    DbHelper.TABLE_R811_DRAW_PROVENANCE,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_IGNORE);
            ContentValues upgrade = new ContentValues();
            upgrade.put("draw_hash_v2", drawHash);
            upgrade.put("draw_hash_version", DrawHashR36.CURRENT_VERSION);
            upgrade.put(
                    "first_seen_at",
                    observedAt > 0L ? observedAt : TimeSourceR811.wallNowMs());
            db.update(
                    DbHelper.TABLE_DRAWS,
                    upgrade,
                    "issue=? AND (draw_hash_v2='' OR first_seen_at<=0)",
                    new String[] {issue});
            return false;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    public synchronized Resolution resolve(String issue) {
        List<Observation> rows = byIssue.get(safe(issue));
        if (rows == null || rows.isEmpty()) return new Resolution("UNOBSERVED", null, false, "");
        String hash = rows.get(0).drawHash;
        for (int i = 1; i < rows.size(); i++) if (!hash.equals(rows.get(i).drawHash)) return new Resolution("DRAW_CONFLICT_QUARANTINED", null, true, conflict(issue));
        return new Resolution("CONFIRMED_CANONICAL_DRAW", copy(rows.get(0).draw), false, hash);
    }

    public synchronized String conflict(String issue) {
        List<Observation> rows = byIssue.get(safe(issue)); StringBuilder out = new StringBuilder();
        if (rows != null) for (int i = 0; i < rows.size(); i++) { if (i > 0) out.append('|'); out.append(rows.get(i).source).append(':').append(rows.get(i).drawHash).append(':').append(rows.get(i).rawHash); }
        return out.toString();
    }

    public synchronized Models.Draw confirmedDraw(String issue) { Resolution r = resolve(issue); return r.confirmed && !r.conflict ? copy(r.draw) : null; }

    private static void hardBlock(SQLiteDatabase db, String issue, String evidenceHash) {
        long now = TimeSourceR811.wallNowMs();
        boolean immutable=SettlementDisputeR35.withdraw(db,issue,evidenceHash,now);
        ContentValues draw = new ContentValues();
        draw.put("dirty", 1);
        draw.put("dirty_reason", "DRAW_CONFLICT_HARD_BLOCK:" + evidenceHash);
        db.update(DbHelper.TABLE_DRAWS, draw, "issue=?", new String[] {issue});

        ContentValues task = new ContentValues();
        task.put("status", SettlementTaskStoreR36.INVALID_DRAW_TERMINAL);
        task.put("updated_at", now);
        task.put("completed_at", now);
        task.put("lease_owner", "");
        task.put("lease_until", 0L);
        task.put("next_attempt_at", 0L);
        task.put("last_error", "DRAW_CONFLICT_HARD_BLOCK:" + evidenceHash);
        task.put("terminal_code", "DRAW_CONFLICT_HARD_BLOCK");
        db.update(
                DbHelper.TABLE_R36_SETTLEMENT_TASK,
                task,
                "target_issue=?",
                new String[] {issue});

        ContentValues oos = new ContentValues();
        // E02C pins every FTRL input. Its original label remains available
        // for exact replay. Consumers exclude the disputed revision.
        if(!immutable)oos.put("strict_oos", 0);
        oos.put("error_code", "DRAW_CONFLICT_HARD_BLOCK");
        db.update(DbHelper.TABLE_R35_OOS_LABEL, oos, "target_issue=?", new String[] {issue});
    }

    private static Models.Draw copy(Models.Draw in) { if (in == null) return null; Models.Draw out = new Models.Draw(); out.issue = in.issue; out.openTime = in.openTime; out.fetchTime = in.fetchTime; out.sourceLine = in.sourceLine; out.rawJson = in.rawJson; out.dirty = in.dirty; out.dirtyReason = in.dirtyReason; out.numbers = in.numbers == null ? null : in.numbers.clone(); return out; }
    static String hashFromPermutation(String issue, String permutation) {
        String[] tokens = safe(permutation).split(",");
        if (tokens.length != AppConfig.NUMBER_COUNT) return "INVALID_PERMUTATION";
        Models.Draw draw = new Models.Draw();
        draw.issue = safe(issue);
        for (int i = 0; i < tokens.length; i++) {
            try { draw.numbers[i] = Integer.parseInt(tokens[i].trim()); } catch (NumberFormatException failure) { return "INVALID_PERMUTATION"; }
        }
        return draw.isValid() && TargetIssueResolver.isValid(draw.issue)
                ? DrawHashR36.sha256V2(draw)
                : "INVALID_PERMUTATION";
    }
    private static String safe(String x) { return x == null ? "" : x.trim(); }
    private static final class Observation { final String source, rawHash, drawHash; final Models.Draw draw; final long observedAt; Observation(String s, String r, String h, Models.Draw d, long at) { source=s;rawHash=r;drawHash=h;draw=d;observedAt=at; } }
    public static final class Resolution { public final String status, evidence; public final Models.Draw draw; public final boolean conflict, confirmed; Resolution(String s, Models.Draw d, boolean c, String e) { status=s;draw=d;conflict=c;evidence=e;confirmed="CONFIRMED_CANONICAL_DRAW".equals(s); } }
    static final class PersistenceDecision { final boolean confirmed,conflict;final String status,drawHash,evidenceHash;final int sourceCount,conflictCount;PersistenceDecision(boolean confirmed,boolean conflict,String status,String drawHash,String evidenceHash,int sourceCount,int conflictCount){this.confirmed=confirmed;this.conflict=conflict;this.status=status;this.drawHash=drawHash;this.evidenceHash=evidenceHash;this.sourceCount=sourceCount;this.conflictCount=conflictCount;}static PersistenceDecision invalid(String code){return new PersistenceDecision(false,true,code,"","",0,0);} }
}
