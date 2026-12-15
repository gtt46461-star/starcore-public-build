package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.AssetProgressR24.Stage.*;

/** Original R27 program, probe and training identities. A parameter
 * variant may have been trained and used without creating a new shape. */
public final class DevelopmentRosterR24 {
    private final Map<String,String> actors=new HashMap<>();
    private final AssetProgressR24 out;
    private final SQLiteDatabase db;
    private final CancellationSignal cancel;
    private static final String PREFIX=MainlineFreezeProofR31.PREFIX;
    private static final String SPEC="CASE WHEN length(CAST(p.spec_json AS BLOB)) BETWEEN 2 AND 524288 THEN p.spec_json END";
    public DevelopmentRosterR24(AssetProgressR24 out,SQLiteDatabase db,CancellationSignal cancel){
        this.out=out;this.db=db;this.cancel=cancel;
    }
    public String actor(String version){return actors.getOrDefault(version,version);}
    private void check(){if(cancel!=null)cancel.throwIfCanceled();}
    private boolean table(String name){
        if(SchemaR27.tableExists(db,name))return true;
        out.missing(name,"MISSING_ORIGINAL_TABLE");
        return false;
    }
    private static String hash(String raw){return HashingSU1.text(raw);}
    private static String shortState(String text){
        if(text==null||!text.matches("[A-Z0-9_]{1,72}"))return "UNSPECIFIED";
        return text;
    }
    private void catalog(){
        if(!table(FormulaCatalogR24.TABLE)||!table("r27_policy"))return;
        String sql="SELECT f.policy,f.program,f.idea,f.strategy,f.structure,f.probe,f.actions,f.source,f.proof,"+
                SPEC+",p.state,p.state_reason FROM "+FormulaCatalogR24.TABLE+
                " f LEFT JOIN r27_policy p ON p.policy_hash=f.policy ORDER BY f.policy";
        try(Cursor c=db.rawQuery(sql,null,cancel)){
            while(c.moveToNext()){
                check();
                String id=PREFIX+c.getString(0);
                if(c.isNull(9)||"REJECTED".equals(c.getString(10))){
                    out.block(structure,id,"PROGRAM_UNAVAILABLE");continue;
                }
                FormulaCatalogR24.Entry e=FormulaCatalogR24.Entry.read(c);
                var p=PolicySpecR27.parse(c.getString(9));
                var m=new FormulaMechanismR24(p);
                if(!p.policyHash().equals(e.policy)||!e.program.equals(FormulaIdentityR341.programR24(p))
                        ||!e.structure.equals(FormulaIdentityR341.structure(p))||
                        !m.idea.equals(e.idea)||!m.strategy.equals(e.strategy))
                    throw new IllegalArgumentException("R24_ROSTER_REBOUND");
                if(!m.substantive){
                    out.block(structure,id,"DESCRIPTOR_OR_CONTROL");
                    out.block(behavior,id,"DESCRIPTOR_OR_CONTROL");continue;
                }
                String role=shortState(c.getString(10))+"|"+shortState(c.getString(11))+"|"+e.idea+"|"+e.strategy;
                out.add(structure,id,id,e.structure,role,e.proof);
                if(!"OBSERVED_PROBE".equals(e.source)||e.probe.isEmpty()||!Batch2ContractCoreR926.isSha256(e.actions)){
                    out.block(behavior,id,"NO_NONEMPTY_PROBE");continue;
                }
                out.add(behavior,id,id,e.actions,"FROZEN_PROBE_ONLY|"+e.probe,e.proof);
            }
        }
        if(table(FormulaCatalogR24.MIGRATION)&&!FormulaCatalogR24.Progress.read(db).closed)
            out.missing(FormulaCatalogR24.MIGRATION,"PREVIOUS_PROGRAMS_BEING_CHECKED");
    }
    private void execution(){
        if(!table(FormulaExecutionR24.TABLE)||!table("r27_policy"))return;
        String sql="SELECT e."+FormulaExecutionR24.COLUMNS.replace(",",",e.")+
                ",p.dataset_hash,p.birth_generation FROM "+FormulaExecutionR24.TABLE+
                " e LEFT JOIN r27_policy p ON p.policy_hash=e.policy ORDER BY e.policy,e.dataset,e.generation";
        try(Cursor c=db.rawQuery(sql,null,cancel)){
            while(c.moveToNext()){
                check();
                var r=FormulaExecutionR24.Record.read(c);
                String actor=PREFIX+r.policy,key=actor+"/"+r.dataset+"/"+r.generation;
                if(!r.dataset.equals(c.getString(16))||c.isNull(17)||r.generation!=c.getInt(17)){
                    out.block(trained,key,"BIRTH_MISSING_OR_CHANGED");out.block(used,key,"BIRTH_MISSING_OR_CHANGED");continue;
                }
                if(r.trained())out.add(trained,key,actor,actor,"H_TRAIN|"+r.start+"|"+r.cut+"|"+r.train+
                        "|"+r.fit+"|"+r.changed+"|"+r.tau,r.proof);
                else out.block(trained,key,r.why());
                if(r.used())out.add(used,key,actor,actor,"H_SELECT|"+r.first+"|"+r.last+"|"+r.scored+
                        "|"+r.acts+"|"+r.hits,r.proof);
                else out.block(used,key,r.why());
            }
        }
        // A legacy H_TRAIN score is not proof of actual fitting.
        for(String id:out.only(structure,trained))out.block(trained,id,"NO_VERIFIED_FIT_OR_UPDATE");
        for(String id:out.only(trained,used))out.block(used,id,"NO_VERIFIED_PREDICTION");
    }
    private void future(long now){
        if(!table("r27_live_shadow")||!table("draws"))return;
        String issue=RuntimeR27.latestIssue(db);
        long last=TargetIssueResolver.isValid(issue)?TargetIssueResolver.sequenceOrdinalSU1(issue):-1;
        boolean current=last>0&&RuntimeR27.latestOpen(db)>0&&RuntimeR27.latestOpen(db)<=now;
        var registered=new TreeMap<String,String>();
        try(Cursor c=db.rawQuery("SELECT policy_hash,spec_json,status FROM r27_live_shadow ORDER BY policy_hash",null,cancel)){
            while(c.moveToNext()){
                check();
                String experiment=c.getString(0),registeredId=PREFIX+experiment;
                PolicySpecR27 p=PolicySpecR27.parse(c.getString(1));
                String id=PREFIX+p.policyHash();
                actors.put(registeredId,id);
                if(!("ACTIVE".equals(c.getString(2))||"ACTIVE_REPAIR1".equals(c.getString(2)))){
                    out.block(independent,registeredId,shortState(c.getString(2)));continue;
                }
                registered.put(experiment,id);
            }
        }
        for(var pair:registered.entrySet()){
            check();
            String version=PREFIX+pair.getKey(),id=pair.getValue();
            if(!current){out.block(independent,version,"NO_PAID_FRONTIER");continue;}
            var paid=PairedSupportR27.read(db,pair.getKey(),last);
            if(paid.reason!=null){out.block(independent,version,paid.reason);continue;}
            var f=paid.fold.paid;
            if(f.acts<=0){out.block(independent,version,"NO_PAID_ACT");continue;}
            String proof=hash(JsonR27.write(paid.record));
            String role="REGISTERED_PAIRED|"+paid.scope.first+"|"+last+"|"+f.n+"|"+f.acts+"|"+f.hits;
            out.add(independent,version,id,pair.getKey(),role,proof);
            out.add(used,"paired/"+version,id,id,role,proof);
        }
    }
    public void read(long now){
        catalog();execution();future(now);
    }
}
