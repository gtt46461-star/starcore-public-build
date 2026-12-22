package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;

/** Optional companion to a historical execution. No new permission, forecast,
 * future or money is recorded here. Original outcome tapes stay byte-identical.
 * Each 16-bit record is 4 bits of site, 10 membership bits and 2 outcome bits. */
public final class BoardTimelineR24 {
    static final String TABLE="r24_formula_sites";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(execution TEXT PRIMARY KEY NOT NULL REFERENCES "+
                FormulaCurveR24.SERIES+"(execution) ON DELETE CASCADE,curve TEXT NOT NULL,"+
                "n INTEGER NOT NULL CHECK(n BETWEEN 1 AND 65536),sites BLOB NOT NULL CHECK(length(sites)=2*n),seal TEXT NOT NULL)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_replace BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE execution=NEW.execution AND "+
                "(curve<>NEW.curve OR n<>NEW.n OR sites<>NEW.sites OR seal<>NEW.seal))"+
                " BEGIN SELECT RAISE(ABORT,'R24_SITE_REPLACEMENT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_update BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_SITE_UPDATE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_delete BEFORE DELETE ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+FormulaCurveR24.SERIES+" WHERE execution=OLD.execution)"+
                " BEGIN SELECT RAISE(ABORT,'R24_SITE_OWNER_PRESENT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_release AFTER DELETE ON "+FormulaCurveR24.SERIES+
                " BEGIN DELETE FROM "+TABLE+" WHERE execution=OLD.execution; END");
    }
    private final byte[] bits;
    private final int[] chosen=new int[10],signals=new int[10],correct=new int[10];
    public final int n,scored,acts,hits,changes,distinct;
    private static void check(boolean ok){
        if(!ok)throw new IllegalArgumentException("R24_SELECT_SITE_MISMATCH");
    }
    private BoardTimelineR24(int count,byte[] map,FormulaCurveR24 curve){
        check(count>0&&count<=FormulaCurveR24.MAX_COUNT&&map!=null&&map.length==count*2);
        bits=map;n=count;
        int valid=0,moves=0,used=0,last=0,total=0,win=0;
        for(int j=0;j<n;j++){
            int site=site(j),code=state(j),set=members(j);
            if(curve!=null)check(curve.state(j)==code);
            if(code==FormulaCurveR24.GAP){check(site==0&&set==0);continue;}
            check(site>=1&&site<=10&&Integer.bitCount(set)==3);
            chosen[site-1]++;valid++;
            if(code==FormulaCurveR24.PASS)continue;
            signals[site-1]++;used|=1<<(site-1);total++;
            if(last!=0&&last!=site)moves++;last=site;
            if(code==FormulaCurveR24.HIT){correct[site-1]++;win++;}
        }
        scored=valid;changes=moves;distinct=Integer.bitCount(used);acts=total;hits=win;
        if(curve!=null)check(curve.acts==total&&curve.hits==win&&curve.scored==valid);
    }
    public int site(int j){check(j>=0&&j<n);return (bits[2*j]&255)>>>4;}
    public int state(int j){check(j>=0&&j<n);return bits[2*j+1]&3;}
    public int members(int j){
        check(j>=0&&j<n);
        return ((bits[2*j]&15)<<6)|((bits[2*j+1]&255)>>>2);
    }
    public int forecasts(int i){return chosen[i];}
    public int actions(int i){return signals[i];}
    public int wins(int i){return correct[i];}
    public String summary(){
        return "十位联选 · "+scored+" 期选位 · "+acts+" 次信号覆盖 "+distinct+" 个位置 · 信号间换位 "+changes+" 次";
    }
    public String detail(int j){
        int site=site(j);
        if(site==0)return "本期无有效评分";
        int mask=members(j);
        var set=new StringJoiner(" / ");
        for(int i=0;i<10;i++)if((mask&(1<<i))!=0)set.add(Integer.toString(i+1));
        int code=state(j);
        return "第 "+site+" 位 · "+set+" · "+
            (code==FormulaCurveR24.PASS?"规则跳过":code==FormulaCurveR24.HIT?"命中":"未中");
    }
    static BoardTimelineR24 from(ReplayEvaluatorR27.Trace trace,int first,int end){
        check(trace.position==0&&trace.from<=first&&first<end&&end<=trace.to&&end-first<=FormulaCurveR24.MAX_COUNT);
        byte[] map=new byte[2*(end-first)];
        for(int t=first;t<end;t++){
            if(trace.skipped[t])continue;
            int k=trace.at(t),mask=0;
            for(int r=0;r<3;r++){
                int j=trace.k3[3*t+r];check(j>=0&&j<10);mask|=1<<j;
            }
            check((trace.hit[t]==0||trace.hit[t]==1)&&k>=1&&k<=10&&Integer.bitCount(mask)==3);
            int state=!trace.act[t]?FormulaCurveR24.PASS:trace.hit[t]==1?FormulaCurveR24.HIT:FormulaCurveR24.MISS;
            int word=(k<<12)|(mask<<2)|state;
            map[2*(t-first)]=(byte)(word>>>8);map[2*(t-first)+1]=(byte)word;
        }
        return new BoardTimelineR24(end-first,map,null);
    }
    private String seal(String execution,String curve){
        return HashingSU1.fields("R24_SELECT_SITES_1",execution,curve,Integer.toString(n),HashingSU1.bytes(bits));
    }
    // One owner-bound row, replayable through the standard publication
    // compiler. A direct writer and a grouped writer may have different
    // preceding statements, so changes() cannot be the source of identity.
    void append(ResearchWriteQueueR27.Batch batch,FormulaExecutionR24.Record r,String proof){
        check(scored==r.scored&&acts==r.acts&&hits==r.hits);
        batch.add("INSERT OR IGNORE INTO "+TABLE+"(execution,curve,n,sites,seal) VALUES(?,?,?,?,?)",
                r.proof,proof,n,bits,seal(r.proof,proof));
    }
    public static BoardTimelineR24 read(SQLiteDatabase db,CancellationSignal cancel,FormulaCurveR24 owner){
        if(owner==null||!owner.complete()||!RankedResultR24.has(db,TABLE))return null;
        try(Cursor q=db.rawQuery("SELECT s.n,s.curve,CASE WHEN length(s.sites)<=131072 THEN s.sites END,s.seal,c.proof "+
                "FROM "+TABLE+" s JOIN "+FormulaCurveR24.SERIES+" c USING(execution) WHERE s.execution=?",
                new String[]{owner.execution},cancel)){
            if(!q.moveToFirst())return null;
            check(q.getType(0)==Cursor.FIELD_TYPE_INTEGER&&q.getLong(0)==owner.n&&
                    q.getType(1)==Cursor.FIELD_TYPE_STRING&&q.getType(2)==Cursor.FIELD_TYPE_BLOB&&
                    q.getType(3)==Cursor.FIELD_TYPE_STRING&&q.getString(1).equals(q.getString(4))&&q.getString(1).equals(owner.outcomeProof()));
            var row=new BoardTimelineR24(owner.n,q.getBlob(2),owner);
            check(row.seal(owner.execution,q.getString(1)).equals(q.getString(3))&&!q.moveToNext());
            return row;
        }
    }
}
