package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchPoolR27.ResourceBudget;

/** R16 and the resource tensor have distinct producers. Only a committed
 * allocation can change a worker's quantum. Protection is evaluated later. */
public final class GrantR24 {
    public static final String STEP="R24_RESOURCE_GRANT_3";
    static final String MATRIX="MATRIX:RESOURCE_EFFICIENCY",CHART="R16";
    static final String TABLE="r24_resource_grant",EXEC="r24_resource_execution",CHILD="r24_resource_birth";
    static final int DEFAULT=200,PRESSURE=100;
    static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS "+TABLE+"(id INTEGER PRIMARY KEY,version TEXT UNIQUE NOT NULL,"+
        "session TEXT NOT NULL,task TEXT NOT NULL,run TEXT NOT NULL,view TEXT NOT NULL,product TEXT NOT NULL,"+
        "previous TEXT NOT NULL,before_ms INTEGER NOT NULL CHECK(before_ms IN(100,200)),"+
        "requested INTEGER NOT NULL CHECK(requested IN(100,200)),action TEXT,prepared INTEGER NOT NULL,"+
        "CHECK((before_ms=requested AND action IS NULL) OR (before_ms<>requested AND action IS NOT NULL)),"+
        "UNIQUE(session,task,run))",
        "CREATE INDEX IF NOT EXISTS r24_grant_history ON "+TABLE+"(session,task,id)",
        "CREATE UNIQUE INDEX IF NOT EXISTS r24_grant_action ON "+TABLE+"(action)",
        "CREATE INDEX IF NOT EXISTS r24_grant_run ON "+TABLE+"(run,view,task)",
        "CREATE TABLE IF NOT EXISTS "+EXEC+"(grant_id INTEGER NOT NULL,fence INTEGER NOT NULL,seq INTEGER NOT NULL,"+
        "granted INTEGER NOT NULL,pressure INTEGER NOT NULL,parallelism INTEGER NOT NULL,heat TEXT NOT NULL,cpu_ns INTEGER,"+
        "units INTEGER NOT NULL,outcome TEXT NOT NULL,artifact TEXT,executed INTEGER NOT NULL,proof TEXT NOT NULL,"+
        "PRIMARY KEY(grant_id,fence,seq),FOREIGN KEY(grant_id) REFERENCES "+TABLE+"(id)) WITHOUT ROWID",
        "CREATE TABLE IF NOT EXISTS "+CHILD+"(child TEXT NOT NULL,dataset TEXT NOT NULL,generation INTEGER NOT NULL,"+
        "grant_id INTEGER NOT NULL,fence INTEGER NOT NULL,seq INTEGER NOT NULL,mixed INTEGER NOT NULL,born INTEGER NOT NULL,train_through INTEGER,select_through INTEGER,trained INTEGER,"+
        "PRIMARY KEY(child,dataset,generation),FOREIGN KEY(grant_id) REFERENCES "+TABLE+"(id)) WITHOUT ROWID",
        "CREATE INDEX IF NOT EXISTS r24_grant_children ON "+CHILD+"(grant_id,fence,seq)"
    };
    public static void install(SQLiteDatabase db){for(String sql:DDL)db.execSQL(sql);GrantPacketR24.install(db);GrantProducerR24.install(db);com.ethk3.novaonepro.ReplayLedgerR35.ensure(db);}
    static boolean source(String view){return CHART.equals(view)||MATRIX.equals(view);}
    static String hash(String raw){return StatsR27.sha256(raw);}
    static String hash(Object... values){return hash(JsonR27.write(Arrays.asList(values)));}
    static void require(boolean test,String reason){if(!test)throw new IllegalArgumentException("R24_RESOURCE_"+reason);}
    static String state(int ms){return Integer.toString(ms);}
    static String version(String run,String session,String task,String product){
        return hash("QUANTUM_WINDOW_1",run,session,task,product);
    }
    static String object(String version){return "R24_COMPUTE_QUANTUM|"+version;}
    final long id,prepared;
    final String token,session,task,run,view,product,previous,action;
    final int before,request;
    GrantR24(Cursor c){
        id=c.getLong(0);token=c.getString(1);session=c.getString(2);task=c.getString(3);run=c.getString(4);
        view=c.getString(5);product=c.getString(6);previous=c.getString(7);before=c.getInt(8);request=c.getInt(9);
        action=c.getString(10);prepared=c.getLong(11);
        require(source(view)&&version(run,session,task,product).equals(token)&&
                (request==before)==(action==null)&&prepared>0,"DAMAGED_ALLOCATION");
    }
    static final String COLUMNS="id,version,session,task,run,view,product,previous,before_ms,requested,action,prepared";
    static GrantR24 prior(SQLiteDatabase db,String session,String task){
        try(Cursor q=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE session=? AND task=? ORDER BY id DESC LIMIT 1",
                new String[]{session,task})){return q.moveToFirst()?new GrantR24(q):null;}
    }

    private static boolean currentSession(SQLiteDatabase db,String session){
        try(Cursor c=db.rawQuery("SELECT 1 FROM r26_session WHERE session_id=? AND state='RUNNING' AND user_enabled=1",
                new String[]{session})){return c.moveToFirst();}
    }
    static long decision(SQLiteDatabase db,ResearchActionPolicyR33.Source s){
        try(Cursor c=db.rawQuery("SELECT through_ordinal FROM r30r1_analysis_run WHERE dataset_hash=? AND source_revision=? "+
                "AND status='INPUT_DATASET_PINNED' ORDER BY through_ordinal DESC LIMIT 1",new String[]{s.dataset,Long.toString(s.revision)})){
            if(!c.moveToFirst()||c.getLong(0)<s.throughOrdinal)throw new ResearchStoreR30R1.StaleResearch();
            return Math.addExact(c.getLong(0),1);
        }
    }
    private static String value(SQLiteDatabase db,String session,String task){
        GrantR24 g=prior(db,session,task);return state(g==null?DEFAULT:g.request);
    }
    private static final String SOURCE_SQL="SELECT 1 FROM r30r1_analysis_run r JOIN r30r1_research_measure m "+
            "ON m.run_id=r.run_id WHERE r.run_id=? AND r.contract_hash=? AND r.source_commit=? AND m.measure_key=? "+
            "AND r.dataset_hash=? AND r.source_revision=? AND r.role='SELECT' AND r.status='COMMITTED' "+
            "AND m.parent_hash=r.policy_hash AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal "+
            "AND m.payload_json=r.summary_json AND ("+ResearchInputPinR30R1.validRunSql("r")+")";
    static boolean eligible(SQLiteDatabase db,ResearchActionPolicyR33.Source s){
        try(Cursor q=db.rawQuery(SOURCE_SQL,new String[]{s.run,s.inputHash,s.commit,s.view,s.dataset,Long.toString(s.revision)})){
            return q.moveToFirst();
        }
    }
    static ResearchWriteQueueR27.Batch prepare(SQLiteDatabase db,String session,ResourceBudget budget,long now){
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        if(budget.run==null)return b;
        ResearchActionPolicyR33.Source s=Objects.requireNonNull(budget.source);
        require(currentSession(db,session)&&budget.run.equals(s.run)&&source(s.view),"OWNER");
        ResourceBudget current=ResearchPoolR27.readResourceBudgetR24(db,session);
        require(current.source!=null&&budget.run.equals(current.run)&&s.productHash.equals(current.source.productHash)
                &&s.view.equals(current.source.view)&&budget.quantums.equals(current.quantums),"NOT_CURRENT_SOURCE");
        // Physical history deletion needs a verified, complete pin on
        // this read handle before the original writer's CAS.
        ResearchInputPinR30R1.require(db,s.dataset,s.revision);
        ResearchInputPinR30R1.requireRun(db,s.run);
        long ordinal=decision(db,s);
        s.requireAction(s.dataset,s.revision,FrozenConfirmationR30.currentSemantics(),BuildConfig.SOURCE_COMMIT_R26,ordinal,now);
        Map<String,String> priorKeys=new LinkedHashMap<>();
        b.guardBefore(write->{
            if(!currentSession(write,session)||!eligible(write,s)||decision(write,s)!=ordinal)
                throw new ResearchStoreR30R1.StaleResearch();
            for(Map.Entry<String,String> e:priorKeys.entrySet()){
                GrantR24 old=prior(write,session,e.getKey());
                if(!e.getValue().equals(old==null?"":old.token))throw new ResearchStoreR30R1.StaleResearch();
            }
            return 0;
        });
        for(Map.Entry<String,Integer> entry:budget.quantums.entrySet()){
            CooperativeContinuationR26.poll();
            String task=entry.getKey();int request=entry.getValue();
            require(task!=null&&!task.isEmpty()&&task.length()<=128&&(request==DEFAULT||request==PRESSURE),"TASK");
            GrantR24 old=prior(db,session,task);
            String token=version(s.run,session,task,s.productHash);
            if(old!=null&&old.token.equals(token)){
                require(old.request==request&&old.view.equals(s.view),"CONFLICTING_RETRY");continue;
            }
            String previous=old==null?"":old.token;
            int before=old==null?DEFAULT:old.request;
            priorKeys.put(task,previous);
            String action=null;
            if(request!=before){
                ResearchActionStoreR33.Plan plan=new ResearchActionStoreR33.Plan(s,"BUDGET_APPLIED",object(token),
                        state(before),state(request),request,ordinal,now,s.dataset,s.revision);
                ResearchActionStoreR33.append(b,plan,write->value(write,session,task));
                action=plan.key;
            }
            b.add("INSERT INTO "+TABLE+"(version,session,task,run,view,product,previous,before_ms,requested,action,prepared) "+
                    "VALUES(?,?,?,?,?,?,?,?,?,?,?)",token,session,task,s.run,s.view,s.productHash,previous,before,request,action,now);
        }
        return b.ops.isEmpty()?new ResearchWriteQueueR27.Batch():b;
    }
    /** A small key lookup at the scheduling boundary; full measure replay and
     * planning run on the cooperative worker outside this method. */
    static GrantR24 admitted(SQLiteDatabase db,ResourceBudget budget,String session,String task){
        if(budget==null||budget.source==null||!budget.quantums.containsKey(task))return null;
        GrantR24 g=prior(db,session,task);
        if(g==null||!g.run.equals(budget.run)||!g.product.equals(budget.source.productHash)||
                !g.view.equals(budget.source.view)||budget.quantums.get(task)!=g.request||
                !currentSession(db,session)||!eligible(db,budget.source))return null;
        if(g.action!=null){
            try(Cursor c=db.rawQuery("SELECT 1 FROM r33_research_applied WHERE consume_key=? AND source_run=? "+
                    "AND view_id=? AND object_key=? AND action_kind='BUDGET_APPLIED' AND applied_json=? AND before_hash=? AND after_hash=?",
                    new String[]{g.action,g.run,g.view,object(g.token),state(g.request),hash(state(g.before)),hash(state(g.request))})){
                if(!c.moveToFirst())return null;
            }
        }
        return g;
    }
}
