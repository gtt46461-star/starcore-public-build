package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.InputStream;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** R27-011/012 semantic continuity of the R26 legacy runtime across builds (docs/08). The fingerprint is the
 * trajectory of the legacy kernels' complete encoded state (hash every 64 rows) when a fresh runtime with the same
 * roster is replayed over the 512-period golden set: same numerics ⇒ same trajectory, whatever the source hash.
 * One fingerprint is stored per build ABI; after an upgrade the stored previous-build fingerprint is compared with
 * the current one and the decision (EQUIVALENT / CHANGED) is recorded in r27_abi_continuity for LegacyReplayR26. */
public final class LegacyContinuityR27 {
    private LegacyContinuityR27() {}
    public static final String KEY = "R26_LEGACY_RUNTIME", EQUIVALENT = SemanticAbiR27.EQUIVALENT, CHANGED = SemanticAbiR27.CHANGED;

    public static String decision(SQLiteDatabase db, String oldAbi, String newAbi) {
        try (Cursor c = db.rawQuery("SELECT result FROM r27_abi_continuity WHERE policy_hash=? AND old_build=? AND new_build=?", new String[] {KEY, oldAbi, newAbi})) {
            return c.moveToFirst() ? c.getString(0) : null;
        } catch (RuntimeException schemaPending) { return null; }
    }
    public static void recordMintedRoster(SQLiteDatabase db, String checkpoint, String roster) {
        db.execSQL("INSERT OR IGNORE INTO r27_legacy_roster_alias VALUES(?,?,?)", new Object[] {checkpoint, roster, System.currentTimeMillis()});
    }
    public static String mintedRoster(DbStore store, String checkpoint, String fallback) {
        try (Cursor c = store.readable().rawQuery("SELECT minted_roster FROM r27_legacy_roster_alias WHERE checkpoint_hash=?", new String[] {checkpoint})) { return c.moveToFirst() ? c.getString(0) : fallback; }
        catch (RuntimeException schemaPending) { return fallback; }
    }

    /** Golden-set trajectory fingerprint of a fresh legacy runtime with this roster under the running code. */
    static String[] fingerprint(List<String> canonical, ReplayDatasetR27 golden) {
        StringBuilder all = new StringBuilder("R27_LEGACY_CODE_FP_V1"); String firstErr = null;
        try {
            LegacyReplayStateR26 state = new LegacyReplayStateR26(canonical, 0);
            long base = 1;
            for (int t = 0; t < golden.size(); t++) {
                long ord = base + (golden.ordinals[t] - golden.ordinals[0]);
                state.advance(golden.draws[t], ord);
                if ((t + 1) % 64 == 0) all.append('|').append(t).append(':').append(StatsR27.sha256(state.encode()));
            }
        } catch (Exception e) { firstErr = e.getClass().getSimpleName() + ":" + e.getMessage(); all.append("|ERROR:").append(firstErr); }
        return new String[] {StatsR27.sha256(all.toString()), firstErr};
    }

