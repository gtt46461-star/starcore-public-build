package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;

/** The durable identity is the window (source/session/task), owner fence and
 * ordinal in the prepared task. A retry reuses this object. CPU is the actual
 * increment returned by that continuation, never elapsed time or granted ms. */
final class ExecutionGrantR24 {
    final GrantR24 g;
    final long fence,seq;
    final int granted,workers;
    final String thermal;
    final boolean pressure,mixed;
    private Long cpu;
    private String outcome,artifact;
    private long units,executed;
    ExecutionGrantR24(GrantR24 grant,long fence,long seq,boolean pressure,int workers,String heat,boolean mixed){
        require(fence>=0&&seq>0&&workers>0,"EXECUTION_KEY");
        this.g=Objects.requireNonNull(grant);this.fence=fence;this.seq=seq;
        this.pressure=pressure;this.workers=workers;this.mixed=mixed;
        thermal=heat==null?"UNKNOWN":heat.substring(0,Math.min(96,heat.length()));
        granted=Math.min(g.request,pressure?PRESSURE:DEFAULT);
    }
    static String origin(){
        RuntimeCoordinatorR26.Claim c=RuntimeCoordinatorR26.currentClaimR30();
        ExecutionGrantR24 x=c==null?null:c.executionR24;
        return x==null||x.mixed?null:x.g.token;
    }
    static void births(ResearchWriteQueueR27.Batch b,List<EvolutionLoopR27.Pending> pending,
                       String dataset,int generation,String origin){
        List<String> born=new ArrayList<>();
        for(EvolutionLoopR27.Pending p:pending)if("BORN".equals(p.state)){
            CooperativeContinuationR26.poll();born.add(p.spec.policyHash());
        }
        if(born.isEmpty())return;
        b.guardAfter(db->{
            RuntimeCoordinatorR26.Claim c=RuntimeCoordinatorR26.currentClaimR30();
            ExecutionGrantR24 x=c==null?null:c.executionR24;
            if(x==null||!"r27-evolution".equals(c.task))return 0;
            require(c.fence==x.fence&&c.owner.equals(x.g.session)&&c.task.equals(x.g.task),"BIRTH_OWNER");
            boolean mixed=x.mixed||!x.g.token.equals(origin);
            for(int i=0;i<born.size();i+=64){
                List<String> rows=born.subList(i,Math.min(i+64,born.size()));
                List<Object> args=new ArrayList<>(Arrays.asList(x.g.id,x.fence,x.seq,mixed?1:0,dataset,generation));
                args.addAll(rows);
                db.execSQL("INSERT INTO "+CHILD+"(child,dataset,generation,grant_id,fence,seq,mixed,born) "+
                        "SELECT policy_hash,dataset_hash,birth_generation,?,?,?,?,created_at FROM r27_policy "+
                        "WHERE state='BORN' AND dataset_hash=? AND birth_generation=? AND policy_hash IN ("+
                        String.join(",",Collections.nCopies(rows.size(),"?"))+")",args.toArray());
                try(Cursor count=db.rawQuery("SELECT changes()",null)){
                    require(count.moveToFirst()&&count.getInt(0)==rows.size(),"BIRTH_WRITE");
                }
            }
            return 0;
        });
    }
    static void trained(ResearchWriteQueueR27.Batch batch,List<EvolutionLoopR27.Pending> pending,
                        EvalContextR27 ctx,int generation){
        List<String> completed=new ArrayList<>();
        for(EvolutionLoopR27.Pending p:pending){
            CooperativeContinuationR26.poll();
            if(!"BORN".equals(p.state)||p.trace==null||!Double.isFinite(p.tau))continue;
            // SELECT replay warms its state on the entire training prefix.
            if(p.trace.from!=ctx.split.trainFrom||p.trace.to!=ctx.split.selectTo||
                    p.trace.temperature!=p.tau||p.spec.position!=p.trace.position)continue;
            completed.add(p.spec.policyHash());
        }
        if(completed.isEmpty())return;
        final String dataset=ctx.data.datasetHash;
        long train=ctx.data.ordinals[ctx.split.trainTo-1],select=ctx.data.ordinals[ctx.split.selectTo-1];
        batch.guardAfter(db->{
            for(int i=0;i<completed.size();i+=64){
                List<String> rows=completed.subList(i,Math.min(i+64,completed.size()));
                List<Object> args=new ArrayList<>(Arrays.asList(train,select,System.currentTimeMillis(),dataset,generation));
                args.addAll(rows);
                db.execSQL("UPDATE "+CHILD+" SET train_through=?,select_through=?,trained=? "+
                        "WHERE dataset=? AND generation=? AND trained IS NULL AND child IN ("+
                        String.join(",",Collections.nCopies(rows.size(),"?"))+")",args.toArray());
            }
            return 0;
        });
    }
    void finish(long cpuNs,ResearchPoolR27.Outcome result,Throwable failure,long now){
        require(outcome==null&&now>0&&cpuNs>=-1,"SEALED_TWICE");
        executed=now;
        if(cpuNs>=0)cpu=cpuNs;
        if(failure!=null||result==null){outcome="FAILED";return;}
        if(result.units>0){outcome="PROGRESS";units=result.units;}
        else if("COOPERATIVE_PREPARED_STEP".equals(result.reason))outcome="PARKED";
        else outcome="DEPENDENCY_OR_IDLE";
    }
    static String proof(String version,long fence,long seq,int granted,int pressure,int workers,String heat,
                        Long cpu,long units,String outcome,String artifact,long executed){
        return hash("QUANTUM_USE_V1",version,fence,seq,granted,pressure,workers,heat,cpu,units,outcome,artifact,executed);
    }
    void record(SQLiteDatabase db,RuntimeCoordinatorR26.Claim claim){
        require(db.inTransaction()&&outcome!=null&&g.session.equals(claim.owner)&&g.task.equals(claim.task)
                &&fence==claim.fence,"EXECUTION_OWNER");
        if("PROGRESS".equals(outcome)&&artifact==null){
            try(Cursor c=db.rawQuery("SELECT artifact_identity FROM r30r1_task_progress WHERE task_id=? AND session_id=? "+
                    "AND fence=? AND artifact_identity IS NOT NULL AND length(artifact_identity)<=256",
                    new String[]{g.task,g.session,Long.toString(fence)})){
                if(c.moveToFirst()&&!Objects.equals(c.getString(0),claim.artifactAtClaimR31))artifact=c.getString(0);
            }
        }
        int limited=pressure?1:0;
        String proof=proof(g.token,fence,seq,granted,limited,workers,thermal,cpu,units,outcome,artifact,executed);
        String[] ids={Long.toString(g.id),Long.toString(fence),Long.toString(seq)};
        try(Cursor c=db.rawQuery("SELECT proof FROM "+EXEC+" WHERE grant_id=? AND fence=? AND seq=?",ids)){
            if(c.moveToFirst()){
                require(proof.equals(c.getString(0)),"EXECUTION_CONFLICT");
                return;
            }
        }
        if(GrantPacketR24.duplicate(db,g,fence,seq,proof))return;
        db.execSQL("INSERT INTO "+EXEC+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{g.id,fence,seq,granted,limited,workers,thermal,cpu,units,outcome,artifact,executed,proof});
        // Preserve the old class-of-use observations. This compact index
        // points to one normalized window, never to a count of executions.
        db.execSQL("INSERT OR IGNORE INTO r30r1_research_measure "+
                "SELECT run_id,?,'RESOURCE_QUANTUM_APPLICATION',?,'BY_GRANT_FENCE_SEQUENCE',from_ordinal,through_ordinal,"+
                "0,null,null,null,? FROM r30r1_analysis_run WHERE run_id=? AND status='COMMITTED'",
                new Object[]{"QUANTUM_WINDOW_R24:"+g.token,hash(g.task),JsonR27.write(Arrays.asList(g.token,g.action,g.session,g.task)),g.run});
    }
}
