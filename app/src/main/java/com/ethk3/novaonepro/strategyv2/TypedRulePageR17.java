package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.LinkedHashMap;
import java.util.Map;

/** One bounded, read-only pass segment. Only the original evolution publication persists its cursor. */
final class TypedRulePageR17 {
    private static final String SQL = "SELECT rule_id,canonical,created_at,dataset_hash,source_revision,"
            + "from_ordinal,through_ordinal,shape_hash FROM " + AtomPublicationStoreR31.RULES_R342
            + " WHERE abi=? AND dataset_hash<>? AND through_ordinal<? AND rowid<=?"
            + " AND (?='0' OR created_at<? OR (created_at=? AND rule_id>?))"
            + " ORDER BY created_at DESC,rule_id ASC LIMIT 4";
    final String scope;
    long ceiling, lastAt, turn;
    String lastId;
    TypedGenerationRuleR342 selected;
    final Map<String,String> attempts = new LinkedHashMap<>();

    TypedRulePageR17(String scope, String saved) {
        this.scope = scope;
        if (saved == null) return; // pre-R17 snapshot
        String[] parts = saved.split("\\|", -1);
        if (parts.length != 6 || !scope.equals(parts[0])) return;
        String prefix = saved.substring(0, saved.lastIndexOf('|'));
        if (!HashingSU1.text(prefix).equals(parts[5])) return;
        try {
            long high = Long.parseLong(parts[1]), at = Long.parseLong(parts[2]), cycle = Long.parseLong(parts[4]);
            if (high < 0 || parts[3].length() != 64 || cycle < 0) return;
            ceiling = high; lastAt = at; lastId = parts[3]; turn = cycle;
        } catch (NumberFormatException corrupt) {
            // Invalid scanning hints are discarded. They confer no authority.
        }
    }

    static TypedRulePageR17 read(SQLiteDatabase db, String target, long revision, long from,
                                 long through, String saved) {
        String abi = FrozenConfirmationR30.currentSemantics();
        String scope = HashingSU1.fields("RULE_SCAN_R17", BuildConfig.SOURCE_COMMIT_R26, abi, target,
                Long.toString(revision), Long.toString(from), Long.toString(through));
        TypedRulePageR17 page = new TypedRulePageR17(scope, saved);
        if (page.lastId != null && page.scan(db, abi, target, from)) return page;
        // Only an empty suffix may wrap in the same call. At most four payloads are ever decoded.
        if (page.lastId != null) page.turn = Math.addExact(page.turn, 1L);
        page.lastId = null;
        // Catalog is append-only. This bound defers even back-dated inserts to the next sweep.
        try (Cursor c = db.rawQuery("SELECT COALESCE(MAX(rowid),0) FROM " + AtomPublicationStoreR31.RULES_R342, null)) {
            if (!c.moveToFirst()) return null;
            page.ceiling = c.getLong(0);
        }
        return page.scan(db, abi, target, from) ? page : null;
    }

    private boolean scan(SQLiteDatabase db, String abi, String target, long from) {
        String at = Long.toString(lastAt);
        String[] args = {abi,target,Long.toString(from),Long.toString(ceiling),
                lastId == null ? "0" : "1",at,at,lastId == null ? "" : lastId};
        try (Cursor rows = db.rawQuery(SQL, args)) {
            while (rows.moveToNext()) {
                if (inspect(db,rows,abi,target,from)) break;
            }
        }
        return !attempts.isEmpty();
    }

    // Both the legacy read-only API and the durable owner validate each
    // catalogue row with the same decoder and admitted-source predicate.
    boolean inspect(SQLiteDatabase db,Cursor rows,String abi,String target,long from) {
        lastId = rows.getString(0);
        lastAt = rows.getLong(2);
        TypedGenerationRuleR342 rule;
        try {
            rule = TypedGenerationRuleR342.decode(rows.getString(1));
        } catch (IllegalArgumentException | IndexOutOfBoundsException | ClassCastException | NullPointerException invalid) {
            attempts.put(lastId, "BAD_TYPED_RULE_PAYLOAD");
            return false;
        }
        if (!lastId.equals(rule.ruleId) || !abi.equals(rule.abi) || target.equals(rule.dataset)
                || rule.through >= from || !rule.dataset.equals(rows.getString(3))
                || rule.revision != rows.getLong(4) || rule.from != rows.getLong(5)
                || rule.through != rows.getLong(6) || !rule.shapeHash.equals(rows.getString(7))) {
            attempts.put(lastId, "RULE_INDEX_MISMATCH");
            return false;
        }
        try {
            if (ResearchInputPinR30R1.admittedRevisionR341(db, rule.dataset) != rule.revision) {
                attempts.put(lastId, "RULE_SOURCE_REVISION_CHANGED");
                return false;
            }
        } catch (ResearchStoreR30R1.StaleResearch missing) {
            attempts.put(lastId, "RULE_SOURCE_PIN_STALE");
            return false;
        }
        selected = rule;
        attempts.put(lastId, "RULE_SELECTED_FOR_TRANSFER");
        return true;
    }

    String next() {
        String prefix = scope + "|" + ceiling + "|" + lastAt + "|" + lastId + "|" + turn;
        return prefix + "|" + HashingSU1.text(prefix);
    }

    long turn() { return turn; }
}
