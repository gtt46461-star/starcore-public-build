package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/**
 * One durable obligation per accepted research program. A later discovery
 * at the same position never overwrites an earlier one's feedback. This is
 * a consumer of ordinary exploration results only. It neither assigns a
 * shadow seat nor changes the order or the status of protected experiments.
 */
public final class DiscoveryDutyR24 {
    public static final String STEP="R24_RESEARCH_FEEDBACK_1";
    static final String TABLE="r24_discovery_duty",EFFECT="r24_discovery_effect";
    static final String FIELDS="policy,axis,channel,origin,registered,turn,consumed,through_ordinal,state,last_plan,proof";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(policy TEXT PRIMARY KEY,axis INTEGER NOT NULL,"
                +"channel INTEGER NOT NULL,origin TEXT NOT NULL,registered INTEGER NOT NULL,turn INTEGER NOT NULL,"
                +"consumed TEXT NOT NULL,through_ordinal INTEGER NOT NULL,state TEXT NOT NULL,last_plan TEXT NOT NULL,"
                +"proof TEXT NOT NULL,CHECK(axis BETWEEN 1 AND 10 AND channel IN(0,3,7) AND turn>=registered))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_duty_fair ON "+TABLE+"(axis,channel,turn,policy)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+EFFECT+"(event TEXT PRIMARY KEY,policy TEXT NOT NULL,"
                +"origin TEXT NOT NULL,input_hash TEXT NOT NULL,through_ordinal INTEGER NOT NULL,next_plan TEXT NOT NULL,"
                +"changed_lag INTEGER NOT NULL,changed_prior INTEGER NOT NULL,applied_to TEXT NOT NULL,"
                +"decision TEXT NOT NULL,description TEXT NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_discovery_use ON "+EFFECT+"(policy,through_ordinal)");
    }
    final String base,origin,consumed,state,plan,seal;
    final int axis,channel;
    final long registered,turn,through;
    private DiscoveryDutyR24(String id,int position,int offset,String receipt,long created,long serial,
                             String digest,long end,String status,String applied){
        base=id;axis=position;channel=offset;origin=receipt;registered=created;turn=serial;
        consumed=digest;through=end;state=status;plan=applied;
        seal=HashingSU1.fields(STEP,base,Integer.toString(axis),Integer.toString(channel),origin,
                Long.toString(registered),Long.toString(turn),consumed,Long.toString(through),state,plan);
    }
    private static int number(Object o){return Math.toIntExact(((Number)o).longValue());}
    private static void require(boolean b){if(!b)throw new IllegalStateException("R24_DISCOVERY_DUTY_CONFLICT");}
    @SuppressWarnings("unchecked")
    static void register(ResearchWriteQueueR27.Batch batch,Map<String,Object> observation){
        if(observation==null||!Boolean.TRUE.equals(observation.get("retained")))return;
        Map<String,Object> record=new LinkedHashMap<>(observation);
        String feedback=(String)record.remove("feedback");
        require(StatsR27.sha256(JsonR27.write(record)).equals(feedback));
        Map<String,Object> paired=(Map<String,Object>)record.get("paired");
        require("RESEARCH_SURVIVOR".equals(record.get("result"))&&"EXPOSED_DEVELOPMENT".equals(record.get("role"))
                &&paired!=null&&Boolean.TRUE.equals(paired.get("retained"))
                &&"DEVELOPMENT_GAIN".equals(paired.get("decision")));
        verifyAdmission(record,paired);
        String id=HashingSU1.sha((String)record.get("candidate"));
        long serial=((Number)record.get("cursor")).longValue();
        DiscoveryDutyR24 row=new DiscoveryDutyR24(id,number(record.get("axis")),number(record.getOrDefault("axisOffset",0)),
                feedback,serial,serial,"",-1,"AWAIT_OBSERVER_ROSTER","");
        batch.add("INSERT INTO "+TABLE+"("+FIELDS+") VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                row.base,row.axis,row.channel,row.origin,row.registered,row.turn,row.consumed,row.through,row.state,row.plan,row.seal);
    }
    // The plan, population and observed dataset must belong to the same
    // generation. A valid receipt copied from another run is insufficient.
    static void registerCurrent(ResearchWriteQueueR27.Batch batch,Map<String,Object> observation,
                                EvalContextR27 c,int generation,List<EvolutionLoopR27.Member> population){
        if(observation==null||!Boolean.TRUE.equals(observation.get("retained")))return;
        require(c.data.datasetHash.equals(observation.get("source"))
                &&integer(observation.get("generation"),generation)
                &&integer(observation.get("selectFrom"),c.split.selectFrom)
                &&integer(observation.get("selectTo"),c.split.selectTo));
        int matches=0;
        for(EvolutionLoopR27.Member member:population){
            if(!member.hash().equals(observation.get("candidate")))continue;
            require(member.spec.meta!=null&&member.spec.meta.generation==generation
                    &&integer(observation.get("axis"),member.spec.position)
                    &&(member.spec.fitTemperature||member.tau==member.spec.temperature));
            matches++;
        }
        require(matches==1);
        register(batch,observation);
    }
    private static boolean integer(Object raw,long expected){
        return (raw instanceof Long||raw instanceof Integer)&&((Number)raw).longValue()==expected;
    }
    // A legacy program can have a different control set. It still needs
    // its original trial, paired measurements and nested seals.
    @SuppressWarnings("unchecked")
    private static void verifyAdmission(Map<String,Object> record,Map<String,Object> paired){
        require(record.get("fit") instanceof Map);
        Map<String,Object> fit=(Map<String,Object>)record.get("fit");
        Object channel=record.getOrDefault("axisOffset",0);
        boolean latest=SymbolicInductionR24.VERSION.equals(fit.get("version"));
        if(latest){
            require("CLEARED".equals(paired.get(DescriptorChallengeR24.POPULATION)));
        }else{
            require(!fit.containsKey(DescriptorChallengeR24.KEY)
                    &&!paired.containsKey(DescriptorChallengeR24.POPULATION));
        }
        require("BORN".equals(paired.get("state"))&&integer(record.get("excludeNext"),0)
                &&"SEND_TO_BIRTH_GATE".equals(fit.get("result"))
                &&record.get("candidate") instanceof String&&record.get("receipt") instanceof String
                &&record.get("plan") instanceof String&&record.get("cursor") instanceof Number
                &&record.get("previousLag") instanceof Number&&channel instanceof Number);
        long cursor=((Number)record.get("cursor")).longValue();
        int offset=number(channel);
        require(cursor>=0&&cursor<Long.MAX_VALUE&&integer(record.get("cursor"),cursor)
                &&integer(channel,offset)&&(offset==0||offset==3||offset==7)
                &&integer(record.get("axis"),(cursor%10+offset)%10+1));
        Map<String,Object> trial=new LinkedHashMap<>(record);
        trial.remove("retained");trial.remove("result");trial.remove("gateOrRetirement");
        trial.remove("excludeNext");trial.remove("nextPrior");
        InductionLedgerR24.verifyTrial(trial,offset,cursor,number(trial.get("axis"))-1,
                number(trial.get("previousLag")),(String)trial.get("previous"));
    }
    static DiscoveryDutyR24 oldest(SQLiteDatabase db,int axis,int channel){
        try(Cursor c=db.rawQuery("SELECT "+FIELDS+" FROM "+TABLE
                +" WHERE axis=? AND channel=? ORDER BY turn,policy LIMIT 1",
                new String[]{Integer.toString(axis),Integer.toString(channel)})){
            if(!c.moveToFirst())return null;
            DiscoveryDutyR24 row=new DiscoveryDutyR24(c.getString(0),c.getInt(1),c.getInt(2),c.getString(3),
                    c.getLong(4),c.getLong(5),c.getString(6),c.getLong(7),c.getString(8),c.getString(9));
            require(row.seal.equals(c.getString(10))&&row.axis==axis&&row.channel==channel);
            return row;
        }
    }
    ObserverResidualR24 read(SQLiteDatabase db,EvalContextR27 ctx,long cursor){
        // Restoring an older development cursor must not replay a later
        // effect. The writer's original cursor guard still arbitrates races.
        if(turn>=cursor)return null;
        ObserverResidualR24 o=ObserverResidualR24.read(db,ctx,base,axis,consumed);
        if(o!=null){
            o.audit.put("obligation",origin);o.audit.put("previousTurn",turn);
            if(o.end<through)o.withhold("WAIT_PREVIOUS_FEEDBACK_BOUNDARY");
            if(o.input()!=null){
                String event=HashingSU1.fields(STEP,base,origin,o.input());
                try(Cursor c=db.rawQuery("SELECT 1 FROM "+EFFECT+" WHERE event=?",new String[]{event})){
                    if(c.moveToFirst())o.withhold("ALREADY_APPLIED_EARLIER");
                }
            }
            if("NO_RESEARCH_ONLY_OWNER".equals(o.audit.get("state"))){
                // No scores or verdicts are read from a protected queue.
                String slot;
                try(Cursor c=db.rawQuery("SELECT s.status,EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash=s.policy_hash)"
                        +" FROM r27_live_shadow s WHERE s.policy_hash=?",new String[]{o.id})){
                    slot=!c.moveToFirst()?"NO_EXPLORATION_SEAT":c.getInt(1)!=0?"PROTECTED_QUEUE":"UNVERIFIED_EXPLORER";
                }
                o.audit.put("roster",slot);
            }
        }
        return o;
    }
    void consume(ResearchWriteQueueR27.Batch b,ObserverResidualR24 source,Map<String,Object> pending){
        long cursor=((Number)pending.get("cursor")).longValue();
        String successor=HashingSU1.sha((String)pending.get("plan"));
        String rowState=(String)source.audit.get("state");
        boolean used=pending.containsKey("readback");
        require(base.equals(source.base)&&axis==number(pending.get("axis"))&&channel==number(pending.get("axisOffset"))
                &&cursor>turn&&used==(source.input()!=null));
        if(used){
            require(source.input().equals(pending.get("readback"))&&!consumed.equals(source.input()));
            String event=HashingSU1.fields(STEP,base,origin,source.input());
            String payload=JsonR27.write(source.audit);
            b.add("INSERT INTO "+EFFECT+"(event,policy,origin,input_hash,through_ordinal,next_plan,changed_lag,"
                            +"changed_prior,applied_to,decision,description) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                    event,base,origin,source.input(),source.end,successor,
                    Boolean.TRUE.equals(pending.get("lagChanged"))?1:0,Boolean.TRUE.equals(pending.get("priorChanged"))?1:0,
                    pending.getOrDefault("candidate",""),rowState,payload);
        }
        DiscoveryDutyR24 updated=new DiscoveryDutyR24(base,axis,channel,origin,registered,cursor,
                used?source.input():consumed,used?source.end:through,
                (String)source.audit.getOrDefault("roster",rowState),successor);
        b.add("UPDATE "+TABLE+" SET turn=?,consumed=?,through_ordinal=?,state=?,last_plan=?,proof=? WHERE policy=?",
                updated.turn,updated.consumed,updated.through,updated.state,successor,updated.seal,base);
        b.guardBefore(db->{
            DiscoveryDutyR24 current=oldest(db,axis,channel);
            if(current==null||!seal.equals(current.seal))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
}
