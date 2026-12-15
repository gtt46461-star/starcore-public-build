package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** Small, write-once copy of the precise pre-draw SU2 forecast. Reading it in
 * the future does not require a pending draw or a current league membership. */
public final class LeagueOriginR24 {
    private LeagueOriginR24(){}
    private static String hex(byte[] data){
        StringBuilder b=new StringBuilder(data.length*2);
        for(byte x:data)b.append(Character.forDigit((x>>>4)&15,16)).append(Character.forDigit(x&15,16));
        return b.toString();
    }
    public static Map<String,Object> freeze(SQLiteDatabase db,String genome,String target,String commitment){
        var f=Su2OriginalR24.read(db,genome,TargetIssueResolver.sequenceOrdinalSU1(target));
        if(f==null||f.reason!=null||!f.pending||!f.prediction.action.act||!f.commitment.equals(commitment))
            throw new IllegalStateException("R24_LEAGUE_ORIGINAL");
        var p=f.prediction;
        Map<String,Object> o=new TreeMap<>();
        o.put("lane",p.lane);o.put("policy",p.policy);o.put("seq",p.target);o.put("through",p.through);
        o.put("checkpoint",p.checkpoint);o.put("state",p.state);o.put("source",p.source);o.put("generation",p.generation);
        o.put("frozen",f.frozen);o.put("deadline",p.deadline);o.put("step",p.action.t);
        o.put("position",p.action.position);o.put("mask",p.action.mask);
        o.put("score",Double.toHexString(p.action.gscore));o.put("raw",Double.toHexString(p.action.phat));
        o.put("table",hex(p.table));o.put("commitment",f.commitment);
        return o;
    }
}
