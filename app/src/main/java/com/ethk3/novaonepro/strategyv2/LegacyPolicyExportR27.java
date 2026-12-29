package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import com.ethk3.novaonepro.*;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.EnumSet;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27.Batch;
import java.util.LinkedHashMap;
import java.util.Map;

/** R27-019/020 old-asset import (docs/02 2.4). One pass, idempotent:
 *  1. r974_model_lineage rows are copied into r27_lineage (origin 'R974'); the old table stays read-only.
 *  2. Every R908 genome is classified for reproduction as an R27 policy. R908 genomes are register programs with
 *     persistent per-position/global memory and an outcome-driven update law over R908 profile inputs (X0–X13); the
 *     R27 AST is stateless scoring + the registered bias updater, so such genomes are recorded as
 *     LEGACY_NOT_REPRODUCIBLE with the exact reason — never "converted" into something they are not. Their original
 *     VM remains available to R26 as the F23 teacher where bound.
 *  3. Old learner/network weights: shapes (R943 7→16→8→1, CP12 learners) do not match AtomNetR27; they are recorded
 *     as read-only references and AtomNetR27 starts from historical pre-training instead (seconds, docs/06 6.3).
 * Old future samples are never inherited. */
public final class LegacyPolicyExportR27 {
    private LegacyPolicyExportR27() {}

    static final int PAGE=24;
    private static final String TASK="r27-legacy-export", OP="LEGACY_EXPORT";
    private static final String GENOMES=DbHelper.TABLE_R908_ALGORITHM_GENOME, LINEAGE="r974_model_lineage";
    private static final String ABSENT="table not present on this database";
    private static final String[] IDS={"R943_ATOMIC_NETWORK","CP12_FAMILY_LEARNERS"};
    private static final String[] TABLES={AtomicToolWorldR943.MODEL,"r967_numeric_training_run"};
    private static final String WEIGHTS="; weight shapes differ from AtomNetR27 (172→32→16→1/10); no warm start; AtomNetR27 pre-trains on history; old future samples not inherited";

    // Keep the original SQL and bind types. A historical receipt authenticates these exact bytes.
    private static final String EDGE="INSERT OR IGNORE INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at,origin,created_issue) VALUES(?,?,?,?,-1,?,'R974',?)";
    private static final String SUMMARY="INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('legacy','export',?,?)";
    private static final String MISSING="INSERT OR REPLACE INTO r27_legacy_export(source_id,source_table,status,reason,policy_hash,reproduced,compared,exported_at) VALUES('r974_model_lineage','r974_model_lineage','ABSENT',?,NULL,0,0,?)";
    private static final String CLASSIFY="INSERT OR IGNORE INTO r27_legacy_export(source_id,source_table,status,reason,policy_hash,reproduced,compared,exported_at) VALUES(?,?,'LEGACY_NOT_REPRODUCIBLE',?,NULL,0,0,?)";
    private static final String REFERENCE="INSERT OR REPLACE INTO r27_legacy_export(source_id,source_table,status,reason,policy_hash,reproduced,compared,exported_at) VALUES(?,?,'READONLY_REFERENCE',?,NULL,0,0,?)";

    private static void require(boolean valid,String part){
        if(!valid)throw new IllegalStateException("R31_INTEGRITY_LEGACY_EXPORT_"+part);
    }
    private static String reason(String spec){
        String reason;
        try {
            AlgorithmGenomeR908 g = AlgorithmGenomeR908.parse(spec);
            EnumSet<AlgorithmGenomeR908.Op> ops = EnumSet.noneOf(AlgorithmGenomeR908.Op.class);
            for (String line : spec.split("[;\\n]")) for (AlgorithmGenomeR908.Op op : AlgorithmGenomeR908.Op.values()) if (line.contains(op.name())) ops.add(op);
            boolean memory = ops.contains(AlgorithmGenomeR908.Op.WRITE_S) || ops.contains(AlgorithmGenomeR908.Op.WRITE_G) || ops.contains(AlgorithmGenomeR908.Op.LOAD_S) || ops.contains(AlgorithmGenomeR908.Op.LOAD_G) || ops.contains(AlgorithmGenomeR908.Op.LOAD_PEER);
            reason = memory ? "STATEFUL_MEMORY_PROGRAM_NOT_EXPRESSIBLE_IN_R27_AST" : "R908_PROFILE_INPUTS_X0_X13_HAVE_NO_BITWISE_R27_LEAF_EQUIVALENT";
            if (g == null) reason = "PARSE_NULL";
        } catch (RuntimeException parse) { reason = "GENOME_PARSE_FAILED:" + parse.getClass().getSimpleName(); }
        return reason;
    }

