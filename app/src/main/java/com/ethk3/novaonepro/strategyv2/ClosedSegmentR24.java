package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** A registration and its last contiguous qualification receipt. The last
 * known draw, the decision target and this prefix remain distinct. */
final class ClosedSegmentR24 {
    final String experiment,digest;
    final long first,registered,globalIndex,through,n,acts,hits;
    private ClosedSegmentR24(String id,Cursor c){
        experiment=id;first=c.getLong(0);registered=c.getLong(1);globalIndex=c.getLong(3);
        through=c.getLong(4);n=c.getLong(5);acts=c.getLong(6);hits=c.getLong(7);
        digest=StatsR27.sha256(JsonR27.write(Arrays.asList("R24_CLOSED_1",id,first,registered,c.getString(2),globalIndex,
                through,n,acts,hits,c.getString(8),c.getString(9),c.getLong(10),c.getString(11),
                c.getDouble(12),c.getDouble(13),c.getDouble(14),c.getDouble(15),c.getDouble(16),c.getDouble(17))));
    }
    static ClosedSegmentR24 read(SQLiteDatabase db,String id){
        String sql="SELECT q.first_ordinal,q.registered_at,q.origin,s.global_index,e.last_ordinal,e.n,e.acts,e.hits,"+
                "e.state,r.digest,r.consumed_at,r.target_issue,e.alpha,e.target_rate,e.log_e_up,e.log_e_down,e.sum_u,e.sum_u2"+
                " FROM r27_live_shadow s JOIN r29_qual_calendar q ON q.experiment_id=s.policy_hash"+
                " AND q.registered_at=s.promoted_at AND q.origin='REGISTERED_BEFORE_FUTURE'"+
                " JOIN r27_eprocess e ON e.policy_hash=s.policy_hash AND e.global_index=s.global_index"+
                " LEFT JOIN r29_qual_receipt r ON r.experiment_id=s.policy_hash AND r.target_ordinal=e.last_ordinal"+
                " WHERE s.policy_hash=? AND NOT EXISTS(SELECT 1 FROM r29_qual_conflict z WHERE z.experiment_id=s.policy_hash)";
        try(Cursor c=db.rawQuery(sql,new String[]{id})){
            if(!c.moveToFirst())return null;
            ClosedSegmentR24 x=new ClosedSegmentR24(id,c);
            if(x.first<1||x.globalIndex<=0||x.registered<=0||x.n<0||x.acts<0||x.hits<0||x.hits>x.acts||x.acts>x.n
                    ||Double.compare(SequentialQualificationR27.alpha(x.globalIndex),c.getDouble(12))!=0)return null;
            if(x.n==0)return x.through==-1&&c.isNull(9)?x:null;
            return x.through>=x.first&&x.n==x.through-x.first+1&&c.getLong(10)>=x.registered
                    &&!c.isNull(9)&&c.getString(9).length()==64&&LiveInputR24.exact(c.getString(11),x.through)?x:null;
        }
    }
    boolean contains(long ordinal){return ordinal>=first&&ordinal<=through;}
    boolean endsAt(long latest){return n>0&&through==latest;}
    boolean current(SQLiteDatabase db){
        ClosedSegmentR24 now=read(db,experiment);
        return now!=null&&digest.equals(now.digest);
    }
    static final String ROWS=FreezeReturnR24.SELECT.replace(" FROM r27_live_frozen f ",
            ",r.digest,r.target_issue,r.act,r.hit,r.u,r.state_after,r.consumed_at FROM r27_live_frozen f ")+
            " LEFT JOIN r29_qual_receipt r ON r.experiment_id=f.policy_hash AND r.target_ordinal=f.target_ordinal ";
    boolean matches(FreezeReturnR24.Fact fact,Cursor c){
        RankedResultR24 f=fact.f;
        if(!contains(f.ordinal)||!experiment.equals(f.policy)||!fact.calendar||fact.first!=first||fact.registered!=registered
                ||!fact.valid()||c.isNull(39)||!f.issue.equals(c.getString(40))||c.getInt(41)!=f.act
                ||c.getInt(42)!=(f.act==1?f.hit:-1)||c.getLong(45)<fact.verdict.settled)return false;
        var row=new QualificationInboxR29.Row(f.ordinal,f.issue,fact.status,f.act,f.a,f.b,f.c,f.hit,fact.verdict.actual);
        return Double.compare(c.getDouble(43),f.act==1?f.hit-StatsR27.BASE:0)==0
                &&QualificationInboxR29.digest(experiment,row).equals(c.getString(39));
    }
}
