package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.util.regex.*;

/** Compiles the owner's INSERT/point-UPDATE dialect before acquiring the writer. */
final class EvolutionPublicationSqlR31 {
    private EvolutionPublicationSqlR31() {}
    // The typed owner emits a SELECT receipt. A literal status makes firing
    // the journal's pin-capture trigger impossible, even for rebound values.
    static final String TYPED_TRANSFER_SOURCE="INSERT OR IGNORE INTO r30r1_analysis_run"
            +"(run_id,dataset_hash,policy_hash,role,source_commit,source_revision,from_ordinal,through_ordinal,"
            +"contract_hash,status,summary_json,recorded_at) VALUES(?,?,?,'SELECT',?,?,?,?,?,'COMMITTED',?,?)";
    // Match only the column-list header emitted by the retention owner. Unrecognized
    // trigger definitions continue to require an explicitly ordered publication.
    private static final Pattern RETENTION_CLEAR_HEADER = Pattern.compile(
            "\\ACREATE\\s+TRIGGER\\s+\"r30_keep_([a-z0-9_]+)_[0-9a-f]{12}_clear\""
            + "\\s+BEFORE\\s+UPDATE\\s+OF\\s+(\"[a-z0-9_]+\"(?:\\s*,\\s*\"[a-z0-9_]+\")*)"
            + "\\s+ON\\s+\"([a-z0-9_]+)\"\\s+WHEN\\s+", Pattern.CASE_INSENSITIVE);
    static final class Shape {
        final String sql,table,verb,where;final List<String> columns,values,assignments,primaryKeys;
        final List<Integer> keyArguments;final List<String> keyLiterals;final int whereArgument;final Set<String> foreignTables=new HashSet<>();
        private final Set<String> updatedColumns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private final Set<String> nonemptyColumns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private String originalClearDefinition;
        private String witnessR35;
        // Only definitions verified against this shape and every staged binding.
        // The writer still reopens the current trigger set unconditionally.
        private final Set<String> checkedTriggers=new HashSet<>();
        private final boolean cursorRecoveryRows;
        boolean firstUpdate;long chunkedArguments;
        private final boolean paddedLookup;
        private final String firstSealWatcher;
        // Stand-alone retention adapters use a shorter point projection. Only
        // the complete publication schema has four padded lookup columns.
        private static boolean publicationLookup(SQLiteDatabase db){
            String[] expected={"publication_id","kind","key0","key1","key2","key3","op_seq"};
            int count=0;
            try(Cursor c=db.rawQuery("PRAGMA index_info(r31_evolution_op_lookup)",null)){
                while(c.moveToNext())if(count>=expected.length||!expected[count++].equals(c.getString(2)))return false;
            }
            return count==expected.length;
        }
        Shape(SQLiteDatabase read,String sql){
            this(read,sql,Collections.emptyList());
        }
        Shape(SQLiteDatabase read,String sql,List<ResearchWriteQueueR27.Op> rows){
            this(read,sql,rows,null);
        }
        private Shape(SQLiteDatabase read,String sql,List<ResearchWriteQueueR27.Op> rows,Catalog catalog){
            boolean canPause=CooperativeContinuationR26.installed()&&!read.inTransaction();
            if(canPause)CooperativeContinuationR26.poll();
            this.sql=sql;
            boolean dataset=FrozenConfirmationStoreR30.NEW_DATASET_R24.equals(sql);
            boolean task=FrozenConfirmationStoreR30.NEW_TASK_R24.equals(sql);
            if(dataset)sql=FrozenConfirmationStoreR30.DATASET_R24;
            if(task)sql=FrozenConfirmationStoreR30.TASK_R24;
            Matcher insert=Pattern.compile("(?is)^(INSERT(?: OR (?:IGNORE|REPLACE))?) INTO ([a-zA-Z0-9_]+)(?:\\(([^)]*)\\))? VALUES\\((.*)\\)$").matcher(sql);
            List<String> schema=new ArrayList<>(),pk=new ArrayList<>();
            Matcher update=Pattern.compile("(?is)^UPDATE ([a-zA-Z0-9_]+) SET (.+?) WHERE (.+)$").matcher(sql);
            boolean isInsert=insert.matches();if(!isInsert&&!update.matches())throw unsupported(sql);
            table=isInsert?insert.group(2):update.group(1);identifier(table);
            paddedLookup=!isInsert&&(catalog==null?publicationLookup(read):catalog.padded(read));
            if(canPause)CooperativeContinuationR26.poll();
            Catalog.Layout layout=(catalog==null?new Catalog():catalog).load(read,table,canPause);
            schema.addAll(layout.columns);
            pk.addAll(layout.primary);
            primaryKeys=Collections.unmodifiableList(pk);
            // Only these exact one-row owners can prove their input disjoint from
            // the BEFORE INSERT duplicate predicate in ControlRegistryR24.
            if(dataset||task){
                if(rows.size()!=1||!rows.get(0).sql.equals(this.sql)
                        ||!pk.equals(Collections.singletonList(dataset?"dataset_hash":"task_key")))
                    throw unsupported("FIRST_SEAL_SHAPE:"+table);
                firstSealWatcher=ControlRegistryR24.confirmationInsertWatcher(table);
            }else firstSealWatcher=null;
            foreignTables.addAll(layout.parents);
            keyArguments=new ArrayList<>();keyLiterals=new ArrayList<>();
            if(canPause)CooperativeContinuationR26.poll();
            if(isInsert){verb=insert.group(1);where=null;assignments=Collections.emptyList();columns=insert.group(3)==null?schema:split(insert.group(3));values=split(insert.group(4));whereArgument=0;
                if(columns.size()!=values.size())throw unsupported("INSERT_SHAPE:"+table);
                for(String column:columns)identifier(column);
                for(String key:pk){int position=columns.indexOf(key);if(position<0)throw unsupported("MISSING_INSERT_KEY:"+key);String value=values.get(position);int argument=0;for(int i=0;i<position;i++)argument+=questionCount(values.get(i));
                    if(value.equals("?")){keyArguments.add(argument);keyLiterals.add(null);}else{keyArguments.add(-1);keyLiterals.add(literal(value));}}
                for(String value:values)if(!value.equals("?"))literal(value);
            }else{verb="UPDATE";where=update.group(3);assignments=split(update.group(2));columns=Collections.emptyList();values=Collections.emptyList();int arguments=0;
                Set<String> changed=new HashSet<>();for(String assignment:assignments){String[] pair=assignment.split("=",2);if(pair.length!=2)throw unsupported("SET:"+sql);identifier(pair[0].trim());changed.add(pair[0].trim());String value=pair[1].trim();if(!value.equals("?"))literal(value);arguments+=questionCount(value);}whereArgument=arguments;
                for(String key:pk){Matcher match=Pattern.compile("(?i)(?<![a-zA-Z0-9_])"+key+"\\s*=\\s*(\\?|'(?:''|[^'])*'|-?[0-9]+)(?![a-zA-Z0-9_])").matcher(where);
                    if(!match.find())throw unsupported("NON_POINT_UPDATE:"+key+":"+sql);String value=match.group(1);int argument=whereArgument+questionCount(where.substring(0,match.start(1)));
                    if(value.equals("?")){keyArguments.add(argument);keyLiterals.add(null);}else{keyArguments.add(-1);keyLiterals.add(literal(value));}}
                updatedColumns.addAll(changed);
                int argIndex = 0;
                for (String assignment : assignments) {
                    String[] pair = assignment.split("=", 2);
                    if (!pair[1].trim().equals("?")) continue;
                    if (!rows.isEmpty() && allBindNonempty(rows,argIndex)) nonemptyColumns.add(pair[0].trim());
                    argIndex++;
                }
                Set<String> predicateChanges=new HashSet<>();for(String name:changed)if(!pk.contains(name)&&Pattern.compile("(?i)(?<![a-zA-Z0-9_])"+name+"(?![a-zA-Z0-9_])").matcher(where).find())predicateChanges.add(name);
                if(!predicateChanges.isEmpty()){
                    if(table.equals("r27_policy")&&predicateChanges.equals(Collections.singleton("state"))&&where.contains("state NOT IN ('LIVE')"))firstUpdate=false;
                    else if(table.equals("r30r1_proposal")&&predicateChanges.equals(Collections.singleton("state"))&&where.contains("state='READY'"))firstUpdate=true;
                    else if(table.equals("r27_live_shadow")&&predicateChanges.equals(Collections.singleton("status"))&&where.contains("status IN ('ACTIVE','ACTIVE_REPAIR1')"))firstUpdate=true;
                    else throw unsupported("STATEFUL_UPDATE_REQUIRES_EXPLICIT_OWNER_PLAN:"+sql);
                }
            }
            cursorRecoveryRows = verb.equals("INSERT OR IGNORE") && table.equals("r30r1_analysis_run")
                    && onlyCursorRecoveryStatuses(rows);
            if(canPause)CooperativeContinuationR26.poll();
            if(catalog==null)new Catalog().inspect(read,Collections.singletonList(this),canPause);
        }
        private void rehearse(SQLiteDatabase read,String definition){
            if (!nonemptyColumns.isEmpty() && RETENTION_CLEAR_HEADER.matcher(definition).lookingAt()
                    && ResearchRetentionStoreR30.isOriginalClearTriggerR335(read,table,definition))
                originalClearDefinition=definition;
            if(witnessR35!=null&&definition.equals(SourceWitnessR24.definitionR35(table,
                    verb.equals("UPDATE")?2:1))){
                // Exactly one effective write per source until the next arm.
            }else requireCompatibleTrigger(definition);
            checkedTriggers.add(definition);
        }

