package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.CheckpointGcStoreR31;
import com.ethk3.novaonepro.strategyv2.HypothesisStoreR31;
import com.ethk3.novaonepro.strategyv2.KeepMigrationStoreR31;
import com.ethk3.novaonepro.strategyv2.KeepMismatchReferenceR31;
import com.ethk3.novaonepro.strategyv2.KeepArchiveRetirementR31;
import com.ethk3.novaonepro.strategyv2.GapReferenceR31;
import com.ethk3.novaonepro.strategyv2.StartupCheckpointIdentityR31;
import com.ethk3.novaonepro.strategyv2.MainlineFreezeProofR31;
import com.ethk3.novaonepro.strategyv2.ImprovementStoreR31;
import com.ethk3.novaonepro.strategyv2.ResearchActionSchemaR33;
import com.ethk3.novaonepro.strategyv2.DiagnosisSchemaR335;
import com.ethk3.novaonepro.strategyv2.ColdRebirthSchemaR34;
import java.util.*;
import java.util.regex.*;

/** The existing migration writer installs one lifecycle object per transaction.
 * Business producers/readers never call this installer. Every completed receipt is
 * checked against the real object again; a missing object rearms its own unit,
 * while an unknown definition is refused without deleting or restamping it. */
public final class LifecycleSchemaR31 {
    private LifecycleSchemaR31() {}
    public static final String DOMAIN="RESEARCH_R31_LIFECYCLE";
    private static final Pattern DECLARATION=Pattern.compile(
            "(?is)^\\s*CREATE\\s+(?:UNIQUE\\s+)?(TABLE|INDEX|TRIGGER)\\s+IF\\s+NOT\\s+EXISTS\\s+[\\\"`\\[]?([A-Za-z_][A-Za-z0-9_]*)");
    private static final int MAX_OBJECTS=256;
    private static final Pattern OPTIONAL_IF_ABSENT = Pattern.compile(
            "^(create(?:unique)?(?:table|index|trigger))ifnotexists");
    public static final class MigrationConflict extends IllegalStateException
            implements com.ethk3.novaonepro.strategyv2.FailureDispositionR31.ClassifiedFailure {
        MigrationConflict(String object) { super("MIGRATION_CONFLICT:" + DOMAIN + ":" + object); }
        public String failureCategory() { return "INTEGRITY"; }
        public String operation() { return DOMAIN; }
        public String phase() { return "DEFINITION_CHECK"; }
        public String commitOutcomeName() { return "NOT_SUBMITTED"; }
    }
    public static final class Result {
        public final boolean ready,committedUnit;
        public final String object;
        Result(boolean ready,boolean committed,String object){this.ready=ready;committedUnit=committed;this.object=object;}
    }
    static final class Definition {
        final String kind,name,sql,unit,canonicalSql;
        Definition(String sql){
            Matcher m=DECLARATION.matcher(sql);
            if(!m.find())throw new IllegalArgumentException("R31_LIFECYCLE_UNDECLARED_DDL");
            kind=m.group(1).toLowerCase(Locale.ROOT);name=m.group(2);this.sql=sql;
            if(!(ColdRebirthSchemaR34.declares(name)||DiagnosisSchemaR335.declares(name)||ResearchActionSchemaR33.declares(name)||name.startsWith("r31_startup_checkpoint_")||name.startsWith("r31_gap_")||name.startsWith("idx_r31_gap_")||name.startsWith("r31_keep_")||name.startsWith("r31_gc_")||name.startsWith("r31_hypothesis_")||name.startsWith("idx_r31_keep_")||name.startsWith("idx_r31_gc_")||name.startsWith("idx_r31_hypothesis_")||name.startsWith("r31_mainline_")||name.startsWith("idx_r31_mainline_")||name.startsWith("r31_improvement_")||name.startsWith("idx_r31_improvement_")
                    ||Arrays.asList(com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31.ruleDdlR342()).contains(sql)))
                throw new IllegalArgumentException("R31_LIFECYCLE_FOREIGN_OBJECT");
            canonicalSql=canonical(sql);
            unit="OBJECT:"+name+":"+V51ChecksumEngine.sha256(canonicalSql);
        }
        boolean present(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT type,sql FROM sqlite_master WHERE name=?",new String[]{name})){
                if(!c.moveToFirst())return false;
                if(!kind.equals(c.getString(0))||!canonicalSql.equals(canonical(c.getString(1))))
                    throw new MigrationConflict("UNKNOWN_DEFINITION:" + name);
                return true;
            }
        }
    }
    /** Only unquoted SQL layout is ignored. Quoted identifiers and literal bytes
     * remain exact, including doubled quotes and words such as IF NOT EXISTS. */
    public static String canonical(String sql){
        if(sql==null)return "";
        String value=sql.trim();if(value.endsWith(";"))value=value.substring(0,value.length()-1);
        StringBuilder out=new StringBuilder();char quote=0;
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(quote!=0){out.append(c);if(c==quote){if(i+1<value.length()&&value.charAt(i+1)==quote)out.append(value.charAt(++i));else quote=0;}}
            else if(c=='\''||c=='\"'||c=='`'||c=='['){quote=c=='['?']':c;out.append(c);}
            else if(!Character.isWhitespace(c))out.append(Character.toLowerCase(c));
        }
        return OPTIONAL_IF_ABSENT.matcher(out).replaceFirst("$1");
    }
    private static List<Definition> definitions(SQLiteDatabase db){
        List<String> sql=new ArrayList<>();Collections.addAll(sql,KeepMigrationStoreR31.DDL);
        Collections.addAll(sql,KeepMismatchReferenceR31.DDL);
        Collections.addAll(sql,KeepArchiveRetirementR31.DDL);Collections.addAll(sql,GapReferenceR31.DDL);Collections.addAll(sql,MainlineFreezeProofR31.DDL);
        Collections.addAll(sql,CheckpointGcStoreR31.DDL);Collections.addAll(sql,HypothesisStoreR31.ddlR31());
        // References depend on the installed publication roots. Keep this variable
        // guard family separate from the two fixed sets, in original migration order.
        String[] core = sql.toArray(new String[0]);
        sql.clear();
        Collections.addAll(sql,CheckpointGcStoreR31.referenceGuards(db));
        Collections.addAll(sql,KeepMismatchReferenceR31.cutoverDefinitionsR31(db));
        Collections.addAll(sql,KeepArchiveRetirementR31.guardDefinitionsR31(db));
        Collections.addAll(sql,GapReferenceR31.guardDefinitionsR31(db));
        String[] references = sql.toArray(new String[0]);
        sql.clear();
        if(startupSourcePresentR31(db))Collections.addAll(sql,StartupCheckpointIdentityR31.ddlR31());
        Collections.addAll(sql,ImprovementStoreR31.DDL);Collections.addAll(sql,ImprovementStoreR31.sourceGuardsR31(db));
        Collections.addAll(sql,ResearchActionSchemaR33.DDL);
        Collections.addAll(sql,DiagnosisSchemaR335.DDL);
        Collections.addAll(sql,ColdRebirthSchemaR34.DDL);
        Collections.addAll(sql,com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31.ruleDdlR342());
        return orderedCatalogR24(core, references, sql.toArray(new String[0]));
    }

    // Retain at most the last three immutable sets of parsed, owned DDL. The
    // SQL is regenerated on every call and compared in full, including order.
    // A changed publication root therefore invalidates its section in that call.
    // No schema state, handles or verification results are cached.
    private static final class ParsedGroup {
        final String[] sql;
        final List<Definition> definitions;
        ParsedGroup(String[] input) {
            sql = input.clone();
            definitions = Collections.unmodifiableList(definitions(sql));
        }
    }
    private static final java.util.concurrent.atomic.AtomicReferenceArray<ParsedGroup> PARSED =
            new java.util.concurrent.atomic.AtomicReferenceArray<>(3);
    private static List<Definition> parsed(int index, String[] input) {
        ParsedGroup group = PARSED.get(index);
        if (group == null || !Arrays.equals(input, group.sql)) {
            group = new ParsedGroup(input);
            PARSED.set(index, group);
        }
        return group.definitions;
    }

    // Each independently owned input still goes through the bounded, closed DDL
    // parser. One combined namespace, attachment check, contract and journal remain.
    static List<Definition> orderedCatalogR24(String[] core, String[] references, String[] policies) {
        List<Definition> all = new ArrayList<>();
        Set<String> names = new HashSet<>();
        String[][] inputs = {core, references, policies};
        for (int i = 0; i < inputs.length; ++i) {
            String[] group = inputs[i];
            if (i == 1 && group.length == 0) continue;
            for (Definition entry : parsed(i, group)) {
                if (!names.add(entry.name.toLowerCase(Locale.ROOT)))
                    throw new IllegalArgumentException("R31_LIFECYCLE_DUPLICATE_OBJECT");
                all.add(entry);
            }
        }
        return all;
    }

    private static boolean startupSourcePresentR31(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r29_model_checkpoint'",null)){return c.moveToFirst();}}
    static List<Definition> definitions(String[] sql){
        if(sql.length==0||sql.length>MAX_OBJECTS)throw new IllegalArgumentException("R31_LIFECYCLE_OBJECT_BOUND");
        List<Definition> out=new ArrayList<>();Set<String> names=new HashSet<>();
        for(String statement:sql){Definition d=new Definition(statement);if(!names.add(d.name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("R31_LIFECYCLE_DUPLICATE_OBJECT");out.add(d);}
        return out;
    }

    public static List<Map<String, String>> expectedObjects(SQLiteDatabase db) {
        List<Map<String, String>> objects = new ArrayList<>();
        for (Definition definition : definitions(db)) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("name", definition.name);
            row.put("kind", definition.kind);
            row.put("ddlSha256", V51ChecksumEngine.sha256(definition.canonicalSql));
            row.put("owner", DOMAIN);
            objects.add(Collections.unmodifiableMap(row));
        }
        return Collections.unmodifiableList(objects);
    }

    public static void requireDefinitions(SQLiteDatabase db, String[] declared, String owner) {
        for (Definition definition : definitions(declared)) {
            if (!definition.present(db)) throw new DatabaseCoordinator.SchemaPendingR31(owner, "MISSING_OBJECT:" + definition.name);
        }
    }

    /** The pre-training checkpoint reader may need its own guards before the rest of research can register. */
    public static Result advanceStartupCheckpointWithinMigration(SQLiteDatabase db) throws Exception {
        return advance(db, definitions(StartupCheckpointIdentityR31.ddlR31()), StartupCheckpointIdentityR31::seedWithinMigrationR31);
    }

    /** The same migration task may bring one capability online before unrelated lifecycle prerequisites. */
    public static Result advanceColdRebirthWithinMigrationR342(SQLiteDatabase db) throws Exception {
        List<Definition> objects = definitions(ColdRebirthSchemaR34.DDL);
        return advance(db, objects, tx -> ColdRebirthSchemaR34.require(tx), coldRebirthContractR342(objects));
    }

    public static boolean coldRebirthMigrationCommittedR342(SQLiteDatabase db) {
        return SchemaDomainCoordinatorR926.matches(db, coldRebirthContractR342(definitions(ColdRebirthSchemaR34.DDL)));
    }

    public static Result advanceTypedRuleWithinMigrationR342(SQLiteDatabase db) throws Exception {
        String[] declared = com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31.ruleDdlR342();
        List<Definition> objects = definitions(declared);
        return advance(db, objects, tx -> requireDefinitions(tx,declared,"R342_TYPED_RULE"), typedRuleContractR342(objects));
    }

    public static boolean typedRuleMigrationCommittedR342(SQLiteDatabase db) {
        return SchemaDomainCoordinatorR926.matches(db,typedRuleContractR342(definitions(
                com.ethk3.novaonepro.strategyv2.AtomPublicationStoreR31.ruleDdlR342())));
    }

    private static SchemaDomainCoordinatorR926.Contract typedRuleContractR342(List<Definition> objects) {
        String[] names = new String[objects.size()];
        for (int i = 0; i < names.length; i++) names[i] = objects.get(i).name;
        return new SchemaDomainCoordinatorR926.Contract("RESEARCH_R342_TYPED_RULE", 1, names);
    }

    private static SchemaDomainCoordinatorR926.Contract coldRebirthContractR342(List<Definition> objects) {
        String[] names = new String[objects.size()];
        for (int i = 0; i < names.length; i++) names[i] = objects.get(i).name;
        return new SchemaDomainCoordinatorR926.Contract("RESEARCH_R342_COLD_REBIRTH", 1, names);
    }
    private static String placeholdersR24(int n) {
        if (n < 1 || n > MAX_OBJECTS) throw new IllegalArgumentException("R31_LIFECYCLE_OBJECT_BOUND");
        StringBuilder marks = new StringBuilder(n * 2).append('?');
        for (int i = 1; i < n; ++i) marks.append(",?");
        return marks.toString();
    }

    // Read the complete catalog again in the caller's transaction. No database
    // result survives a commit, a rollback, replacement of a trigger or a reopen.
    static Definition firstMissingR24(SQLiteDatabase db, List<Definition> all) {
        Map<String, Definition> declared = new HashMap<>();
        List<String> tables = new ArrayList<>();
        for (Definition expected : all) {
            if (declared.put(expected.name, expected) != null)
                throw new IllegalArgumentException("R31_LIFECYCLE_DUPLICATE_OBJECT");
            if (expected.kind.equals("table")) tables.add(expected.name);
        }
        int attachments = 0;
        for (int start = 0; start < tables.size(); start += MAX_OBJECTS) {
            String[] page = tables.subList(start, Math.min(start + MAX_OBJECTS, tables.size()))
                    .toArray(new String[0]);
            String sql = "SELECT tbl_name,name,type,sql IS NULL FROM sqlite_master WHERE tbl_name COLLATE NOCASE IN ("
                    + placeholdersR24(page.length) + ")";
            try (Cursor c = db.rawQuery(sql, page)) {
                while (c.moveToNext()) {
                    if (++attachments > MAX_OBJECTS * 4)
                        throw new DatabaseCoordinator.SchemaPendingR31(DOMAIN, "ATTACHMENT_BOUND");
                    String name = c.getString(1);
                    if (declared.containsKey(name)) continue;
                    if ("index".equals(c.getString(2)) && name.startsWith("sqlite_autoindex_")
                            && c.getInt(3) == 1) continue;
                    throw new MigrationConflict("UNKNOWN_ATTACHMENT:" + c.getString(0) + ":" + name);
                }
            }
        }
        Set<String> found = new HashSet<>();
        for (int start = 0; start < all.size(); start += MAX_OBJECTS) {
            String[] page = new String[Math.min(MAX_OBJECTS, all.size() - start)];
            for (int i = 0; i < page.length; ++i) page[i] = all.get(start + i).name;
            String sql = "SELECT name,type,sql FROM sqlite_master WHERE name COLLATE NOCASE IN ("
                    + placeholdersR24(page.length) + ")";
            try (Cursor c = db.rawQuery(sql, page)) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    Definition expected = declared.get(name);
                    if (expected == null || !found.add(name) || !expected.kind.equals(c.getString(1))
                            || !expected.canonicalSql.equals(canonical(c.getString(2))))
                        throw new MigrationConflict("UNKNOWN_DEFINITION:" + name);
                }
            }
        }
        // Look for gaps only after the last page was checked for conflicts.
        for (Definition d : all) if (!found.contains(d.name)) return d;
        return null;
    }

    // A matching domain fingerprint authenticates the objects, not their step receipts.
    // Use the same completed-step key as SchemaDomainCoordinatorR926.stepComplete.
    // No ensureInfrastructure or any other mutation is allowed on the read path.
    static Definition firstUnreceiptedR24(SQLiteDatabase db, List<Definition> all,
            SchemaDomainCoordinatorR926.Contract contract) {
        final int pageSize = MAX_OBJECTS - 2;
        for (int start = 0; start < all.size(); start += pageSize) {
            int n = Math.min(pageSize, all.size() - start);
            String[] args = new String[n + 2];
            args[0] = contract.domain;
            args[1] = String.valueOf(contract.revision);
            for (int i = 0; i < n; ++i) args[i + 2] = all.get(start + i).unit;
            Set<String> done = new HashSet<>();
            String sql = "SELECT step_id FROM " + SchemaDomainCoordinatorR926.TABLE_JOURNAL
                    + " WHERE domain=? AND revision=? AND status='COMPLETED' AND step_id IN ("
                    + placeholdersR24(n) + ")";
            try (Cursor c = db.rawQuery(sql, args)) {
                while (c.moveToNext()) {
                    String step = c.getString(0);
                    if (!done.add(step) || done.size() > n)
                        throw new MigrationConflict("DUPLICATE_RECEIPT");
                }
            }
            for (int i = 0; i < n; ++i) {
                Definition expected = all.get(start + i);
                if (!done.contains(expected.unit)) return expected;
            }
        }
        return null;
    }

    private static SchemaDomainCoordinatorR926.Contract contract(List<Definition> definitions){
        String[] names=new String[definitions.size()];for(int i=0;i<names.length;i++)names[i]=definitions.get(i).name;
        return new SchemaDomainCoordinatorR926.Contract(DOMAIN,1,names);
    }
    private static boolean infrastructure(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE (type='table' AND name IN ('v57_schema_domain_r926','v57_schema_migration_journal_r926')) OR (type='index' AND name='idx_r926_migration_status')",null)){
            return c.moveToFirst()&&c.getInt(0)==3;
        }
    }
    /** Pure read-side dependency probe; absent/corrupt storage grants no authority. */
    public static boolean ready(SQLiteDatabase db){
        if(!infrastructure(db))return false;
        try{
            List<Definition> all = definitions(db);
            return firstMissingR24(db, all) == null && dependenciesReadyR24(db, all);
        } catch (DatabaseCoordinator.SchemaPendingR31 | MigrationConflict pending) {
            return false;
        }
    }

    private static boolean dependenciesReadyR24(SQLiteDatabase db, List<Definition> all) {
        try {
            HypothesisStoreR31.requireSchemaR31(db);
            if(startupSourcePresentR31(db)&&!StartupCheckpointIdentityR31.ready(db))return false;
            if(!ImprovementStoreR31.ready(db))return false;
            SchemaDomainCoordinatorR926.Contract domain = contract(all);
            return firstUnreceiptedR24(db, all, domain) == null
                    && SchemaDomainCoordinatorR926.matches(db, domain);
        }catch(DatabaseCoordinator.SchemaPendingR31 | MigrationConflict dependency){return false;}
    }
    /** Called only by the explicit lifecycle-schema MIGRATION task. */
    public static Result advanceWithinMigration(SQLiteDatabase db)throws Exception{
        if(!db.inTransaction())throw new IllegalStateException("R31_LIFECYCLE_MIGRATION_WRITER_REQUIRED");
        if (!infrastructure(db))
            throw new DatabaseCoordinator.SchemaPendingR31(DOMAIN,"CRITICAL_JOURNAL_PREREQUISITE");
        List<Definition> all = definitions(db);
        Definition missing = firstMissingR24(db, all);
        if (missing == null && dependenciesReadyR24(db, all)) {
            if(KeepMismatchReferenceR31.advanceCutoverWithinMigrationR31(db))return new Result(true,true,"KEEP_MISMATCH_REFERENCE_CUTOVER");
            if(KeepArchiveRetirementR31.advanceWithinMigrationR31(db))return new Result(true,true,"KEEP_CAS_DUPLICATE_RETIREMENT_CUTOVER");
            if(GapReferenceR31.advanceCutoverWithinMigrationR31(db))return new Result(true,true,"KEEP_GAP_REFERENCE_CUTOVER");
            return new Result(true,false,"COMPLETE");
        }
        if (missingHypothesisQuotaR32(db)) {
            List<Definition> objects = definitions(HypothesisStoreR31.ddlR31());
            boolean installed = true;
            for (Definition object : objects) {
                if (!object.present(db)) installed = false;
            }
            if (installed) {
                if (!HypothesisStoreR31.recoverQuotaSliceR32(db))
                    return new Result(false, true, "HYPOTHESIS_QUOTA_RECOUNT_PAGE");
                HypothesisStoreR31.requireSchemaR31(db);
                return new Result(false, true, "HYPOTHESIS_QUOTA_INITIALIZED");
            }
        }
        return advanceCheckedR24(db, all, missing, contract(all), tx->{HypothesisStoreR31.seedQuotaWithinMigrationR31(tx);if(startupSourcePresentR31(tx))StartupCheckpointIdentityR31.seedWithinMigrationR31(tx);ImprovementStoreR31.seedWithinMigrationR31(tx);});
    }
    private static boolean missingHypothesisQuotaR32(SQLiteDatabase db) {
        try (Cursor table = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r31_hypothesis_quota'", null)) {
            if (!table.moveToFirst()) return false;
        }
        try (Cursor row = db.rawQuery("SELECT 1 FROM r31_hypothesis_quota WHERE singleton=1", null)) {
            return !row.moveToFirst();
        }
    }
    interface Initializer {void run(SQLiteDatabase db);}
    static Result advance(SQLiteDatabase db,List<Definition> all,Initializer initialize)throws Exception{
        return advance(db, all, initialize, contract(all));
    }
    private static Result advance(SQLiteDatabase db,List<Definition> all,Initializer initialize,
            SchemaDomainCoordinatorR926.Contract contract)throws Exception{
        if(!db.inTransaction())throw new IllegalStateException("R31_LIFECYCLE_MIGRATION_WRITER_REQUIRED");
        if(!infrastructure(db))throw new DatabaseCoordinator.SchemaPendingR31(DOMAIN,"CRITICAL_JOURNAL_PREREQUISITE");
        // Validate every existing object before touching a receipt. An unknown
        // object never becomes accepted merely because an earlier name is absent.
        return advanceCheckedR24(db, all, firstMissingR24(db, all), contract, initialize);
    }

    private static Result advanceCheckedR24(SQLiteDatabase db, List<Definition> all, Definition missing,
            SchemaDomainCoordinatorR926.Contract contract, Initializer initialize) throws Exception {
        if(missing!=null){
            final Definition unit=missing;
            if(SchemaDomainCoordinatorR926.stepComplete(db,contract,unit.unit))
                SchemaDomainCoordinatorR926.invalidateStepR31(db,contract,unit.unit,"R31_LIFECYCLE_MISSING_POSTCONDITION");
            SchemaDomainCoordinatorR926.runStep(db,contract,unit.unit,tx->{
                String critical=SchemaDomainCoordinatorR926.fingerprint(tx,SchemaDomainCoordinatorR926.criticalContract());
                if(SchemaDomainCoordinatorR926.isR31MainlineChoiceLookupIndex(unit.sql))SchemaDomainCoordinatorR926.installR31MainlineChoiceLookupIndex(tx,unit.sql);
                else if(SchemaDomainCoordinatorR926.isR31PublicationAttachment(tx,unit.sql))SchemaDomainCoordinatorR926.installR31PublicationAttachment(tx,unit.sql);
                else tx.execSQL(unit.sql);
                if(!unit.present(tx))throw new IllegalStateException("R31_LIFECYCLE_DDL_POSTCONDITION");
                if(!critical.equals(SchemaDomainCoordinatorR926.fingerprint(tx,SchemaDomainCoordinatorR926.criticalContract())))
                    throw new IllegalStateException("R31_LIFECYCLE_CHANGED_CRITICAL_SCHEMA");
            });
            SchemaDomainCoordinatorR926.markState(db,contract,"MIGRATING",unit.name,"");
            return new Result(false,true,unit.name);
        }
        // Existing objects without a unit receipt still need an authenticated
        // no-DDL receipt. Never stamp the whole domain from mere class presence.
        Definition d = firstUnreceiptedR24(db, all, contract);
        if (d != null) {
            SchemaDomainCoordinatorR926.runStep(db,contract,d.unit,tx->{if(!d.present(tx))throw new IllegalStateException("R31_LIFECYCLE_OBJECT_DISAPPEARED");});
            return new Result(false,true,d.name);
        }
        initialize.run(db);
        if (firstMissingR24(db, all) != null)
            throw new IllegalStateException("R31_LIFECYCLE_FINAL_POSTCONDITION");
        if(!SchemaDomainCoordinatorR926.matches(db,contract))SchemaDomainCoordinatorR926.verifyAndStamp(db,contract);
        return new Result(true,false,"COMPLETE");
    }
}
