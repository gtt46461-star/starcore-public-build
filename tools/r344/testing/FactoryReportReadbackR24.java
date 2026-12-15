package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvidenceContractStoreR31.*;

/** Replay only retained synthetic trial files into an isolated database.
 * Does not attest production registration, phone performance or permission. */
public final class FactoryReportReadbackR24 {
    static void apply(SQLiteDatabase db,ResearchWriteQueueR27.Batch b)throws Exception{
        db.beginTransaction();
        try{
            if(b.before!=null&&b.before.call(db)!=0)throw new AssertionError("precondition");
            for(var op:b.ops)db.execSQL(op.sql,op.args);
            if(b.after!=null&&b.after.call(db)!=0)throw new AssertionError("postcondition");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static Map<String,Object> file(Path p)throws Exception{return map(Files.readString(p));}
    public static void main(String[] args)throws Exception{
        Path root=Path.of(args[0]);
        String source=(String)file(root.resolve("0/summary.json")).get("sourceCommit");
        long at=System.currentTimeMillis();
        Map<String,Object> state=null;
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            var first=new ResearchWriteQueueR27.Batch();
            if(beforeFactory(db,first,source,at)!=null)throw new AssertionError("unexpected prior");
            apply(db,first);
            var r=beforeFactory(db,new ResearchWriteQueueR27.Batch(),source,++at);
            for(int tier:new int[]{0,34,37,40}){
                Path base=root.resolve(""+tier);
                var summary=file(base.resolve("summary.json"));
                List<Path> paths;
                try(var list=Files.list(base.resolve("trials"))){paths=list.sorted().toList();}
                if(paths.size()!=FactoryDesignR24.count(tier))throw new AssertionError("archive count");
                for(Path path:paths){
                    var trial=file(path);
                    var b=new ResearchWriteQueueR27.Batch();
                    at++;
                    if(tier==0){
                        String key=r.factoryKey()+":"+trial.get("arm")+":"+trial.get("seed");
                        String encoded=FactoryFramesR24.original(b,key,JsonR27.write(trial),at);
                        FactorySpectrumR24.original(db,b,key,trial,encoded,at);
                        state=afterFactory(db,b,r,summary,trial,encoded,at);
                    }else{
                        long seed=Q08CompanionR24.number(trial.get("seed"));
                        String key=Q08CompanionR24.key(r.factoryKey(),tier,seed);
                        String encoded=FactoryFramesR24.original(b,key,JsonR27.write(trial),at);
                        FactorySpectrumR24.original(db,b,key,trial,encoded,at);
                        Q08CompanionR24.stage(db,b,r,tier,trial,encoded,at);
                    }
                    apply(db,b);
                }
                if(tier!=0){
                    var h=FactorySpectrumR24.header(r,tier,summary,true,JsonR27.write(summary));
                    db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",new Object[]{FactorySpectrumR24.PANEL,
                            Q08CompanionR24.tierKey(r.factoryKey(),tier),JsonR27.write(h),at});
                }
                System.out.println("HOST_CONTROLLED_ONLY tier="+tier+" count="+paths.size());
            }
            state.put("registration",map(r.record));
            state.put("registrationSha256",StatsR27.sha256(r.record));
            var life=new LinkedHashMap<String,Object>();
            life.put("readOnly",true);life.put("status","READ_OK_NOT_A_HEALTH_VERDICT");
            life.put("value",state);life.put("originalProjectionSha256",Q08CompanionR24.hash(state));
            var data=new LinkedHashMap<String,Object>();
            data.put("lifecycleEvidenceR31",Collections.singletonMap("evidenceContractR31",life));
            Q08EvidenceReaderR325.capture(db,data,false,null);
            var view=Q08CompanionR24.map(data.get(Q08CompanionR24.KEY));
            var actual=Q08CompanionR24.map(data.get("q08FactoryOriginalsR325"));
            var report=Q08CompanionR24.project(state,actual,view,source);
            report.remove("receipt");
            System.out.println("HOST_RETAINED_PROJECTION "+JsonR27.write(report));
            if(!"COMPLETE_DESCRIPTIVE".equals(report.get("status")))
                throw new AssertionError("read status "+view.get("status")+" "+view.get("reason"));
            if(!Integer.valueOf(180).equals(report.get("distinctInputs"))||!Integer.valueOf(360).equals(report.get("distinctRandomSeeds")))
                throw new AssertionError("randomization");
            if(!"DATA_CONFLICT".equals(Q08CompanionR24.project(state,actual,view,"stale").get("status")))
                throw new AssertionError("stale source accepted");
            db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id='r31-factory-trial' AND key=?",new Object[]{
                    Q08CompanionR24.key(r.factoryKey(),34,710014)});
            Q08EvidenceReaderR325.capture(db,data,false,null);
            var missing=Q08CompanionR24.map(data.get(Q08CompanionR24.KEY));
            if(!"UNKNOWN_COMPANION_READ".equals(missing.get("status")))throw new AssertionError("missing artifact");
            System.out.println("HOST_ORIGINAL_REMOVED "+missing.get("status")+" "+missing.get("reason"));
        }
        System.out.println("HOST_CONTROLLED_SQLITE_CLOSED_OK");
    }
}