        // A recovery receipt preserves the old snapshot. The journal owner only captures
        // source fences for input pins and online model registrations.
        private boolean onlyCursorRecoveryStatuses(List<ResearchWriteQueueR27.Op> rows) {
            int column = columns.indexOf("status");
            if (column < 0 || !values.get(column).equals("?") || rows.isEmpty()) return false;
            int argument = 0;
            for (int i = 0; i < column; i++) argument += questionCount(values.get(i));
            for (ResearchWriteQueueR27.Op row : rows) {
                if (row.args == null || argument >= row.args.length) return false;
                Object status = row.args[argument];
                if (!"LEGACY_CURSOR_BOUNDARY_RECOVERY".equals(status)
                        && !"INVALID_INPUT_CURSOR_PRESERVED".equals(status)) return false;
            }
            return true;
        }

        private static boolean allBindNonempty(List<ResearchWriteQueueR27.Op> rows,int index) {
            for (ResearchWriteQueueR27.Op op : rows) {
                if (op.args == null || index >= op.args.length) return false;
                Object value = op.args[index];
                if (value instanceof byte[] && ((byte[]) value).length > 0) continue;
                // SQLite length(TEXT) stops at the first NUL.
                if (value instanceof String && !((String) value).isEmpty()
                        && ((String) value).charAt(0) != 0) continue;
                return false;
            }
            return true;
        }