    private static boolean typed(Cursor c,String types){
        if(c.getColumnCount()!=types.length())return false;
        for(int j=0;j<types.length();j++){
            int type=types.charAt(j)=='T'?Cursor.FIELD_TYPE_STRING:types.charAt(j)=='I'?Cursor.FIELD_TYPE_INTEGER:Cursor.FIELD_TYPE_NULL;
            if(c.getType(j)!=type)return false;
        }
        return true;
    }
    private static long count(SQLiteDatabase db,String table){
        return android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+table,null);
    }
    private static String cache(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT payload_json,updated_at FROM r27_chart_cache WHERE panel_id='legacy' AND key='export'",null)){
            if(!c.moveToFirst())return null;
            require(typed(c,"TI"),"CACHE_TYPES");
            String raw=c.getString(0);
            Object decoded=JsonR27.parse(raw);
            require(c.getLong(1)>0&&decoded instanceof Map
                    &&Long.valueOf(c.getLong(1)).equals(((Map<?,?>)decoded).get("at"))
                    &&raw.equals(JsonR27.write(decoded)),"CACHE");
            return raw;
        }
    }
    private static String reference(SQLiteDatabase db,int i){
        try(Cursor c=db.rawQuery("SELECT source_table,status,reason,policy_hash,reproduced,compared,exported_at FROM r27_legacy_export WHERE source_id=?",new String[]{IDS[i]})){
            if(!c.moveToFirst())return null;
            require(typed(c,"TTTNIII"),"REFERENCE_TYPES");
            String reason=c.getString(2);
            require(TABLES[i].equals(c.getString(0))&&"READONLY_REFERENCE".equals(c.getString(1))
                    &&reason.endsWith(WEIGHTS)&&reason.substring(0,reason.length()-WEIGHTS.length()).matches("rows=(0|[1-9][0-9]*)")
                    &&c.isNull(3)&&c.getLong(4)==0&&c.getLong(5)==0&&c.getLong(6)>0,"REFERENCE");
            return reason;
        }
    }
    /** A page holds just the next unclassified policies and parent links. It never imports a score. */
    private static final class Page {
        final List<List<String>> edges=new ArrayList<>(),policies=new ArrayList<>();
        final List<String> refs=new ArrayList<>(),sources=new ArrayList<>();
        boolean missing;
        int size(){return edges.size()+policies.size();}
        Batch statements(long at,String summary){
            Batch b=new Batch();
            for(List<String> e:edges)b.add(EDGE,e.get(0),e.get(1),e.get(2),"R974_IMPORT",at,e.get(3));
            if(missing)b.add(MISSING,ABSENT,at);
            for(List<String> g:policies)b.add(CLASSIFY,g.get(0),GENOMES,g.get(1),at);
            for(int i=0;i<IDS.length;i++)b.add(REFERENCE,IDS[i],TABLES[i],refs.get(i),at);
            return b.add(SUMMARY,summary,at);
        }
        String fingerprint(String prior){
            // No wall clock, worker, fence or random salt. A changed reference may legitimately
            // return to an earlier row count, so bind it to the preceding durable input as well.
            return HashingSU1.fields("R35_LEGACY_PAGE_V1",prior,JsonR27.write(edges),JsonR27.write(policies),
                    JsonR27.write(refs),JsonR27.write(sources),String.valueOf(missing));
        }
        void checkRows(SQLiteDatabase db,long at,boolean exactTime){
            for(List<String> e:edges){
                try(Cursor c=db.rawQuery("SELECT operator,generation,origin,created_issue,created_at FROM r27_lineage WHERE child_hash=? AND parent_hash=? AND role=?",
                        new String[]{e.get(0),e.get(1),e.get(2)})){
                    require(c.moveToFirst()&&typed(c,"TITTI")&&"R974_IMPORT".equals(c.getString(0))&&c.getLong(1)==-1&&"R974".equals(c.getString(2))
                            &&e.get(3).equals(c.getString(3))&&(!exactTime||at==c.getLong(4)),"EDGE");
                }
            }
            for(List<String> g:policies)checkExport(db,g.get(0),GENOMES,"LEGACY_NOT_REPRODUCIBLE",g.get(1),exactTime?at:0);
            if(missing)checkExport(db,LINEAGE,LINEAGE,"ABSENT",ABSENT,at);
            for(int i=0;i<IDS.length;i++)checkExport(db,IDS[i],TABLES[i],"READONLY_REFERENCE",refs.get(i),at);
        }
    }
    private static void checkExport(SQLiteDatabase db,String id,String table,String state,String reason,long at){
        try(Cursor c=db.rawQuery("SELECT source_table,status,reason,policy_hash,reproduced,compared,exported_at FROM r27_legacy_export WHERE source_id=?",new String[]{id})){
            require(c.moveToFirst()&&typed(c,"TTTNIII")&&table.equals(c.getString(0))&&state.equals(c.getString(1))&&reason.equals(c.getString(2))
                    &&c.isNull(3)&&c.getLong(4)==0&&c.getLong(5)==0&&c.getLong(6)>0&&(at==0||c.getLong(6)==at),"OUTPUT");
        }
    }

    private static Page oldPage(SQLiteDatabase db,Map<?,?> summary,long at){
        Page page=new Page();
        // R27 at 419 did not store an input fingerprint. Rebuild its original operation order,
        // excluding new source rows which have never been exported.
        if(SchemaR27.tableExists(db,LINEAGE)){
            String sql="SELECT child_id,parent_id,parent_role,created_issue FROM r974_model_lineage s "
                    +"WHERE EXISTS(SELECT 1 FROM r27_lineage l WHERE l.child_hash=s.child_id AND l.parent_hash=s.parent_id "
                    +"AND l.role=s.parent_role AND l.origin='R974' AND l.created_at<=?) ORDER BY created_issue LIMIT 20000";
            try(Cursor c=db.rawQuery(sql,new String[]{Long.toString(at)})){
                while(c.moveToNext())page.edges.add(Arrays.asList(c.getString(0),c.getString(1),c.getString(2),c.getString(3)));
            }
        }
        page.missing=android.database.DatabaseUtils.longForQuery(db,
                "SELECT count(*) FROM r27_legacy_export WHERE source_id='r974_model_lineage' AND exported_at=?",
                new String[]{Long.toString(at)})==1;
        Map<String,Long> reasons=new LinkedHashMap<>();
        if(SchemaR27.tableExists(db,GENOMES)){
            String sql="SELECT genome_id,genome_spec FROM "+GENOMES+" g WHERE EXISTS(SELECT 1 FROM r27_legacy_export e "
                    +"WHERE e.source_id=g.genome_id AND e.source_table=? AND e.exported_at<=?) LIMIT 5000";
            try(Cursor c=db.rawQuery(sql,new String[]{GENOMES,Long.toString(at)})){
                while(c.moveToNext()){
                    String why=reason(c.getString(1));reasons.merge(why,1L,Long::sum);
                    page.policies.add(Arrays.asList(c.getString(0),why));
                }
            }
        }
        require(Long.valueOf(page.size()).equals(summary.get("importedRows"))
                &&reasons.equals(summary.get("notReproducibleReasons")),"HISTORY");
        return page;
    }
    private static void decode(List<List<String>> target,Object data,int arity){
        require(data instanceof List && ((List<?>)data).size()<=PAGE,"PAGE");
        for(Object item:(List<?>)data){
            require(item instanceof List&&((List<?>)item).size()==arity,"ROW");
            List<String> row=new ArrayList<>();
            for(Object value:(List<?>)item){require(value instanceof String,"FIELD");row.add((String)value);}
            target.add(row);
        }
    }
    private static final class Original {
        final String raw,key,input,receipt;
        final List<String> storedReferences=new ArrayList<>();
        Original(SQLiteDatabase db){
            raw=cache(db);
            for(int i=0;i<IDS.length;i++)storedReferences.add(reference(db,i));
            try(Cursor c=db.rawQuery("SELECT commit_key,payload_hash,input_snapshot,chunk_seq,operator_version,owner_epoch,fence,committed_at "
                    +"FROM r31_commit_receipt WHERE task_id=? AND operation='R27_LEGACY_EXPORT' ORDER BY rowid DESC LIMIT 1",new String[]{TASK})){
                if(!c.moveToFirst()){
                    require(raw==null,"MISSING_RECEIPT");
                    key=null;receipt=null;input="FIRST";return;
                }
                require(raw!=null,"MISSING_OUTPUT");
                require(typed(c,"TTTITTII"),"RECEIPT_TYPES");
                receipt=c.getString(1);
                key=c.getString(0);
                String hash=HashingSU1.sha(c.getString(2)),version=c.getString(4);
                long sequence=c.getLong(3);
                require(key.equals(HashingSU1.text(TASK+"|"+OP+"|"+hash+"|"+sequence+"|"+version))
                        &&sequence>=0&&version.startsWith("R31_RESEARCH_WRITE_V1|")&&!c.getString(5).isEmpty()
                        &&c.getLong(6)>0&&c.getLong(7)>0,"KEY");
                Map<?,?> m=(Map<?,?>)JsonR27.parse(raw);
                long at=(Long)m.get("at");
                boolean current=m.containsKey("sourceDigest");
                Page page;
                if(current){
                    input=HashingSU1.sha((String)m.get("sourceDigest"));
                    page=new Page();
                    decode(page.edges,m.get("edges"),4);decode(page.policies,m.get("policies"),2);
                    require(page.size()<=PAGE&&m.get("missing") instanceof Boolean,"PAGE_SIZE");
                    page.missing=(Boolean)m.get("missing");
                }else{
                    page=oldPage(db,m,at);
                    input=hash;
                }
                page.refs.addAll(storedReferences);
                page.checkRows(db,at,current);
                Batch b=page.statements(at,raw);
                if(current)guard(b,this,page,raw,at);
                require(receipt.equals(b.receiptPayloadR35(OP,TASK,hash,sequence,version)),"RECEIPT_PAYLOAD");
            }
        }
    }

    private static List<String> references(SQLiteDatabase db){
        List<String> refs=new ArrayList<>();
        for(String table:TABLES){
            long rows=SchemaR27.tableExists(db,table)?count(db,table):0;
            refs.add("rows="+rows+WEIGHTS);
        }
        return refs;
    }
    private static Page next(SQLiteDatabase db){
        Page page=new Page();
        if(SchemaR27.tableExists(db,LINEAGE)){
            String sql="SELECT child_id,parent_id,parent_role,created_issue FROM r974_model_lineage s "
                    +"WHERE NOT EXISTS(SELECT 1 FROM r27_lineage l WHERE l.child_hash=s.child_id AND l.parent_hash=s.parent_id AND l.role=s.parent_role) "
                    +"ORDER BY child_id,parent_id LIMIT "+PAGE;
            try(Cursor c=db.rawQuery(sql,null)){
                while(c.moveToNext())page.edges.add(Arrays.asList(c.getString(0),c.getString(1),c.getString(2),c.getString(3)));
            }
        }else page.missing=true;
        if(page.size()<PAGE&&SchemaR27.tableExists(db,GENOMES)){
            String sql="SELECT genome_id,genome_spec,status FROM "+GENOMES+" g "
                    +"WHERE NOT EXISTS(SELECT 1 FROM r27_legacy_export e WHERE e.source_id=g.genome_id) "
                    +"ORDER BY genome_id LIMIT "+(PAGE-page.size());
            try(Cursor c=db.rawQuery(sql,null)){
                while(c.moveToNext()){
                    String id=c.getString(0),spec=c.getString(1);
                    require(id!=null&&!id.isEmpty()&&!id.equals(LINEAGE)&&!Arrays.asList(IDS).contains(id),"GENOME_ID");
                    page.policies.add(Arrays.asList(id,reason(spec)));
                    page.sources.add(HashingSU1.fields(id,spec,c.getString(2)));
                }
            }
        }
        page.refs.addAll(references(db));
        return page;
    }
    private static void guard(Batch b,Original previous,Page page,String summary,long at){
        b.guardBefore(db->{
            if(!java.util.Objects.equals(previous.raw,cache(db)))return -1;
            for(int i=0;i<IDS.length;i++)if(!java.util.Objects.equals(previous.storedReferences.get(i),reference(db,i)))return -1;
            try(Cursor c=db.rawQuery("SELECT commit_key,payload_hash FROM r31_commit_receipt WHERE task_id=? AND operation='R27_LEGACY_EXPORT' ORDER BY rowid DESC LIMIT 1",new String[]{TASK})){
                if(c.moveToFirst()){
                    if(!typed(c,"TT")||!c.getString(0).equals(previous.key)||!c.getString(1).equals(previous.receipt))return -1;
                }else if(previous.key!=null)return -1;
            }
            if(page.missing==SchemaR27.tableExists(db,LINEAGE)||!page.refs.equals(references(db)))return -1;
            for(List<String> e:page.edges){
                try(Cursor c=db.rawQuery("SELECT parent_role,created_issue FROM r974_model_lineage WHERE child_id=? AND parent_id=?",
                        new String[]{e.get(0),e.get(1)})){
                    if(!c.moveToFirst()||!e.get(2).equals(c.getString(0))||!e.get(3).equals(c.getString(1)))return -1;
                }
            }
            for(int i=0;i<page.policies.size();i++){
                String id=page.policies.get(i).get(0);
                try(Cursor c=db.rawQuery("SELECT genome_spec,status FROM "+GENOMES+" WHERE genome_id=?",new String[]{id})){
                    if(!c.moveToFirst()||!page.sources.get(i).equals(HashingSU1.fields(id,c.getString(0),c.getString(1))))return -1;
                }
            }
            return 0;
        });
        b.guardAfter(db->{
            page.checkRows(db,at,true);
            require(summary.equals(cache(db)),"WRITE_READBACK");
            return 0;
        });
    }
    static ResearchPoolR27.Outcome step(ResearchPoolR27.Worker worker)throws Exception{
        RuntimeCoordinatorR26.Claim owner=RuntimeCoordinatorR26.currentClaimR30();
        if(owner==null||!TASK.equals(owner.task))throw new IllegalStateException("R31_DEPENDENCY_TASK_CLAIM_REQUIRED");
        SQLiteDatabase db=worker.ro;
        Original previous=new Original(db);
        Page page=next(db);
        long policies=0;
        Map<String,Long> reasons=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery("SELECT reason,count(*) FROM r27_legacy_export WHERE source_table=? AND status='LEGACY_NOT_REPRODUCIBLE' GROUP BY reason",new String[]{GENOMES})){
            while(c.moveToNext()){
                reasons.put(c.getString(0),c.getLong(1));
                policies+=c.getLong(1);
            }
        }
        long links=count(db,"r27_lineage WHERE origin='R974' AND operator='R974_IMPORT'");
        boolean unchanged=previous.raw!=null&&page.size()==0&&page.refs.equals(previous.storedReferences);
        if(page.missing){
            long missing=count(db,"r27_legacy_export WHERE source_id='r974_model_lineage'");
            if(missing!=0)checkExport(db,LINEAGE,LINEAGE,"ABSENT",ABSENT,0);
            unchanged&=missing!=0;
        }
        if(unchanged)return ResearchPoolR27.Outcome.verifiedLegacySurvey("NO_NEW_EVENT:verified legacy export",policies);

        long at=System.currentTimeMillis();
        String input=page.fingerprint(previous.input);
        for(List<String> g:page.policies)reasons.merge(g.get(1),1L,Long::sum);
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("importedRows",policies+links+page.size());data.put("notReproducibleReasons",reasons);
        data.put("at",at);data.put("sourceDigest",input);
        data.put("edges",page.edges);data.put("policies",page.policies);data.put("missing",page.missing);
        String summary=JsonR27.write(data);
        Batch batch=page.statements(at,summary);
        guard(batch,previous,page,summary,at);
        long cursor=policies+page.policies.size();
        if(!page.policies.isEmpty()){
            long latest=count(db,GENOMES);
            require(latest>=cursor&&cursor>=owner.cursor,"POLICY_CURSOR");
            ResearchStoreR30R1.appendOwnedProgress(batch,-1,
                    new ResearchStoreR30R1.Facts(cursor,latest,latest-cursor,null,null,input));
        }
        RuntimeR27.submit(worker,OP,batch,false,input);
        Original committed=new Original(db);
        require(summary.equals(committed.raw)&&input.equals(committed.input),"COMMIT_READBACK");
        return page.size()==0?ResearchPoolR27.Outcome.verifiedLegacySurvey("NO_NEW_EVENT:legacy references only",cursor)
                :ResearchPoolR27.Outcome.progress(page.size(),cursor);
    }
}
