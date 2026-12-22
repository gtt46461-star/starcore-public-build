package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** Keyset scan owned by a single consumer. The saved values are addresses,
 * never trusted parents. Re-read every participant from the active snapshot.
 * For pairs the frontier is (anchor, partner), in strict increasing order.
 * An anchor never relies on its partner being on the same physical page. */
final class ResearchRotationR24 {
    static final String PANEL="r335-research-policy-scan";
    private static final String SELECT="SELECT policy_hash,CASE WHEN length(CAST(spec_json AS BLOB))<=65536 THEN spec_json END,birth_generation FROM r27_policy WHERE dataset_hash=? AND state IN ('ACTIVE','BORN') AND policy_hash";
    private static final int PAGE=64;
    final List<PolicySpecR27> policies=new ArrayList<>(8);
    final List<Map<String,Object>> rejected=new ArrayList<>();
    final String identity,scope;
    private final boolean pairs;
    private final int take;
    private String after="",anchor="";
    private int examined;
    int generation;

    private ResearchRotationR24(String dataset,long revision,String scope) {
        this.scope=scope;
        identity=dataset+"|"+revision;
        pairs="OBSERVATORY:R08".equals(scope)||"OBSERVATORY:R07".equals(scope)||"OBSERVATORY:R12".equals(scope)||
                "MATRICES:TEACHER_DIVERSITY".equals(scope)||"MATRICES:ALGORITHM_COMPLEMENTARITY".equals(scope);
        // These producers operate on one original. Advancing by a whole
        // page after computing on the first original silently skips seven.
        take=("OBSERVATORY:R05".equals(scope)||"OBSERVATORY:R13".equals(scope)||
              scope.startsWith("MATRICES:"))?1:8;
    }

    static ResearchRotationR24 read(SQLiteDatabase db,String dataset,long revision,String scope){
        ResearchRotationR24 page=new ResearchRotationR24(dataset,revision,scope);
        page.restore(db);
        page.advance(db,dataset);
        return page;
    }
    private static String address(Object o){return o instanceof String&&((String)o).matches("[a-f0-9]{64}")?(String)o:"";}
    private void restore(SQLiteDatabase db){
        try(Cursor q=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=? AND length(CAST(payload_json AS BLOB))<=65536",new String[]{PANEL,scope})){
            if(!q.moveToFirst())return;
            try {
                Object value=JsonR27.parse(q.getString(0));
                if(!(value instanceof Map))return;
                Map<?,?> m=(Map<?,?>)value;
                if(!identity.equals(m.get("identity"))||!"KEYSET_R24".equals(m.get("format")))return;
                after=address(m.get("after"));
                String a=address(m.get("anchor"));
                if(pairs&&a.compareTo(after)<0)anchor=a;
            }catch(IllegalArgumentException malformed){anchor=after="";}
        }
    }
    private PolicySpecR27 parse(Cursor q){
        String hash=q.getString(0);examined++;
        try {
            if(q.isNull(1))throw new IllegalArgumentException("NULL_OR_OVERSIZE_PARENT");
            PolicySpecR27 p=PolicySpecR27.parse(q.getString(1));
            if(!p.policyHash().equals(hash)||!BoardMatrixR24.legal(p))throw new IllegalArgumentException("R335_RESEARCH_POLICY_CONTRACT");
            if(!BoardMatrixR24.accepts(scope,p))return null;
            return p;
        }catch(IllegalArgumentException|IllegalStateException invalid){
            Error fatal=FailureDispositionR31.processFatalCause(invalid);if(fatal!=null)throw fatal;
            if(MatrixResearchR30R1.isStorageFaultR31(invalid)||FailureDispositionR31.classify(invalid).disposition!=FailureDispositionR31.Disposition.FAULT)throw invalid;
            Map<String,Object> bad=new LinkedHashMap<>();bad.put("policyHash",hash);
            String why=invalid.getClass().getSimpleName()+":"+invalid.getMessage();
            bad.put("reason",why.substring(0,Math.min(160,why.length())));
            bad.put("disposition","ISOLATED_ORIGINAL_RETAINED");rejected.add(Collections.unmodifiableMap(bad));
            return null;
        }
    }
    private void advance(SQLiteDatabase db,String dataset) {
        PolicySpecR27 left=null;int birth=0;
        if(!anchor.isEmpty()){
            try(Cursor q=db.rawQuery(SELECT+"=? LIMIT 1",new String[]{dataset,anchor})){
                if(q.moveToFirst()){left=parse(q);birth=q.getInt(2);}
            }
            if(left==null){after=anchor;anchor="";}
        }
        int limit=PAGE-examined;
        try(Cursor q=db.rawQuery(SELECT+">? ORDER BY policy_hash LIMIT "+limit,new String[]{dataset,after})){
            while(q.moveToNext()){
                if((examined&7)==0)CooperativeContinuationR26.poll();
                after=q.getString(0);PolicySpecR27 p=parse(q);
                if(p==null)continue;
                if(!pairs){
                    policies.add(p);generation=Math.max(generation,q.getInt(2));
                    if(policies.size()==take)return;
                }else if(left==null){
                    left=p;birth=q.getInt(2);anchor=after;
                }else if(left.position==p.position&&(!"OBSERVATORY:R07".equals(scope)||left.position!=0||BoardMoleculeR24.pair(left,p))){
                    policies.add(left);policies.add(p);generation=Math.max(birth,q.getInt(2));return;
                }
            }
        }
        // At EOF the next anchor is the immediate valid successor of the
        // previous anchor, including rows skipped while looking for a mate.
        if(examined<PAGE) {
            if(pairs&&left!=null){
                after=anchor;anchor="";
                if("OBSERVATORY:R07".equals(scope)&&"add".equals(left.ast.op)){
                    policies.add(left);generation=birth;
                }
            }else after="";
        }
    }

    Map<String,Object> snapshot(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("format","KEYSET_R24");m.put("identity",identity);m.put("after",after);m.put("anchor",anchor);
        m.put("examined",examined);m.put("rejected",rejected);
        m.put("selected",MatrixEvidenceR30R1.names(policies));
        m.put("authority","BOUNDED_KEYSET_SCHEDULING_HINT_ONLY");return m;
    }
    void append(ResearchWriteQueueR27.Batch b,long now){
        b.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",PANEL,scope,JsonR27.write(snapshot()),now);
    }
}