    /** One r27-abi slice for the legacy runtime. Returns progress units. */
    public static long step(DbStore store, SQLiteDatabase ro, ReplayDatasetR27 golden, String operatorAbi, ResearchWriteQueueR27 writes) throws Exception {
        String current = ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256, stored = null, rosterAbi = null; byte[] stateBlob = null; String stateHash = null;
        try (Cursor c = ro.rawQuery("SELECT numerical_abi,state,state_hash FROM r26_legacy_runtime WHERE singleton=1", null)) { if (c.moveToFirst()) { stored = c.getString(0); stateBlob = c.getBlob(1); stateHash = c.getString(2); } }
        if (stored == null) return 0;
        List<String> canonical = CheckpointArtifactsR26.forStore(store).restoreLegacy(stateBlob, stateHash).canonical;
        String rosterKey = KEY + ":" + StatsR27.sha256(String.join("\n", canonical));
        boolean haveCurrent; try (Cursor c = ro.rawQuery("SELECT 1 FROM r27_semantic_fingerprint WHERE policy_hash=? AND build=?", new String[] {rosterKey, current})) { haveCurrent = c.moveToFirst(); }
        boolean needDecision = !stored.equals(current) && decision(ro, stored, current) == null;
        if (haveCurrent && !needDecision) return 0;
        String[] fp = fingerprint(canonical, golden);
        String prior = null; try (Cursor c = ro.rawQuery("SELECT fingerprint FROM r27_semantic_fingerprint WHERE policy_hash=? AND build=?", new String[] {rosterKey, stored})) { if (c.moveToFirst()) prior = c.getString(0); }
        String result = prior != null && prior.equals(fp[0]) && fp[1] == null ? EQUIVALENT : CHANGED;
        String field = prior == null ? "NO_PRIOR_FINGERPRINT(previous build had no R27 semantic record)" : fp[1] != null ? "ERROR:" + fp[1] : result.equals(CHANGED) ? "state_trajectory" : null;
        ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); long now = System.currentTimeMillis();
        b.add("INSERT OR REPLACE INTO r27_semantic_fingerprint(policy_hash,build,fingerprint,operator_abi,rows_blob,computed_at) VALUES(?,?,?,?,NULL,?)", rosterKey, current, fp[0], operatorAbi, now);
        if (needDecision) b.add("INSERT OR IGNORE INTO r27_abi_continuity(policy_hash,old_build,new_build,result,first_diff_issue,first_diff_field,checked_at) VALUES(?,?,?,?,?,?,?)", KEY, stored, current, result, null, field, now);
        while (!writes.submit("LEGACY_ABI_CONTINUITY", b, Thread.currentThread()::isInterrupted)) {if(Thread.currentThread().isInterrupted())throw new InterruptedException("R30_ABI_CANCELLED");CooperativeContinuationR26.yieldPreparedWrite();}
        RuntimeCoordinatorR26.wake();
        return 1;
    }

    // ------------------------------------------------------------------ R29-002 requirement / file-card preservation
    public static final String PRESERVATION_ASSET = "r29/legacy_preservation.json";
    public static final int EXPECTED_REQUIREMENTS = 1832, EXPECTED_FILE_CARDS = 299;
    // Rebuilt from both inherited registries by tools/r29/build_legacy_asset.py --check.
    // Equal counts do not protect the text, file, owner or card-to-requirement mapping.
    private static final String ASSET="9a7f75dbb11624bbb6b253ba2962ad30f34fa4f11913cb0265954d5e0fc6d948";
    private static final String REQUIREMENTS="8458088a6a759f33d9601cbda3b389d8d5cb1e0b2cdd509929ba7009b627fc8d";
    private static final String CARDS="2bff206a0b52f378646aeee449ac9c797081f883fa511b5185c85a25a3bafbc6";

    private static boolean recorded(Map<?,?> row,String name,long expected){
        Object n=row.get(name);
        return (n instanceof Long||n instanceof Integer)&&((Number)n).longValue()==expected;
    }

    // SHA-256 over sorted JSON of originalStatus counts recomputed from
    // the pinned asset. Equal totals can hide reclassifications.
    private static final String STATUS_SHA256="9f8b895d96bcb78c56409f4f1321119e81aeb5a4829df0485575a1bdda704cff";
    private static boolean originalDispositions(Map<String,Object> row){
        Object closures=row.get("byClosure"),statuses=row.get("byOriginalStatus");
        if(!(closures instanceof Map)||!(statuses instanceof Map))return false;
        Map<?,?> c=(Map<?,?>)closures,s=(Map<?,?>)statuses;
        if(c.size()!=1||!recorded(c,"NOT_VERIFIED",EXPECTED_REQUIREMENTS)||s.size()!=8)return false;
        long total=0;
        for(Map.Entry<?,?> e:s.entrySet()){
            Object key=e.getKey(),value=e.getValue();
            if(!(key instanceof String)||((String)key).length()>64
                    ||!(value instanceof Long||value instanceof Integer))return false;
            long n=((Number)value).longValue();
            if(n<=0||n>EXPECTED_REQUIREMENTS)return false;
            total+=n;
        }
        return total==EXPECTED_REQUIREMENTS&&STATUS_SHA256.equals(StatsR27.sha256(JsonR27.write(s)));
    }

    /** A cached denominator can describe this packaged ledger only. External
     * regression receipts are not inferred from an unbound count in the cache. */
    static boolean preservedCache(Map<String,Object> row){
        return row!=null&&Boolean.TRUE.equals(row.get("ledgerComplete"))
                && "RECORDED_NOT_REVERIFIED".equals(row.get("status"))
                && "R29_LEGACY_PRESERVATION_1".equals(row.get("schema"))
                && ASSET.equals(row.get("assetSha256"))
                && REQUIREMENTS.equals(row.get("requirementsRegistrySha256"))
                && CARDS.equals(row.get("cardsRegistrySha256"))
                && recorded(row,"requirements",EXPECTED_REQUIREMENTS)
                && recorded(row,"expectedRequirements",EXPECTED_REQUIREMENTS)
                && recorded(row,"expectedFileCards",EXPECTED_FILE_CARDS)
                && recorded(row,"uniqueRequirementIds",EXPECTED_REQUIREMENTS)
                && recorded(row,"fileCards",EXPECTED_FILE_CARDS)
                && recorded(row,"cardRequirementLinks",7084)
                && recorded(row,"missingStatusOwnerOrEvidencePath",0)
                && recorded(row,"unresolvedCardLinks",0)
                && recorded(row,"duplicateIds",0)
                && recorded(row,"completionClaimsWithoutReceipt",0)
                && recorded(row,"regressionReceipts",0)
                && recorded(row,"notYetReverified",EXPECTED_REQUIREMENTS)
                && originalDispositions(row);
    }
    /** One measured installation and ledger, submitted in the existing health
     * transaction. A read failure, rollback, deletion or replacement must not
     * disable collection for the lifetime of the service. */
    static final class InstalledPair {
        private final String identity,ledger;
        private final long capturedAt;
        private InstalledPair(String identity,String ledger,long at){
            this.identity=identity;this.ledger=ledger;capturedAt=at;
        }
        static InstalledPair append(ResearchWriteQueueR27.Batch batch,long at,
                                    Map<String,Object> identity,Map<String,Object> ledger) {
            String a=JsonR27.write(identity),b=JsonR27.write(ledger);
            String sql="INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at)"
                    +" VALUES('r29',?,?,?)";
            batch.add(sql,"baseline-identity",a,at);
            batch.add(sql,"legacy-preservation",b,at);
            // Keep negative measurements, but never reuse them as successful samples.
            return at>0&&identity!=null&&BaselineIdentityR29.matchesInstallation(identity)&&preservedCache(ledger)
                    ?new InstalledPair(a,b,at):null;
        }
        boolean current(SQLiteDatabase db) {
            // Compare on the read-only research connection. Avoid moving a large
            // substituted payload into a CursorWindow or parsing it on the worker.
            String sql="SELECT count(*),count(DISTINCT key),sum(CASE WHEN updated_at=CAST(? AS INTEGER)"
                    +" AND ((key='baseline-identity' AND payload_json=?)"
                    +" OR (key='legacy-preservation' AND payload_json=?)) THEN 1 ELSE 0 END)"
                    +" FROM r27_chart_cache WHERE panel_id='r29' AND key IN ('baseline-identity','legacy-preservation')";
            try(Cursor c=db.rawQuery(sql,new String[]{Long.toString(capturedAt),identity,ledger})){
                return c.moveToFirst()&&c.getLong(0)==2&&c.getLong(1)==2&&c.getLong(2)==2;
            }
        }
        /** Check the immutable rows already used for this report. Reading the
         * live database again could pair an older export with a later install. */
        static String compareReport(Object cache,Map<String,Object> baseline,Map<String,Object> ledger,
                                    Map<String,Object> manifest,Map<String,Object> owner) {
            if(!(cache instanceof List))return "INSUFFICIENT";
            Long time=null;
            boolean seenInstallation=false,seenLedger=false;
            for(Object item:(List<?>)cache){
                if(!(item instanceof Map))continue;
                Map<?,?> row=(Map<?,?>)item;
                if(!"r29".equals(row.get("panel_id")))continue;
                boolean installation="baseline-identity".equals(row.get("key"));
                if(!installation&&!"legacy-preservation".equals(row.get("key")))continue;
                if(!"r27_chart_cache".equals(row.get("sourceTable"))
                        ||(installation?seenInstallation:seenLedger))return "FAIL";
                Object at=row.get("updated_at");
                if(!(at instanceof Long)||((Long)at)<=0||(time!=null&&!time.equals(at)))return "FAIL";
                time=(Long)at;
                Object text=row.get("payload_json");
                Map<String,Object> parsed=installation?baseline:ledger;
                if(!(text instanceof String)||parsed==null||!text.equals(JsonR27.write(parsed)))return "FAIL";
                if(installation)seenInstallation=true;
                else seenLedger=true;
            }
            if(!seenInstallation||!seenLedger)return "INSUFFICIENT";
            if(ledger.size()!=20||!preservedCache(ledger))return "FAIL";
            if(!BaselineIdentityR29.hex64(manifest.get("snapshotSha256")))return "INSUFFICIENT";
            return BaselineIdentityR29.compareCapture(manifest,owner,baseline);
        }
    }

    /** Closure values that would claim completion; none may appear without a regression receipt. */
    static final Set<String> COMPLETION_CLAIMS = new HashSet<>(java.util.Arrays.asList("VERIFIED", "DEVICE_VERIFIED", "FUTURE_QUALIFIED", "DONE", "PASS"));

    /** Verifies the preserved ledger: exact counts, unique ids, a status/owner/evidence path for every requirement,
     * every file card's requirement ids resolvable, and no completion claim without a receipt. Pure (host-testable).
     * {@code receipts} maps requirement id to a regression receipt reference; R29 carries none yet, so every
     * requirement stays NOT_VERIFIED and is counted, never dropped. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> preservation(String assetJson, Map<String, String> receipts) {
        Map<String, Object> out = new LinkedHashMap<>(); Map<String, Object> root = (Map<String, Object>) JsonR27.parse(assetJson);
        List<Object> reqs = (List<Object>) root.get("requirements"), cards = (List<Object>) root.get("fileCards");
        Set<String> ids = new HashSet<>(); long duplicates = 0, missingFields = 0, unfoundedClaims = 0, receipted = 0;
        Map<String, Long> byStatus = new LinkedHashMap<>(), byClosure = new LinkedHashMap<>();
        for (Object o : reqs) {
            Map<String, Object> r = (Map<String, Object>) o; String id = (String) r.get("id");
            if (id == null || !ids.add(id)) duplicates++;
            String status = (String) r.get("originalStatus"), owner = (String) r.get("owner"), target = (String) r.get("target"), text = (String) r.get("textSha256"), closure = (String) r.get("closure");
            if (empty(status) || empty(owner) || empty(target) || text == null || text.length() != 64 || empty(closure)) missingFields++;
            String reference=receipts==null||id==null?null:receipts.get(id);
            boolean receipt=reference!=null&&!reference.trim().isEmpty();
            if(receipt)receipted++;
            if(closure!=null&&COMPLETION_CLAIMS.contains(closure)){
                if(!receipt)unfoundedClaims++;
                // The local parsed copy may contain a later disposition. Check
                // its original identity independently of any claimed outcome.
                r.put("closure","NOT_VERIFIED");
            }
            byStatus.merge(String.valueOf(status), 1L, Long::sum); byClosure.merge(String.valueOf(closure), 1L, Long::sum);
        }
        Set<String> cardIds = new HashSet<>(); long cardDuplicates = 0, unresolvedLinks = 0, links = 0;
        for (Object o : cards) {
            Map<String, Object> c = (Map<String, Object>) o; if (!cardIds.add(String.valueOf(c.get("id")))) cardDuplicates++;
            for (Object rid : (List<Object>) c.get("requirements")) { links++; if (!ids.contains(rid)) unresolvedLinks++; }
        }
        String raw=StatsR27.sha256(assetJson);
        boolean anchored=ASSET.equals(raw)||ASSET.equals(StatsR27.sha256(JsonR27.write(root)+"\n"));
        out.put("assetSha256",raw);
        boolean complete = anchored && reqs.size() == EXPECTED_REQUIREMENTS && cards.size() == EXPECTED_FILE_CARDS && duplicates == 0 && cardDuplicates == 0 && missingFields == 0 && unresolvedLinks == 0;
        out.put("schema", root.get("schema")); out.put("requirementsRegistrySha256", root.get("requirementsRegistrySha256")); out.put("cardsRegistrySha256", root.get("cardsRegistrySha256"));
        out.put("requirements", (long) reqs.size()); out.put("expectedRequirements", (long) EXPECTED_REQUIREMENTS); out.put("uniqueRequirementIds", (long) ids.size());
        out.put("fileCards", (long) cards.size()); out.put("expectedFileCards", (long) EXPECTED_FILE_CARDS); out.put("duplicateIds", duplicates + cardDuplicates);
        out.put("missingStatusOwnerOrEvidencePath", missingFields); out.put("cardRequirementLinks", links); out.put("unresolvedCardLinks", unresolvedLinks);
        out.put("completionClaimsWithoutReceipt", unfoundedClaims); out.put("regressionReceipts", receipted); out.put("notYetReverified", (long) reqs.size() - receipted);
        out.put("byOriginalStatus", byStatus); out.put("byClosure", byClosure);
        out.put("ledgerComplete", complete);
        // Recording coverage can be complete; re-verification cannot be inferred from records (docs/00 §2).
        out.put("status", !complete || unfoundedClaims > 0 ? "FAIL" : "RECORDED_NOT_REVERIFIED");
        return out;
    }
    static boolean empty(String s) { return s == null || s.isEmpty(); }

    /** Android: verify the packaged ledger. Errors are reported, never swallowed into a pass. */
    public static Map<String, Object> preservation(android.content.Context context) {
        try (InputStream in = context.getAssets().open(PRESERVATION_ASSET)) {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(); byte[] chunk = new byte[65536]; int k; while ((k = in.read(chunk)) > 0) buf.write(chunk, 0, k);
            byte[] bytes = buf.toByteArray(); Map<String, Object> m = preservation(new String(bytes, "UTF-8"), new LinkedHashMap<String, String>());
            // The packaged file is byte-exact. No runtime replacement may
            // claim to be the inherited plan, even with a matching item count.
            if(!ASSET.equals(m.get("assetSha256"))||!ASSET.equals(StatsR27.sha256(bytes))){
                m.put("ledgerComplete",false);m.put("status","FAIL");m.put("reason","R29_LEGACY_ASSET_DRIFT");
            }
            return m;
        } catch (Exception e) {
            Map<String, Object> m = new LinkedHashMap<>(); m.put("status", "FAIL"); m.put("reason", "asset " + PRESERVATION_ASSET + " unreadable: " + e.getClass().getSimpleName()); return m;
        }
    }
}
