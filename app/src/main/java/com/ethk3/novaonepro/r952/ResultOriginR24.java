package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;

/** Dispatch from the recorded creator before touching the proposal bytes. Both
 * representations of a bound CREATE require the same cohort and registered child.
 * This decoder cannot admit an action, change its endpoints or write a result. */
public final class ResultOriginR24 {
    private ResultOriginR24(){}
    public static final String TABLE="r24_result_origin_rejection";
    static final String BOUND="BOUND_FEATURE_COHORT";
    public static void install(SQLiteDatabase db){
        for(String ddl:definitionsR35())db.execSQL(ddl);
    }
    public static String[] definitionsR35(){
        return new String[]{
            "CREATE TABLE IF NOT EXISTS "+TABLE+"(action_id TEXT NOT NULL,original TEXT NOT NULL,"
                +"reason TEXT NOT NULL,first_at INTEGER NOT NULL,retry_at INTEGER NOT NULL,attempts INTEGER NOT NULL,"
                +"PRIMARY KEY(action_id,original))"
        };
    }
    public static final class Invalid extends IllegalArgumentException {
        Invalid(String message){super(message);}
    }
    private static void need(boolean ok,String reason){if(!ok)throw new Invalid(reason);}
    private static String hash(String text){return V51ChecksumEngine.sha256(text);}
    public static final class Proof {
        public final String original,protocol,source,action,finding,child,parent,parentLife;
        final String wire,ast,childDigest,cohort;
        Proof(Row r,String protocol,String parentLife,String cohort){
            this.original=r.original;this.protocol=protocol;this.parentLife=parentLife;
            this.action=r.action;this.finding=r.finding;this.child=r.child;this.source=r.source;
            this.wire=r.wire;this.ast=r.ast;this.childDigest=r.childDigest;this.cohort=cohort;
            this.parent=parentLife==null?child:r.parent;
        }
        /** A short in-transaction fence. Re-read the immutable identity, never
         * parse or train a network while holding the sole writer. */
        public void guard(SQLiteDatabase db){
            if(!db.inTransaction())throw new IllegalStateException("RESULT_ORIGIN_REQUIRES_TX");
            Row row=read(db,action);
            need(original.equals(row.original)&&wire.equals(row.wire)&&ast.equals(row.ast)
                    &&childDigest.equals(row.childDigest),"RESULT_ORIGIN_CHANGED");
            if(cohort!=null)try(Cursor c=db.rawQuery("SELECT 1 FROM "+BoundAtomLifecycleR80.COHORT+
                    " WHERE cohort_hash=? AND action_id=? AND child_id=? AND ast_hash=? AND selection_issue=?"+
                    " AND state IN('REGISTERED','RETIRED') AND ready_n=421",
                    new String[]{cohort,action,child,childDigest,source})){
                need(c.moveToFirst(),"RESULT_COHORT_CHANGED");
            }
        }
    }
    private static final class Row {
        String action,finding,child,wire,type,operator,evidence,parents,protocol,source,boundary,problem,ast,
                parent,childDigest,intent,registered,version,originBody,original;
        long seed;
        boolean linked;
    }
    private static Row read(SQLiteDatabase db,String action){
        try(Cursor c=db.rawQuery("SELECT a.finding_id,a.child_id,a.proposal_json,a.action_type,a.operator,a.evidence_hash,"
                +"a.parent_hashes_json,a.protocol_hash,a.seed,b.source_issue,b.selection_boundary,b.evidence_hash,b.boundary_hash,"
                +"f.problem_type,f.evidence_hash,f.candidate_version,f.evidence_json,k.ast,k.structural_hash,k.parent_id,"
                +"k.intent_id,k.created_issue,a.planned_endpoint,"
                +"EXISTS(SELECT 1 FROM research_finding_evidence_v2 x WHERE x.finding_id=a.finding_id "
                +"AND x.evidence_hash=a.evidence_hash AND x.source_issue=b.source_issue) FROM research_action_v2 a"
                +" LEFT JOIN research_action_input_boundary_cp12 b ON b.action_id=a.action_id"
                +" LEFT JOIN research_finding_v2 f ON f.finding_id=a.finding_id"
                +" LEFT JOIN r952_candidate k ON k.candidate_id=a.child_id"
                +" WHERE a.action_id=? AND a.state='WAIT_FUTURE' AND a.child_id IS NOT NULL",new String[]{action})){
            need(c.moveToFirst(),"RESULT_ACTION_MISSING");
            Row r=new Row();r.action=action;r.finding=c.getString(0);r.child=c.getString(1);
            r.wire=c.getString(2);r.type=c.getString(3);r.operator=c.getString(4);r.evidence=c.getString(5);
            r.parents=c.getString(6);r.protocol=c.getString(7);r.seed=c.getLong(8);
            r.source=c.getString(9);r.boundary=c.getString(10);r.problem=c.getString(13);
            r.version=c.getString(15);r.originBody=c.getString(16);r.ast=c.getString(17);
            r.childDigest=c.getString(18);r.parent=c.getString(19);r.intent=c.getString(20);r.registered=c.getString(21);
            StringBuilder stamp=new StringBuilder("RESULT_ORIGINAL_R24|").append(action);
            for(int i=0;i<=23;i++){
                String value=c.getString(i);
                stamp.append('|').append(value==null?-1:value.length()).append(':').append(value);
            }
            r.original=hash(stamp.toString());
            r.linked=r.evidence!=null&&r.evidence.equals(c.getString(11))&&(r.evidence.equals(c.getString(14))||c.getInt(23)==1)
                    &&hash("CP12_ACTION_BOUNDARY|"+action+'|'+r.source+'|'+r.boundary+'|'+r.evidence).equals(c.getString(12))
                    &&c.getInt(22)==360;
            return r;
        }
    }
    /** Only a registered cohort can use either the legacy AST wire or this reference. */
    static String boundWire(BoundAtomLifecycleR80.Cohort c){
        Map<String,Object> m=new TreeMap<>();
        m.put("revision","R24_BOUND_ACTION_1");m.put("source",BOUND);
        m.put("cohort",c.hash);m.put("astHash",c.astHash);m.put("manifest",c.manifest);
        m.put("selectionIssue",c.selectionIssue);
        m.put("bindings",new ArrayList<>(new TreeSet<>(c.ast.graphSpec.manifest.bindingHashes)));
        return StrictCanonicalJson.writeContext(m);
    }
    private static String boundEvidence(BoundAtomLifecycleR80.Cohort c){
        return hash("R80_FRESH_BOUND_ACTION|"+c.hash+'|'+c.astHash+'|'+c.selectionIssue);
    }
    static boolean pendingBound(SQLiteDatabase db,ResearchDirectorR952.PreparedEvolution child,
            CandidateAstR952 ast,String wire){
        if(!child.candidateId.startsWith("R80-BOUND-"))return false;
        String action=child.actionId,cohort;
        try(Cursor c=db.rawQuery("SELECT j.cohort_hash FROM "+BoundAtomLifecycleR80.COHORT+" j"
                +" JOIN research_action_v2 a ON a.action_id=j.action_id JOIN research_finding_v2 f ON f.finding_id=a.finding_id"
                +" WHERE a.action_id=? AND j.child_id=? AND a.operator='CREATE' AND a.state='PROPOSED' AND f.problem_type=?"
                +" AND j.state='PROPOSED' AND j.intent_id=? AND j.ready_n=421 AND j.ast_hash=? AND j.ast=?",
                new String[]{action,child.candidateId,BOUND,child.intentId,ast.structuralHash,ast.canonical})){
            need(c.moveToFirst(),"R80_PENDING_SOURCE");cohort=c.getString(0);need(!c.moveToNext(),"R80_PENDING_AMBIGUOUS");
        }
        BoundAtomLifecycleR80.Cohort c=BoundAtomLifecycleR80.readR80(db,cohort);
        String evidence=boundEvidence(c);
        need(evidence.equals(child.expectedActionEvidenceHash)&&hash("R80_ACTION|"+evidence).equals(action)
                &&(ast.canonical.equals(wire)||boundWire(c).equals(wire)),"R80_PENDING_WIRE");
        return true;
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> obj(Object o){
        need(o instanceof Map,"R80_PARENT_SHAPE");return (Map<String,Object>)o;
    }
    private static String key(Map<String,Object> m,String field){
        Object o=m.get(field);need(o instanceof String&&!((String)o).isEmpty(),"RESULT_FIELD_"+field);return (String)o;
    }
    private static void boundParents(SQLiteDatabase db,Row r,BoundAtomLifecycleR80.Cohort c){
        Map<String,Object> selection=StrictCanonicalJson.readContextObject(c.selection);
        need(BoundAtomLifecycleR80.REVISION.equals(selection.get("revision"))
                &&BoundAtomLifecycleR80.ROLE.equals(selection.get("role"))&&c.source.equals(selection.get("sourceIssue"))
                &&String.valueOf(c.ast.position).equals(String.valueOf(selection.get("position")))
                &&selection.get("parents") instanceof List,"R80_SELECTION");
        List<?> parents=(List<?>)selection.get("parents");
        need(parents.size()==2,"R80_PARENT_COUNT");
        TreeMap<String,String> models=new TreeMap<>();
        TreeSet<String> identities=new TreeSet<>();
        try(Cursor p=db.rawQuery("SELECT p.ordinal,p.candidate_id,p.freeze_hash,p.model_hash,p.learner_id,"
                +"p.learner_ast_hash,p.position,l.parent_role,l.evidence_hash,l.created_issue,l.parent_ast,"
                +"k.ast,k.structural_hash FROM "+BoundAtomLifecycleR80.PARENT+" p"
                +" JOIN r952_candidate k ON k.candidate_id=p.learner_id"
                +" JOIN "+ComputationReceiptR974.LINEAGE+" l ON l.parent_id=p.learner_id AND l.child_id=?"
                +" WHERE p.cohort_hash=? ORDER BY p.ordinal",new String[]{r.child,c.hash})){
            for(int i=0;i<2;i++){
                need(p.moveToNext()&&p.getInt(0)==i,"R80_PARENT_LINEAGE_MISSING");
                Map<String,Object> ref=obj(parents.get(i));
                need(key(ref,"candidate").equals(p.getString(1))&&key(ref,"freeze").equals(p.getString(2))
                        &&key(ref,"model").equals(p.getString(3))&&key(ref,"learner").equals(p.getString(4))
                        &&key(ref,"learnerAst").equals(p.getString(5))&&p.getInt(6)==c.ast.position
                        &&String.valueOf(c.ast.position).equals(String.valueOf(ref.get("position")))
                        &&(i==0?"PRIMARY":"FUSION_SECONDARY").equals(p.getString(7))
                        &&r.evidence.equals(p.getString(8))&&r.registered.equals(p.getString(9))
                        &&p.getString(10).equals(p.getString(11))&&p.getString(5).equals(p.getString(12))
                        &&CandidateAstR952.parse(p.getString(10)).structuralHash.equals(p.getString(5))
                        &&(i==0?r.parent.equals(p.getString(4)):!r.parent.equals(p.getString(4))),"R80_PARENT_MISMATCH");
                models.put(p.getString(1),p.getString(3));identities.add(p.getString(5));
            }
            need(!p.moveToNext()&&models.size()==2&&identities.size()==2
                    &&StrictCanonicalJson.writeContext(new ArrayList<>(identities)).equals(r.parents),"R80_PARENT_BINDINGS");
        }
        Set<String> expected=new HashSet<>(c.ast.graphSpec.manifest.bindingHashes);
        need(!expected.isEmpty(),"R80_MISSING_BINDING_MANIFEST");
        try(Cursor b=db.rawQuery("SELECT binding_hash,atom_id,candidate_version,model_hash,created_issue "
                +"FROM research_atom_binding_v2 WHERE cohort_hash=?",new String[]{c.hash})){
            Set<String> used=new HashSet<>();
            while(b.moveToNext()){
                String id=b.getString(2),model=b.getString(3);
                need(model.equals(models.get(id))&&c.source.equals(b.getString(4))
                        &&BoundAtomLifecycleR80.bindingHashR80(b.getString(1),id,model,c.hash).equals(b.getString(0))
                        &&expected.remove(b.getString(0)),"R80_BINDING_IDENTITY");
                used.add(id);
            }
            need(expected.isEmpty()&&used.equals(models.keySet()),"R80_BINDING_INCOMPLETE");
        }
    }

    private static Proof bound(SQLiteDatabase db,Row r){
        String key;
        try(Cursor row=db.rawQuery("SELECT cohort_hash FROM "+BoundAtomLifecycleR80.COHORT+
                " WHERE action_id=? AND child_id=? LIMIT 2",new String[]{r.action,r.child})){
            need(row.moveToFirst(),"R80_COHORT_MISSING");
            key=row.getString(0);need(!row.moveToNext(),"R80_COHORT_AMBIGUOUS");
        }
        BoundAtomLifecycleR80.Cohort c=BoundAtomLifecycleR80.readR80(db,key);
        need(c!=null&&("REGISTERED".equals(c.state)||"RETIRED".equals(c.state))
                &&c.ready==BoundAtomLifecycleR80.FEATURE_PREFIX&&r.source.equals(c.selectionIssue)
                &&r.child.equals("R80-BOUND-"+c.astHash.substring(0,24))&&r.child.equals(r.version)
                &&r.intent.equals(c.intent)&&r.ast.equals(c.ast.canonical)&&r.childDigest.equals(c.astHash)
                &&r.originBody.equals(c.selection)&&"CREATE".equals(r.operator)
                &&"NEW_FAMILY".equals(r.type)&&r.seed==0,"R80_CHILD_MISMATCH");
        String e=boundEvidence(c);
        need(e.equals(r.evidence)&&hash("R80_ACTION|"+e).equals(r.action)
                &&hash("R80_FINDING|"+e).equals(r.finding)
                &&hash("R80_EXPERIMENT|"+e).equals(r.protocol),"R80_ACTION_IDENTITY");
        String decoder;
        if(r.wire.startsWith("AST3:")){
            CandidateAstR952 ast=CandidateAstR952.parse(r.wire);
            need(c.astHash.equals(ast.structuralHash)&&c.ast.canonical.equals(ast.canonical)
                    &&r.wire.equals(ast.canonical),"R80_ORIGINAL_AST");
            decoder="R80_VERIFIED_AST3";
        }else{
            // Equality with the rebuilt reference is stronger than field presence.
            need(boundWire(c).equals(r.wire),"R80_BOUND_REFERENCE");
            decoder="R24_BOUND_ACTION_1";
        }
        boundParents(db,r,c);
        return new Proof(r,decoder,null,key);
    }
    private static Proof created(SQLiteDatabase db,Row r,Map<String,Object> p){
        need("NEW_FAMILY".equals(r.type)&&r.seed==0&&r.child.equals(r.version),"RESULT_CREATOR_CHILD");
        if("NEW_FAMILY_FOUNDATION".equals(r.problem)){
            try(Cursor c=db.rawQuery("SELECT family,source_hash,ast_hash,ast,source_issue FROM "
                    +ModernFamilyFactoryCP12.CREATION+" WHERE action_id=? AND candidate_id=? AND state='REGISTERED'",
                    new String[]{r.action,r.child})){
                need(c.moveToFirst()&&c.getString(0).equals(p.get("family"))&&r.childDigest.equals(c.getString(2))
                        &&r.ast.equals(c.getString(3))&&r.source.equals(c.getString(4))
                        &&r.evidence.equals(hash("CP12_FAMILY_EVIDENCE|"+c.getString(0)+'|'+c.getString(1)+'|'+r.childDigest))
                        &&r.action.equals(hash("CP12_FAMILY_ACTION|"+r.evidence))
                        &&r.protocol.equals(hash("CP12_FAMILY_EXPERIMENT|"+r.evidence))
                        &&"[]".equals(r.parents),"RESULT_FAMILY_IDENTITY");
            }
        }else if("LONG_SUMMARY_CHILD_R81".equals(r.problem)){
            boolean open=r.child.startsWith(LongOpenR24.PREFIX);
            if(open)LongOpenR24.verify(db,r.action,r.child,"REGISTERED",r.wire);
            try(Cursor c=db.rawQuery("SELECT source_hash,epoch_hash,ast_hash,ast,source_issue,parent_id,parent_hash,"
                    +"coverage_hash FROM "+(open?LongOpenR24.OPEN:LongCandidateLifecycleR81.CREATION)
                    +" WHERE action_id=? AND candidate_id=? AND state='REGISTERED'",new String[]{r.action,r.child})){
                need(c.moveToFirst()&&r.problem.equals(p.get("source"))&&c.getString(1).equals(p.get("epochHash"))
                        &&c.getString(7).equals(p.get("coverageHash"))&&r.childDigest.equals(c.getString(2))
                        &&r.ast.equals(c.getString(3))&&r.source.equals(c.getString(4))&&r.parent.equals(c.getString(5))
                        &&r.parents.equals(StrictCanonicalJson.writeContext(Collections.singletonList(c.getString(6))))
                        &&r.evidence.equals(hash("R81_LONG_EVIDENCE|"+c.getString(0)+'|'+r.childDigest+'|'+c.getString(7)))
                        &&r.action.equals(hash("R81_LONG_ACTION|"+r.evidence))
                        &&r.protocol.equals(hash("R81_LONG_EXPERIMENT|"+r.evidence)),"RESULT_LONG_IDENTITY");
            }
        }else if("SCALAR_COMPOSITION".equals(r.problem)){
            String work=key(p,"work");
            need(r.childDigest.equals(p.get("ast"))&&r.source.equals(p.get("cutoff"))
                    &&r.wire.equals(r.originBody)&&hash(r.wire).equals(r.evidence)
                    &&hash("R24_RULE_ACTION_V1|"+work).equals(r.action)
                    &&hash("R24_RULE_FINDING|"+work).equals(r.finding)
                    &&hash("R24_SCALAR_COMPOSITION|"+r.evidence).equals(r.protocol)
                    &&"UNTRAINED_RESEARCH_ONLY".equals(p.get("role"))&&"[]".equals(r.parents),"RESULT_RULE_IDENTITY");
        }else throw new Invalid("RESULT_CREATOR_UNKNOWN");
        return new Proof(r,r.problem,null,null);
    }

    private static Proof decode(SQLiteDatabase db,Row r){
        need(r.linked&&r.wire!=null&&r.ast!=null&&r.problem!=null&&r.parent!=null&&r.childDigest!=null
                &&TargetIssueResolver.isValid(r.source)&&TargetIssueResolver.next(r.source).targetIssue.equals(r.boundary),
                "RESULT_ORIGINAL_OR_BOUNDARY");
        CandidateAstR952 ast=CandidateAstR952.parse(r.ast);
        need(r.ast.equals(ast.canonical)&&r.childDigest.equals(ast.structuralHash),"RESULT_CHILD_GRAPH");
        if(BOUND.equals(r.problem))return bound(db,r);
        need(!r.wire.startsWith("AST3:")&&!r.child.startsWith("R80-BOUND-"),"RESULT_UNREGISTERED_BOUND_PREFIX");
        Map<String,Object> p=StrictCanonicalJson.readContextObject(r.wire);
        if("CREATE".equals(r.operator))return created(db,r,p);
        need(hash(r.wire).equals(r.protocol)&&r.source.equals(p.get("source_issue"))
                &&r.parent.equals(p.get("parent_id"))&&!r.parent.isEmpty()
                &&Boolean.FALSE.equals(p.get("real_authority")),"RESULT_PROPOSAL_PARENT_OR_SOURCE");
        boolean cal=CalibrationRepairR75.OPERATOR.equals(r.operator);
        if(cal||DevelopmentFeatureRepairR78.OPERATOR.equals(r.operator)){
            need("MUTATE".equals(r.type)&&r.ast.equals(p.get("ast"))&&r.childDigest.equals(p.get("ast_hash"))
                    &&r.parents.equals(StrictCanonicalJson.writeContext(Collections.singletonList(key(p,"parent_hash"))))
                    &&r.evidence.equals(p.get(cal?"source_evidence":"evidence_hash")),"RESULT_REPAIR_CHILD");
            if(cal)need("R75_CALIBRATION_REPAIR_1".equals(p.get("revision"))
                    &&"CALIBRATION_DIAGNOSTIC_NOT_DEV_OR_FORMAL".equals(p.get("role"))
                    &&hash("R75_CAL_ACTION|"+r.evidence).equals(r.action),"RESULT_CAL_PROTOCOL");
            else need(r.operator.equals(p.get("revision"))
                    &&"DEVELOPMENT_COVERAGE_DIAGNOSTIC_NOT_FUTURE".equals(p.get("role"))
                    &&hash("R78_DEV_REPAIR_ACTION|"+key(p,"source_hash")).equals(r.action),"RESULT_DEV_PROTOCOL");
            return new Proof(r,r.operator,null,null);
        }
        need("CP12_RESEARCH_ACTION_1".equals(p.get("revision"))&&r.finding.equals(p.get("finding_id"))
                &&r.evidence.equals(p.get("evidence_hash"))&&r.type.equals(p.get("action_type"))
                &&r.operator.equals(p.get("operator"))&&r.boundary.equals(p.get("selection_boundary"))
                &&hash("RESEARCH_ACTION_CP12|"+r.finding+'|'+r.protocol+'|'+r.seed).equals(r.action)
                &&Boolean.TRUE.equals(p.get("formal_future_only")),"RESULT_RESEARCH_PROTOCOL");
        String life=key(p,"parent_lifetime");
        TreeSet<String> parents=new TreeSet<>();parents.add(key(p,"parent_hash"));
        if(!"".equals(p.get("secondary_id")))parents.add(key(p,"secondary_hash"));
        need(StrictCanonicalJson.writeContext(new ArrayList<>(parents)).equals(r.parents),"RESULT_PARENT_LIST");
        return new Proof(r,"CP12_RESEARCH_ACTION_1",life,null);
    }
    public static Proof validate(SQLiteDatabase db,String action){
        Row row=read(db,action);
        try{return decode(db,row);}
        catch(Invalid cause){throw cause;}
        catch(IllegalArgumentException|IllegalStateException|ClassCastException|NullPointerException parse){
            throw new Invalid("RESULT_MALFORMED_ORIGINAL_"+parse.getClass().getSimpleName());
        }
    }

    /** Exclude only the failing action temporarily. Its original row and future
     * endpoints remain untouched. Repairs can be reassessed after the cooldown. */
    public static boolean reject(SQLiteDatabase db,String action,String reason,long now){
        if(!db.inTransaction())throw new IllegalStateException("RESULT_REJECT_TX");
        if(!SchemaDomainCoordinatorR926.originReadyR35(db))return false;
        Row r=read(db,action);
        db.execSQL("INSERT OR IGNORE INTO "+TABLE+" VALUES(?,?,?,?,?,0)",
                new Object[]{action,r.original,reason,now,now});
        db.execSQL("UPDATE "+TABLE+" SET retry_at=?,attempts=attempts+1,reason=? WHERE action_id=? AND original=?",
                new Object[]{Math.addExact(now,60_000L),reason,action,r.original});
        return true;
    }
    public static String next(SQLiteDatabase db,String cursor,long now){
        if(!SchemaDomainCoordinatorR926.originReadyR35(db))return "";
        for(int pass=0;pass<2;pass++)try(Cursor c=db.rawQuery(
            "SELECT a.action_id FROM research_action_v2 a WHERE a.state='WAIT_FUTURE' AND a.child_id IS NOT NULL"
            +" AND a.action_id>? AND NOT EXISTS(SELECT 1 FROM "+TABLE
            +" x WHERE x.action_id=a.action_id AND x.retry_at>?) ORDER BY a.action_id LIMIT 1",
            new String[]{pass==0?cursor:"",Long.toString(now)})){
            if(c.moveToFirst())return c.getString(0);
        }
        return "";
    }
}
