package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** A SELECT training receipt is deliberately not part of the immutable
 * TRAIN frame. It cannot feed back into the allocation that spawned it. */
public final class MechanismReplayR24 {
    static final String TABLE="r24_mechanism_replay";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(probe TEXT NOT NULL,development TEXT NOT NULL,"+
                "dataset TEXT NOT NULL,generation INTEGER NOT NULL,detail TEXT NOT NULL,checksum TEXT NOT NULL,"+
                "PRIMARY KEY(probe,generation))");
    }
    static void revalidate(SQLiteDatabase db,Map<?,?> stats,List<EvolutionLoopR27.Pending> pending,String dataset){
        if(!stats.containsKey(MechanismStudyR24.KEY))return;
        try{MechanismStudyR24.recheck(db,map(stats.get(MechanismStudyR24.KEY)),dataset);}
        catch(IllegalArgumentException stale){
            for(EvolutionLoopR27.Pending p:pending)if(p.spec!=null&&p.spec.meta!=null&&
                    MechanismStudyR24.OP.equals(p.spec.meta.operator)){
                p.state="RESEARCH_STALE";p.reason="R24_MECHANISM_SOURCE_NO_LONGER_VALID";
            }
        }
    }
    static String checksum(String probe,String dev,String dataset,int generation,String json){
        return HashingSU1.fields("R24_MECHANISM_REPLAY1",probe,dev,dataset,Integer.toString(generation),json);
    }
    static void append(ResearchWriteQueueR27.Batch b,Map<?,?> stats,String dataset,int generation){
        if(!stats.containsKey(MechanismStudyR24.KEY))return;
        Map<?,?> ledger=map(stats.get(MechanismStudyR24.KEY));
        String probe=hash(ledger.get("R08")),dev=hash(ledger.get("R12")),json=JsonR27.write(ledger);
        check(json.length()<=16384,"MECHANISM_RECEIPT_SIZE");
        b.add("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?)",probe,dev,dataset,generation,json,
                checksum(probe,dev,dataset,generation,json));
    }
    public static String describe(SQLiteDatabase db,String probe){
        try(Cursor exists=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='"+TABLE+"'",null)){
            if(!exists.moveToFirst())return "等待训练回执表就绪";
        }
        try(Cursor c=db.rawQuery("SELECT development,dataset,generation,CASE WHEN length(CAST(detail AS BLOB))<=16384 "+
                "THEN detail END,checksum FROM "+TABLE+" WHERE probe=? ORDER BY generation DESC LIMIT 1",new String[]{probe})){
            if(!c.moveToFirst())return "本次探针暂无对应的子代训练回执。";
            String dev=c.getString(0),dataset=c.getString(1),raw=c.getString(3);
            int g=c.getInt(2);check(raw!=null,"REPLAY_BYTES");
            equal(checksum(probe,dev,dataset,g,raw),c.getString(4),"MECHANISM_RECEIPT");
            Map<?,?> ledger=map(JsonR27.parse(raw));equal(probe,ledger.get("R08"),"PROBE");
            equal(dev,ledger.get("R12"),"DEVELOPMENT");MechanismStudyR24.recheck(db,ledger,dataset);
            Map<?,?> children=map(ledger.get("proposals"));
            String generator=MechanismStudyR24.GENERATOR;
            long before=number(map(ledger.get("neutral")).get(generator));
            long after=number(map(ledger.get("allocated")).get(generator));
            check(after-before==children.size()&&after>before&&children.size()<=2,"TICKETS");
            StringBuilder text=new StringBuilder("第 ").append(g).append(" 代 · 符号公式名额 ").append(before)
                    .append(" → ").append(after).append(" · 开发期共同出手 ").append(number(ledger.get("jointActions")))
                    .append(" · 残差相关 ").append(ledger.get("residualCorrelation"))
                    .append(" · 双向补救 ").append(number(ledger.get("rescuedByLeft"))).append("/")
                    .append(number(ledger.get("rescuedByRight"))).append(" · 仅供探索");
            for(Map.Entry<?,?> e:children.entrySet()){
                Map<?,?> m=map(e.getValue());String child=hash(e.getKey());equal(child,m.get("child"),"PROPOSAL");
                long born=number(m.get("born")),trained=number(m.get("trained"));
                check(number(m.get("granted"))==1&&0<=trained&&trained<=born&&born<=1,"BIRTH_FUNNEL");
                text.append("\n位置 ").append(number(m.get("position"))).append(" · ").append(m.get("mechanism"))
                        .append(" → ").append(child,0,10).append(" · 出生 ").append(born).append(" · 训练 ").append(trained);
                if(trained==0){text.append(" · ").append(m.get("replayState"));continue;}
                long n=number(m.get("calendar")),actions=number(m.get("actions")),wins=number(m.get("wins"));
                long passes=number(m.get("passes")),missing=number(m.get("gaps"))+number(m.get("unavailable"));
                check("SELECT".equals(m.get("role"))&&n==number(m.get("throughOrdinal"))-number(m.get("fromOrdinal"))+1&&
                        n==actions+passes+missing&&wins>=0&&wins<=actions&&passes>=0&&missing>=0,"MECHANISM_DENOMINATOR");
                MechanismStudyR24.original(db,dataset,child);
                text.append(" · 开发命中/出手 ").append(wins).append("/").append(actions)
                        .append(" · 弃权 ").append(passes).append(" · 缺失 ").append(missing).append(" · 共 ").append(n).append(" 期");
            }
            return text.toString();
        }catch(IllegalArgumentException invalid){return "训练回执或原策略失效，未计入。";}
    }
}