        void requireCompatibleTrigger(String definition) {
            if(firstSealWatcher!=null && definition.equals(firstSealWatcher))return;
            if ((cursorRecoveryRows || TYPED_TRANSFER_SOURCE.equals(sql))
                    && ResearchSourceJournalR31.isOriginalPinCapture(definition)) return;
            String operation = verb.equals("UPDATE") ? "UPDATE" : "INSERT";
            String ddl = definition.toUpperCase(Locale.ROOT);
            // Missing BEFORE/AFTER is an implicit BEFORE in SQLite. A
            // SELECT RAISE followed by other SQL cannot qualify as a constraint.
            Matcher event=Pattern.compile("(?is)^CREATE\\s+TRIGGER\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?"
                    +"(?:[a-zA-Z0-9_]+|\"[^\"]+\"|`[^`]+`|\\[[^\\]]+\\])\\s+(?:(?:BEFORE|AFTER)\\s+)?"
                    +"(UPDATE|INSERT|DELETE)\\b").matcher(definition);
            if (event.find()&&!operation.equalsIgnoreCase(event.group(1)))return;
            if(firstSealWatcher==null&&ddl.matches("(?s)[^;]*?\\bBEGIN\\s+SELECT\\s+RAISE\\s*\\(\\s*(ABORT|ROLLBACK|FAIL)"
                    +"\\s*,\\s*'(?:''|[^'])*'\\s*\\)\\s*;\\s*END\\s*;?\\s*"))return;

            // SQLite fires UPDATE OF if a column is named in SET, even when its value
            // stays equal. The compiled UPDATE assigns exactly the original columns.
            if (verb.equals("UPDATE")) {
                Matcher header = RETENTION_CLEAR_HEADER.matcher(definition);
                if (header.lookingAt() && table.equalsIgnoreCase(header.group(1))
                        && table.equalsIgnoreCase(header.group(3))) {
                    boolean fires = false;
                    for (String item : header.group(2).split(",")) {
                        String quoted = item.trim();
                        String column = quoted.substring(1, quoted.length() - 1);
                        if (!updatedColumns.contains(column)) continue;
                        // The authenticated guard archives only a nonempty OLD payload
                        // replaced by NULL or length zero. Every staged row must satisfy this.
                        if (definition.equals(originalClearDefinition) && nonemptyColumns.contains(column)) continue;
                        fires = true;
                        break;
                    }
                    if (!fires) return;
                }
            }
            throw unsupported("CANONICAL_TRIGGER_REQUIRES_EXPLICIT_OWNER_PLAN:" + table);
        }

