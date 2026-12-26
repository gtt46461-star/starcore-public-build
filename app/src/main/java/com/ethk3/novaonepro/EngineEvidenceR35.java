package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.FailureDispositionR31;
import java.util.function.Supplier;

/** Five independent engine results. Preserve the original evidence hash
 * ordering. Failure of one group never suppresses the other four diagnoses. */
final class EngineEvidenceR35 {
    static final String TABLE="r35_engine_evidence";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("ENGINE_EVIDENCE",new String[]{
            "CREATE TABLE "+TABLE+"(target TEXT NOT NULL,generation INTEGER NOT NULL,request_hash TEXT NOT NULL,"
            +"history_hash TEXT NOT NULL,group_id TEXT NOT NULL CHECK(group_id IN ('WINDOW','TREND','BREAK','CYCLE','DRIFT')),"
            +"valid INTEGER NOT NULL CHECK(valid IN (0,1)),detail TEXT NOT NULL,checksum TEXT NOT NULL,"
            +"state_hash TEXT NOT NULL,graph_hash TEXT NOT NULL,feature_contract TEXT NOT NULL,observed_at INTEGER NOT NULL,"
            +"PRIMARY KEY(target,generation,request_hash,group_id)) WITHOUT ROWID"},
            AdditiveDomainR35.appendOnly(TABLE,"target=NEW.target AND generation=NEW.generation AND request_hash=NEW.request_hash AND group_id=NEW.group_id"));
    static final class Result {
        final boolean valid;
        final String name,checksum,detail;
        Result(String name,boolean ok,String checksum,String detail){
            this.name=name;
            this.checksum=checksum==null?"":checksum;
            valid=ok&&this.checksum.matches("[a-f0-9]{64}");
            this.detail=detail==null||detail.isEmpty()?(valid?"":"INVALID_"+name):detail;
        }
    }
    private static Result run(String name,Supplier<Result> build){
        try{return build.get();}
        catch(RuntimeException failure){
            Error fatal=FailureDispositionR31.processFatalCause(failure);if(fatal!=null)throw fatal;
            if(FailureDispositionR31.classify(failure).disposition==FailureDispositionR31.Disposition.CANCELLED)
                throw failure;
            String code=failure.getClass().getSimpleName()+":"+String.valueOf(failure.getMessage());
            return new Result(name,false,"",code.substring(0,Math.min(256,code.length())));
        }
    }
    final String evidenceHash,contract,first,graph,state;
    private final Result[] fields;
    EngineEvidenceR35(V51Models.DrawFrame[] history,V51Models.StateTrajectorySnapshot[] states,
                      String stateHash,String featureGraph){
        state=stateHash;graph=featureGraph;
        fields=new Result[]{
            run("WINDOW",()->{
                var e=new WindowFeatureEngine().buildB05Evidence(history,states);
                return new Result("WINDOW",e.valid,e.checksum,e.detail);
            }),
            run("TREND",()->{
                var e=new TrendStateMachine().buildB05Evidence(history,states);
                return new Result("TREND",e.valid,e.checksum,e.detail);
            }),
            run("BREAK",()->{
                var e=new BreakRecoveryEngine().buildB05Evidence(history,states);
                return new Result("BREAK",e.valid,e.checksum,e.detail);
            }),
            run("CYCLE",()->{
                var e=new CycleRhythmEngine().buildB05Evidence(history);
                return new Result("CYCLE",e.valid,e.checksum,e.detail);
            }),
            run("DRIFT",()->{
                var e=new DistributionDriftEngine().buildB05Evidence(history);
                return new Result("DRIFT",e.valid,e.checksum,e.detail);
            })
        };
        StringBuilder b=new StringBuilder(state);
        String failure="";
        for(Result item:fields){
            b.append('|').append(item.checksum);
            if(!item.valid&&failure.isEmpty())failure=item.name+"|"+item.detail;
        }
        first=failure;
        evidenceHash=V51ChecksumEngine.sha256(b.toString());
        contract=first.isEmpty()?V51ChecksumEngine.sha256(graph+"|"+evidenceHash):"";
    }
    Result group(int position){return fields[position];}
    void requireValid(){
        if(!first.isEmpty())throw new IllegalStateException("B05_EVIDENCE_BUNDLE_INVALID|"+first);
    }
    void commit(DbStore store,AnalysisSingleFlightR36.Request r,String owner){
        DatabaseCoordinator.WriteContext context=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.LIVE_FREEZE,"R35_B05_EVIDENCE").withDeadlineMonoMs(r.earlyMonoR35());
        store.coordinatorR36().runAtomicWriteOrThrowF01(context,db->{
            long wall=TimeSourceR811.wallNowMs();
            if(!r.eligibleR35(wall,TimeSourceR811.monoNowMs(),1))
                throw new IllegalStateException("R35_B05_DEADLINE");
            persist(db,r,owner,wall);
            return 1;
        });
        requireValid();
    }
    void persist(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,String owner,long wall){
        DOMAIN.require(db);
        if(wall>=r.earlyEndR35()||wall<r.requestAt)throw new IllegalStateException("R35_B05_DEADLINE");
        try(Cursor c=db.rawQuery("SELECT b.frozen_at FROM main."+AnalysisSealR35.TABLE+" b JOIN main."
                +DbHelper.TABLE_R36_ANALYSIS_REQUEST+" r ON b.target=r.target_issue AND b.generation=r.generation "
                +"AND b.history_hash=r.history_hash AND b.request_hash=r.request_hash WHERE b.target=? AND b.generation=? "
                +"AND b.request_hash=? AND b.history_hash=? AND r.lease_owner=? AND r.status='RUNNING' AND r.lease_until>?",
                new String[]{r.targetIssue,Long.toString(r.generation),r.requestHash,r.historyHash,owner,Long.toString(wall)})){
            if(!c.moveToFirst()||wall<c.getLong(0))throw new IllegalStateException("R35_B05_FENCE_LOST");
        }
        for(Result item:fields){
            String[] args={r.targetIssue,Long.toString(r.generation),r.requestHash,item.name};
            try(Cursor c=db.rawQuery("SELECT history_hash,valid,detail,checksum,state_hash,graph_hash,feature_contract "
                    +"FROM main."+TABLE+" WHERE target=? AND generation=? AND request_hash=? AND group_id=?",args)){
                if(c.moveToFirst()){
                    if(!r.historyHash.equals(c.getString(0))||item.valid!=(c.getInt(1)==1)
                        ||!item.detail.equals(c.getString(2))||!item.checksum.equals(c.getString(3))
                        ||!state.equals(c.getString(4))||!graph.equals(c.getString(5))||!contract.equals(c.getString(6)))
                        throw new IllegalStateException("R35_B05_CONFLICT_"+item.name);
                    continue;
                }
            }
            db.execSQL("INSERT INTO main."+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{r.targetIssue,r.generation,r.requestHash,r.historyHash,item.name,
                            item.valid?1:0,item.detail,item.checksum,state,graph,contract,wall});
        }
    }
    static void requireAll(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,String contract){
        DOMAIN.require(db);
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM main."+TABLE+" WHERE target=? AND generation=? "
                +"AND request_hash=? AND history_hash=? AND valid=1 AND length(checksum)=64 AND feature_contract=?",
                new String[]{r.targetIssue,Long.toString(r.generation),r.requestHash,r.historyHash,contract})){
            if(contract==null||contract.length()!=64||!c.moveToFirst()||c.getInt(0)!=5)
                throw new IllegalStateException("R35_B05_UNCONFIRMED");
        }
    }
}
