package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.GenerationLedgerR35;
import java.util.*;
import static com.ethk3.novaonepro.GenerationLedgerR35.EVENTS;
import static com.ethk3.novaonepro.strategyv2.RuntimeR27.LOOP;

/** Facts about a generation, in the cursor transaction that produced them.
 * None of the external scores are made available to the optimizer. */
final class GenerationEventsR35 {
    private GenerationEventsR35(){}
    private static final String HEAD="generationHeadR35",ABI="R35_GENERATION_V1";
    private static final String EDGE="CHAMPION_FROZEN_FOR_CONFIRMATION";
    private static final String MATCH=" WHERE loop=? AND dataset_hash=? AND generation=?";
    private static void require(boolean ok){
        if(!ok)throw new IllegalStateException("R35_GENERATION_EVENT_MISMATCH");
    }
    private static String seal(String dataset,long generation,int step,String task,String kind,String prior,String body){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(ABI,LOOP,dataset,generation,step,task,kind,prior,body)));
    }
    private static String[] args(String dataset,long generation,int step){
        return new String[]{LOOP,dataset,Long.toString(generation),Integer.toString(step)};
    }
    private static String at(SQLiteDatabase db,String dataset,long gen,int step){
        try(Cursor c=db.rawQuery("SELECT digest FROM "+EVENTS+MATCH+" AND step=?",args(dataset,gen,step))){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    private static String packet(SQLiteDatabase db,String key){
        if(key.isEmpty())return null;
        try(Cursor c=db.rawQuery("SELECT packet_json FROM r30_frozen_confirm WHERE task_key=?",new String[]{key})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    private static void lineage(ResearchWriteQueueR27.Batch batch,FrozenConfirmationR30.Task t){
        if(t.previous==null||t.previous.policyHash.equals(t.champion.policyHash))return;
        String child=t.champion.policyHash,parent=t.previous.policyHash;
        batch.add("INSERT OR IGNORE INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at,origin) "
                +"VALUES(?,?,?,?,?,?,?)",child,parent,EDGE,"SUCCESSION",t.generation,t.frozenAt,LOOP);
    }
    private static void checkLineage(SQLiteDatabase db,FrozenConfirmationR30.Task t){
        if(t.previous==null||t.previous.policyHash.equals(t.champion.policyHash))return;
        String child=t.champion.policyHash,parent=t.previous.policyHash;
        try(Cursor c=db.rawQuery("SELECT operator FROM r27_lineage WHERE child_hash=? AND parent_hash=? AND role=?",
                new String[]{child,parent,EDGE})){
            require(c.moveToFirst()&&"SUCCESSION".equals(c.getString(0)));
        }
    }
    /** Prepare the wire form before entering the writer. The hash is
     * included in the original cursor, including grouped publication. */
    static void stage(ResearchWriteQueueR27.Batch batch,SQLiteDatabase ro,EvolutionLoopR27 loop,
                      Map<String,Object> stats,int gen,int step,FrozenConfirmationR30.Task source,
                      FrozenConfirmationR30.Result external){
        if(step<7||step>9)throw new IllegalArgumentException("R35_GENERATION_STEP");
        String dataset=loop.context().data.datasetHash;
        String prior=(String)stats.getOrDefault(HEAD,"");
        var request=loop.pendingConfirmation;
        String task=request==null?"":request.key;
        String requested=request==null?null:request.json();
        String original=step==8?packet(ro,task):null;
        var fact=new LinkedHashMap<String,Object>();
        fact.put("source",loop.sourceCommit);
        fact.put("leader",loop.champion==null?null:loop.champion.policyHash());
        fact.put("priorPhaseMissing",step>7&&prior.isEmpty());
        if(request!=null){
            require(gen==request.generation&&dataset.equals(request.datasetHash)
                    &&request.champion.policyHash.equals(fact.get("leader")));
            fact.put("request",StatsR27.sha256(requested));
            fact.put("parent",request.previous==null?null:request.previous.policyHash);
            fact.put("block",request.block);
        }
        String kind;
        if(step==7){
            var row=loop.lastRecord;
            require(prior.isEmpty()&&((Number)row.get("generation")).longValue()==gen
                    &&dataset.equals(row.get("datasetHash"))&&Objects.equals(fact.get("leader"),row.get("championHash")));
            kind=Boolean.TRUE.equals(row.get("leaderChangedR35"))?"DEVELOPMENT_CHANGE":"DEVELOPMENT";
            for(String k:new String[]{"leaderAtOpenR35","islandChampionSimilarity",BoardNominationR24.KEY,"closureR35"})
                fact.put(k,row.get(k));
            fact.put("generationRecord",StatsR27.sha256(JsonR27.write(row)));
        }else if(step==8){
            require(loop.confirmationDispatched==(request!=null));
            kind=request==null?"NO_REQUEST":original==null?"PACKET_COMMITTED":"PRIOR_PACKET_RETAINED";
            if(original!=null)fact.put("retainedPacket",StatsR27.sha256(original));
        }else{
            kind="GENERATION_CLOSED";
            require(stats.get("closureR35") instanceof Map);
            fact.put("close",stats.get("closureR35"));
            if(external!=null){
                require(source!=null&&source.key.equals(task)&&source.datasetHash.equals(dataset));
                fact.put("externalGeneration",source.generation);
                fact.put("externalResult",StatsR27.sha256(external.json()));
            }
        }
        String body=JsonR27.write(fact);
        String digest=seal(dataset,gen,step,task,kind,prior,body);
        String result=external==null?null:external.json();
        String packetAtClose=result==null?null:source.json();
        if(step==8&&request!=null&&original==null)lineage(batch,request);
        stats.put(HEAD,digest);
        batch.guardAfter(db->{
            GenerationLedgerR35.require(db);
            require(at(db,dataset,gen,step-1).equals(prior));
            String old=at(db,dataset,gen,step);
            if(!old.isEmpty())require(old.equals(digest));
            if(step==8&&request!=null){
                String expected=original==null?requested:original;
                require(expected.equals(packet(db,task)));
                if(original==null){
                    try(Cursor c=db.rawQuery("SELECT policy_hash,dataset_hash,block_id,generation FROM r30_frozen_confirm WHERE task_key=?",
                            new String[]{task})){
                        require(c.moveToFirst()&&request.champion.policyHash.equals(c.getString(0))
                                &&dataset.equals(c.getString(1))&&request.block==c.getLong(2)&&gen==c.getInt(3));
                    }
                    checkLineage(db,request);
                }
            }
            if(result!=null){
                try(Cursor c=db.rawQuery("SELECT packet_json,result_json FROM r30_frozen_confirm WHERE task_key=? AND state='DONE'",
                        new String[]{task})){
                    require(c.moveToFirst()&&packetAtClose.equals(c.getString(0))&&result.equals(c.getString(1)));
                }
            }
            if(old.isEmpty())db.execSQL("INSERT INTO "+EVENTS+
                    "(loop,dataset_hash,generation,step,task_key,kind,prior,detail_json,digest) VALUES(?,?,?,?,?,?,?,?,?)",
                    new Object[]{LOOP,dataset,gen,step,task,kind,prior,body,digest});
            try(Cursor c=db.rawQuery("SELECT task_key,kind,prior,detail_json,digest FROM "+EVENTS+MATCH+" AND step=?",
                    args(dataset,gen,step))){
                require(c.moveToFirst()&&task.equals(c.getString(0))&&kind.equals(c.getString(1))
                        &&prior.equals(c.getString(2))&&body.equals(c.getString(3))&&digest.equals(c.getString(4)));
            }
            return 0;
        });
    }

    static String summary(SQLiteDatabase db,String dataset,long gen,CancellationSignal stop){
        String prior="",task=null;int phase=0;
        StringBuilder out=new StringBuilder();
        try(Cursor c=db.rawQuery("SELECT step,task_key,kind,prior,detail_json,digest FROM "+EVENTS+MATCH+" ORDER BY step",
                new String[]{LOOP,dataset,Long.toString(gen)},stop)){
            while(c.moveToNext()){
                int step=c.getInt(0);
                String key=c.getString(1),kind=c.getString(2),body=c.getString(4);
                require((phase==0||step==phase+1)&&(task==null||key.equals(task))
                        &&prior.equals(c.getString(3))&&seal(dataset,gen,step,key,kind,prior,body).equals(c.getString(5)));
                var doc=(Map<?,?>)JsonR27.parse(body);
                if(phase==0&&step>7)out.append("\n早期阶段无回执");
                if(step==7){
                    out.append("\n开发领先").append("DEVELOPMENT_CHANGE".equals(kind)?"变更":"未变更")
                            .append(" · 岛间相似度 ").append(doc.get("islandChampionSimilarity")==null?"样本不足":doc.get("islandChampionSimilarity"));
                    if(doc.get(BoardNominationR24.KEY) instanceof Map){
                        var board=(Map<?,?>)doc.get(BoardNominationR24.KEY);
                        out.append(" · 整盘可提名 ").append(board.get("boards"));
                    }
                }
                if(step==8)out.append("\n送审 ").append("NO_REQUEST".equals(kind)?"无请求":
                        ("PACKET_COMMITTED".equals(kind)?"已落库 ":"保留原任务 ")+key);
                if(step==9){
                    var close=(Map<?,?>)doc.get("close");
                    int measured=0;var rows=(List<?>)close.get("ablations");
                    for(Object item:rows)if("MEASURED".equals(((List<?>)item).get(5)))measured++;
                    out.append("\n代末迁移 ").append(close.get("migrated")).append(" · 有效消融 ").append(measured).append('/').append(rows.size());
                    if(doc.get("externalGeneration")!=null)out.append(" · 外部确认来源 G").append(doc.get("externalGeneration"));
                }
                phase=step;task=key;prior=c.getString(5);
            }
        }
        if(phase==0)return "\n该代无分步回执";
        if(phase<9)out.append("\n代末待执行");
        return out.toString();
    }
}