        String key(ResearchWriteQueueR27.Op op){List<String> key=new ArrayList<>();for(int i=0;i<keyArguments.size();i++){int argument=keyArguments.get(i);Object value=argument<0?keyLiterals.get(i):op.args[argument];if(value==null||value instanceof byte[])throw unsupported("NULL_OR_BLOB_KEY");key.add(String.valueOf(value));}return table+'|'+JsonR27.write(key);}
        Object[] lookup(ResearchWriteQueueR27.Op op){Object[] keys=new Object[4];if(verb.equals("UPDATE")){if(primaryKeys.size()>4)throw unsupported("OWNER_POINT_KEY_ARITY");for(int i=0;i<primaryKeys.size();i++)keys[i]=keyArguments.get(i)<0?keyLiterals.get(i):op.args[keyArguments.get(i)];}return keys;}
        void validate(ResearchWriteQueueR27.Op op){
            if(op.args==null||op.args.length!=questionCount(sql)||op.args.length>20)throw unsupported("BIND_SHAPE:"+sql);
            if(firstSealWatcher!=null && (!(op.args[0] instanceof String)||!((String)op.args[0]).matches("[0-9a-f]{64}")))
                throw unsupported("FIRST_SEAL_KEY:"+table);
            if(table.equals("r27_policy")&&verb.equals("UPDATE")&&"LIVE".equals(op.args[0]))throw unsupported("LIVE_TRANSITION_NOT_OWNER_EVOLUTION");
            if(firstUpdate&&table.equals("r30r1_proposal")&&"READY".equals(op.args[0]))throw unsupported("NON_TERMINAL_PROPOSAL_UPDATE");
        }
        private String expansion(String text,int[] index){return replace(text,index,chunkedArguments);}
        String compile(String publication,int kind){
            String selected="r31_evolution_op WHERE publication_id='"+publication+"' AND kind="+kind;
            if(firstSealWatcher!=null){
                if((chunkedArguments&1L)!=0)throw unsupported("FIRST_SEAL_CHUNKED_KEY:"+table);
                selected+=" AND NOT EXISTS(SELECT 1 FROM "+table+" WHERE "+primaryKeys.get(0)+"=r31_evolution_op.a0)";
            }
            if(!verb.equals("UPDATE")){int[] index={0};List<String> projected=new ArrayList<>();for(String value:values)projected.add(expansion(value,index));return verb+" INTO "+table+"("+String.join(",",columns)+") SELECT "+String.join(",",projected)+" FROM "+selected+" ORDER BY op_seq";}
            // Every update accepted by Shape binds its complete owner key. Limit the
            // candidate rows before evaluating correlated predicates. The EXISTS and
            // ordered select still enforce the full composite key, old state and winner.
            if(paddedLookup)selected=selected.replace("r31_evolution_op WHERE",
                    "r31_evolution_op INDEXED BY r31_evolution_op_lookup WHERE");
            String candidates=table+"."+primaryKeys.get(0)+" IN (SELECT key0 FROM "+selected+")";
            int[] index={whereArgument};String predicate=expansion(where,index);for(int i=0;i<primaryKeys.size();i++)selected+=" AND key"+i+"="+table+"."+primaryKeys.get(i);
            // lookup() writes NULL to unused keys. Fixing every key lets SQLite
            // read one winning sequence in index order instead of repeatedly
            // scanning the manifest backwards for each column of every policy.
            if(paddedLookup)for(int i=primaryKeys.size();i<4;i++)selected+=" AND key"+i+" IS NULL";
            List<String> sets=new ArrayList<>();index[0]=0;
            for(String assignment:assignments){String[] pair=assignment.split("=",2);String expression=expansion(pair[1].trim(),index);sets.add(pair[0].trim()+"=(SELECT "+expression+" FROM "+selected+" AND ("+predicate+") ORDER BY op_seq "+(firstUpdate?"ASC":"DESC")+" LIMIT 1)");}
            return "UPDATE "+table+" SET "+String.join(",",sets)+" WHERE "+candidates+" AND EXISTS(SELECT 1 FROM "+selected+" AND ("+predicate+"))";
        }
    }
    /** Rehearsal-only cache. Never shared across plans or connections.
     * main.sqlite_master is not indexed by tbl_name. Scan once for a bounded set
     * of tables, close the cursor, then validate each shape against every definition.
     * Neither this cache nor its trigger list is reused to discover current triggers. */
    static final class Catalog {
        static final int PAGE=48;
        private static final class Layout {
            final List<String> columns=new ArrayList<>(),primary=new ArrayList<>();
            final Set<String> parents=new HashSet<>();
        }
        private final Map<String,Layout> tables=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private Boolean lookup;
        int scans;
        final Map<String,String> witnesses=new TreeMap<>();
        boolean padded(SQLiteDatabase db){
            if(lookup==null)lookup=Shape.publicationLookup(db);
            return lookup;
        }
        Layout load(SQLiteDatabase db,String name,boolean canPause){
            Layout table=tables.get(name);
            if(table!=null)return table;
            table=new Layout();
            Map<Integer,String> ordered=new TreeMap<>();
            try(Cursor c=db.rawQuery("PRAGMA table_info("+name+")",null)){
                while(c.moveToNext()){
                    table.columns.add(c.getString(1));
                    if(c.getInt(5)>0)ordered.put(c.getInt(5),c.getString(1));
                }
            }
            table.primary.addAll(ordered.values());
            if(table.columns.isEmpty()||table.primary.isEmpty())throw unsupported("TABLE_OR_PRIMARY_KEY:"+name);
            if(canPause)CooperativeContinuationR26.poll();
            try(Cursor c=db.rawQuery("PRAGMA foreign_key_list("+name+")",null)){
                while(c.moveToNext())table.parents.add(c.getString(2));
            }
            tables.put(name,table);
            return table;
        }
        void inspect(SQLiteDatabase db,List<Shape> shapes,boolean canPause){
            Map<String,List<Shape>> all=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for(Shape s:shapes)all.computeIfAbsent(s.table,k->new ArrayList<>()).add(s);
            List<String> names=new ArrayList<>(all.keySet());
            for(int start=0;start<names.size();start+=PAGE){
                if(canPause)CooperativeContinuationR26.poll();
                List<String> part=names.subList(start,Math.min(start+PAGE,names.size()));
                String marks=String.join(",",Collections.nCopies(part.size(),"?"));
                Map<String,List<String>> found=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                int bytes=0;
                scans++;
                try(Cursor rows=db.rawQuery("SELECT tbl_name,sql FROM main.sqlite_master WHERE type='trigger'"+
                        " AND tbl_name COLLATE NOCASE IN ("+marks+")",part.toArray(new String[0]))){
                    while(rows.moveToNext()){
                        String definition=rows.getString(1);
                        if(definition==null||definition.length()>1048576-bytes)throw unsupported("TRIGGER_CATALOG_CAPACITY");
                        bytes+=definition.length();
                        found.computeIfAbsent(rows.getString(0),k->new ArrayList<>()).add(definition);
                    }
                }
                if(canPause)CooperativeContinuationR26.poll();
                rejectTempR35(db,part);
                for(String name:found.keySet()){
                    String binding=SourceWitnessR24.checkPublicationR35(db,name,found.get(name));
                    if(binding!=null)witnesses.put(name,binding);
                    for(Shape s:all.get(name)){
                        s.witnessR35=binding;
                        for(String sql:found.get(name)){
                            if(canPause)CooperativeContinuationR26.poll();
                            s.rehearse(db,sql);
                        }
                    }
                }
            }
        }
    }
    private static void rejectTempR35(SQLiteDatabase db,Collection<String> sources){
        List<String> names=new ArrayList<>(sources);
        names.add(SourceWitnessR24.TABLE);
        try(Cursor c=db.rawQuery("SELECT name FROM sqlite_temp_master WHERE tbl_name COLLATE NOCASE IN ("+
                String.join(",",Collections.nCopies(names.size(),"?"))+") LIMIT 1",names.toArray(new String[0]))){
            if(c.moveToFirst())throw unsupported("TEMP_WRITABLE_ATTACHMENT:"+c.getString(0));
        }
    }
    static final class Plan {
        final Map<String,String> invalidationsR35;
        final int triggerChecksR35;
        final String guardHashR35;
        final int catalogScans;
        final List<Shape> shapes;final List<Integer> kinds;final List<Integer> ordered;
        Plan(SQLiteDatabase read,List<ResearchWriteQueueR27.Op> ops){
            final boolean canPause=CooperativeContinuationR26.installed()&&!read.inTransaction();
            if(canPause)CooperativeContinuationR26.poll();
            try(Cursor c=read.rawQuery("PRAGMA recursive_triggers",null)){if(!c.moveToFirst()||c.getInt(0)!=0)throw unsupported("RECURSIVE_TRIGGERS_REQUIRE_EXPLICIT_OWNER_PLAN");}
            if(canPause)CooperativeContinuationR26.poll();
            // Read-side rehearsal. Pause only with cursors closed, never inside the final writer.
            Map<String,List<ResearchWriteQueueR27.Op>> sourceRows = new LinkedHashMap<>();
            int checked=0;
            for(ResearchWriteQueueR27.Op op:ops){
                List<ResearchWriteQueueR27.Op> group=sourceRows.get(op.sql);
                if(group==null){
                    group=new ArrayList<>();
                    sourceRows.put(op.sql,group);
                }
                group.add(op);
                if(canPause&&(++checked&7)==0)CooperativeContinuationR26.poll();
            }
            if(canPause)CooperativeContinuationR26.poll();
            Catalog catalog=new Catalog();
            shapes=new ArrayList<>();kinds=new ArrayList<>();
            Map<String,Integer> bySql=new LinkedHashMap<>(),last=new HashMap<>();
            List<Set<Integer>> edges=new ArrayList<>();
            for(ResearchWriteQueueR27.Op op:ops){
                Integer kind=bySql.get(op.sql);
                if(kind==null){
                    kind=shapes.size();
                    bySql.put(op.sql,kind);
                    shapes.add(new Shape(read,op.sql,sourceRows.get(op.sql),catalog));
                    edges.add(new LinkedHashSet<>());
                    if(canPause)CooperativeContinuationR26.poll();
                }
                Shape shape=shapes.get(kind);
                shape.validate(op);
                Integer prior=last.put(shape.key(op),kind);
                if(prior!=null&&!prior.equals(kind))edges.get(prior).add(kind);
                kinds.add(kind);
                if(canPause&&(++checked&7)==0)CooperativeContinuationR26.poll();
            }
            catalog.inspect(read,shapes,canPause);
            catalogScans=catalog.scans;
            invalidationsR35=Collections.unmodifiableMap(new TreeMap<>(catalog.witnesses));
            int checks=0;
            SortedSet<String> definitions=new TreeSet<>();
            for(Shape s:shapes){
                if(s.sql.toLowerCase(Locale.ROOT).contains(SourceWitnessR24.TABLE))
                    throw unsupported("OWNER_TOUCHES_RETENTION_EPOCH");
                for(String trigger:s.checkedTriggers)definitions.add(trigger);
            }
            for(int kind:kinds)if(shapes.get(kind).witnessR35!=null)checks++;
            triggerChecksR35=checks;
            guardHashR35=StatsR27.sha256(JsonR27.write(Arrays.asList("R35_GUARDS_1",
                    invalidationsR35,new ArrayList<>(definitions),checks)));
            for(int child=0;child<shapes.size();child++){
                Shape dependent=shapes.get(child);
                if(dependent.verb.equals("UPDATE")||dependent.foreignTables.isEmpty())continue;
                for(int parent=0;parent<shapes.size();parent++){
                    if(canPause&&(++checked&15)==0)CooperativeContinuationR26.poll();
                    Shape owner=shapes.get(parent);
                    if(child!=parent&&!owner.verb.equals("UPDATE")&&dependent.foreignTables.contains(owner.table))
                        edges.get(parent).add(child);
                }
            }
            int[] degree=new int[shapes.size()];
            for(Set<Integer> group:edges)for(int target:group){
                if(canPause&&(++checked&15)==0)CooperativeContinuationR26.poll();
                degree[target]++;
            }
            ordered=new ArrayList<>();Set<Integer> used=new HashSet<>();
            while(ordered.size()<shapes.size()){
                if(canPause)CooperativeContinuationR26.poll();
                Integer next=null;
                for(int i=0;i<shapes.size();i++)if(!used.contains(i)&&degree[i]==0){next=i;break;}
                if(next==null)throw unsupported("NONCOMMUTING_OWNER_STATEMENT_CYCLE");
                used.add(next);
                ordered.add(next);
                for(int target:edges.get(next))degree[target]--;
            }
        }
        /** A migration can install another trigger after staging. Recheck in the final
         * writer transaction before any canonical row or cursor can change. */
        void requireCurrentTriggers(SQLiteDatabase db) {
            try (Cursor settings = db.rawQuery("PRAGMA recursive_triggers", null)) {
                if (!settings.moveToFirst() || settings.getInt(0) != 0)
                    throw unsupported("RECURSIVE_TRIGGERS_REQUIRE_EXPLICIT_OWNER_PLAN");
            }
            if (shapes.isEmpty()) return;
            Map<String,List<Shape>> byTable = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (Shape shape : shapes)
                byTable.computeIfAbsent(shape.table, key -> new ArrayList<>()).add(shape);
            rejectTempR35(db,byTable.keySet());
            Map<String,Set<String>> current=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for(String name:byTable.keySet())current.put(name,new HashSet<>());
            String marks = String.join(",", Collections.nCopies(byTable.size(), "?"));
            try (Cursor triggers = db.rawQuery(
                    "SELECT tbl_name,sql FROM main.sqlite_master WHERE type='trigger' AND tbl_name COLLATE NOCASE IN (" + marks + ")",
                    byTable.keySet().toArray(new String[0]))) {
                while (triggers.moveToNext()) {
                    String definition=triggers.getString(1);
                    String name=triggers.getString(0);
                    if(definition==null||!current.get(name).add(definition))
                        throw unsupported("DUPLICATE_TRIGGER:"+name);
                    for (Shape shape : byTable.get(name))
                        if(!shape.checkedTriggers.contains(definition))
                            throw unsupported("CANONICAL_TRIGGER_REQUIRES_EXPLICIT_OWNER_PLAN:"+name);
                }
            }
            for(String name:byTable.keySet()){
                Set<String> observed=current.get(name);
                for(Shape shape:byTable.get(name))
                    if(!observed.equals(shape.checkedTriggers))throw unsupported("FIRST_SEAL_FENCE_REMOVED:"+name);
                if(!Objects.equals(invalidationsR35.get(name),SourceWitnessR24.checkPublicationR35(db,name,observed)))
                    throw unsupported("WITNESS_SCHEMA_CHANGED:"+name);
            }
        }
    }
    static String argument(int index){String column="a"+index;long bit=1L<<index;
        String chunks="(SELECT group_concat(payload,'') FROM (SELECT payload FROM r31_evolution_value v WHERE v.publication_id=r31_evolution_op.publication_id AND v.op_seq=r31_evolution_op.op_seq AND v.arg_index="+index+" ORDER BY chunk_seq))";
        return "CASE WHEN (chunk_mask & "+bit+")=0 THEN "+column+" WHEN (blob_mask & "+bit+")<>0 THEN CAST("+chunks+" AS BLOB) ELSE CAST("+chunks+" AS TEXT) END";
    }
    static String replace(String text,int[] index){return replace(text,index,-1L);}
    static String replace(String text,int[] index,long chunks){StringBuilder out=new StringBuilder();boolean quoted=false;for(int i=0;i<text.length();i++){char ch=text.charAt(i);if(ch=='\''){out.append(ch);if(quoted&&i+1<text.length()&&text.charAt(i+1)=='\''){out.append(text.charAt(++i));continue;}quoted=!quoted;}else if(ch=='?'&&!quoted){int argument=index[0]++;out.append((chunks&(1L<<argument))!=0?argument(argument):"a"+argument);}else out.append(ch);}if(quoted)throw unsupported("UNBALANCED_SQL");return out.toString();}
    static int questionCount(String text){int count=0;boolean quote=false;for(int i=0;i<text.length();i++){char c=text.charAt(i);if(c=='\''){if(quote&&i+1<text.length()&&text.charAt(i+1)=='\''){i++;continue;}quote=!quote;}else if(c=='?'&&!quote)count++;}if(quote)throw unsupported("UNBALANCED_SQL");return count;}
    static List<String> split(String text){List<String> out=new ArrayList<>();boolean quote=false;int depth=0,start=0;for(int i=0;i<text.length();i++){char c=text.charAt(i);if(c=='\''){if(quote&&i+1<text.length()&&text.charAt(i+1)=='\''){i++;continue;}quote=!quote;}else if(!quote){if(c=='(')depth++;else if(c==')')depth--;else if(c==','&&depth==0){out.add(text.substring(start,i).trim());start=i+1;}}}if(quote||depth!=0)throw unsupported("SQL_LIST");out.add(text.substring(start).trim());return out;}
    static String literal(String value){value=value.trim();if(value.matches("-?[0-9]+(?:\\.[0-9]+)?")||value.equalsIgnoreCase("NULL"))return value;if(value.length()>=2&&value.charAt(0)=='\''&&value.charAt(value.length()-1)=='\'')return value.substring(1,value.length()-1).replace("''", "'");throw unsupported("NON_LITERAL_OWNER_SQL:"+value);}
    static void identifier(String name){if(!com.ethk3.novaonepro.DatabaseCoordinator.schemaNameR24(name))throw unsupported("IDENTIFIER");}
    static IllegalStateException unsupported(String reason){return new IllegalStateException("R31_EVOLUTION_OWNER_PLAN_REQUIRED:"+reason);}
}
