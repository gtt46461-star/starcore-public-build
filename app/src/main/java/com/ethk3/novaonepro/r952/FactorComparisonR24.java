package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.r952.FactorFrontierR24.*;

/** Single-page research projection. Reconstruct both score tapes, five
 * timing traces and their own outcomes before showing a comparison. */
public final class FactorComparisonR24 {
    public static final class Side {
        public final String arm,candidate,artifact,seal,reason,receipt;
        public final boolean feasible,selected;
        public final int hits,actions;
        public final double ce,brier,rawTop3Brier;
        public final long p95;
        public final List<String> rows;
        private final int[] blocks;
        Side(Group g,int i){
            Point p=g.points[i];
            arm=p.arm;candidate=p.candidate;artifact=p.artifact;
            seal=g.seals[i];reason=g.outcomes[i];feasible=g.feasible[i];selected=i==g.winner;
            hits=p.audit.hits;actions=p.audit.selected;blocks=p.score.blocks.clone();
            ce=p.score.ce;brier=p.score.brier;rawTop3Brier=p.brierTop3;p95=p.time.p95;rows=p.daily;
            receipt=g.contents[i];
        }
        public int hits(int block){return blocks[block];}
    }
    public String pair="",before="",after="",why="",first="",last="",proof="",decision="",hint="",application="";
    public int position;
    public final boolean canGrant=false,independent=false;
    public final List<String> states=new ArrayList<>();
    public Side control,variant;
    private FactorComparisonR24(){}
    private static String neighbor(SQLiteDatabase db,String pair,boolean forward,CancellationSignal signal){
        String q="SELECT DISTINCT pair FROM "+FactorStudyR24.source(db)+(pair.isEmpty()?"":" WHERE pair"+(forward?">?":"<?"))
                +" ORDER BY pair "+(forward?"ASC":"DESC")+" LIMIT 1";
        try(Cursor c=db.rawQuery(q,pair.isEmpty()?null:new String[]{pair},signal)){return c.moveToFirst()?c.getString(0):"";}
    }
    private void current(SQLiteDatabase db,String requested,long now,CancellationSignal signal){
        if(!FactorStudyR24.installed(db)){why="WAIT_SCHEMA";return;}
        pair=requested.isEmpty()?neighbor(db,"",false,signal):requested;
        if(pair.isEmpty()){why="NO_PAIR";return;}
        before=neighbor(db,pair,false,signal);after=neighbor(db,pair,true,signal);
        if(!FeatureProofR24.exists(db,GROUP)){why="WAIT_SCHEMA";return;}
        try(Cursor c=db.rawQuery("SELECT f.arm,f.state,f.reason,g.policy,h.state,h.pass_no,h.next_index,w.why,j.seal"+
                " FROM "+FactorStudyR24.source(db)+" f LEFT JOIN "+GROUP+" g ON f.pair=g.pair LEFT JOIN "+
                DevelopmentScreenR24.SCORE+" s ON s.protocol=f.protocol LEFT JOIN "+DevelopmentScreenR24.CLOCK+
                " h ON s.artifact=h.artifact LEFT JOIN "+WAIT+" w ON w.pair=f.pair LEFT JOIN "+FINAL+
                " j ON j.pair=f.pair WHERE f.pair=? ORDER BY f.side",new String[]{pair},signal)){
            while(c.moveToNext()){
                states.add(c.getString(0)+" · "+c.getString(1)+" · "+c.getString(2)+
                        (c.isNull(4)?"":" · "+c.getString(4)+" "+c.getInt(5)+"/5，段内 "+c.getInt(6)+"/120"));
                if(c.isNull(3))why="NO_PREDECLARATION";
                else if(!VERSION.equals(c.getString(3)))why="OTHER_VERSION";
                else if(c.isNull(8))why=c.isNull(7)?"WAIT_BOTH_ORIGINALS":c.getString(7);
            }
        }
        if(states.size()!=2){why="PAIR_INCOMPLETE";return;}
        if(!why.isEmpty())return;
        try{
            var g=new Group(db,Integer.parseInt(pair),now,signal);
            g.verify(db,now);
            var seal=g.seal(g.committed(db));
            try(Cursor c=db.rawQuery("SELECT seal,baseline,actual,variant,program,outcome,at,receipt FROM "+ACTION+
                    " WHERE pair=?",new String[]{pair},signal)){
                if(c.moveToFirst()){
                    if(!seal.equals(c.getString(0))||g.hint.isEmpty()||c.getLong(6)<g.committed(db)||c.getLong(6)>now||
                            !receipt(g.pair,seal,c.getString(1),c.getString(2),c.getLong(3),c.getString(4),
                                    c.getString(5),c.getLong(6)).equals(c.getString(7))){
                        why="UNVERIFIED_RESEARCH_USE";return;
                    }
                    application=c.getString(1)+" → "+c.getString(2)+"\n变体 "+c.getLong(3)+"\n"+c.getString(4)+"\n"+c.getString(5);
                }
            }
            control=new Side(g,0);variant=new Side(g,1);
            first=g.plan.first;last=g.plan.last;position=g.plan.position;
            proof=seal;decision=g.reason;hint=g.hint;
        }catch(IllegalArgumentException conflict){
            String code=String.valueOf(conflict.getMessage());
            why=code.matches("R24_[A-Z0-9_]{1,84}")?code:"SOURCE_OR_TIMING_CHANGED";
        }
    }
    public static FactorComparisonR24 read(SQLiteDatabase db,String requested,long now,CancellationSignal stop){
        if(!requested.isEmpty()&&(!requested.matches("0|[1-9][0-9]{0,9}")||Long.parseLong(requested)>=Integer.MAX_VALUE
                ||Long.parseLong(requested)>=200&&!FeatureProofR24.exists(db,com.ethk3.novaonepro.FactorRoundLedgerR35.ARM)))
            throw new IllegalArgumentException("R24_FACTOR_SELECTOR");
        var result=new FactorComparisonR24();
        result.current(db,requested,now,stop);return result;
    }
}
