package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.Arrays;

/** Compact immutable settlement index. The sole R36 writer creates it with the
 * first settlement. It has no permission to mint a selection, bet or award. */
final class ExposureResultR24 {
    static final String TABLE="research_exact_result_r24";
    static final String COLUMNS="target_issue,trade_id,version_id,origin_seal,grant_id,generation,proof_hash,authorization_digest,"+
            "candidate_id,model_hash,certificate_hash,position,n1,n2,n3,actual_number,hit,pnl,draw_hash,committed_at,settled_at,seal";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"(target_issue TEXT PRIMARY KEY,trade_id INTEGER NOT NULL UNIQUE,"+
            "version_id TEXT NOT NULL,origin_seal TEXT NOT NULL,grant_id TEXT NOT NULL,generation INTEGER NOT NULL,"+
            "proof_hash TEXT NOT NULL,authorization_digest TEXT NOT NULL,candidate_id TEXT NOT NULL,model_hash TEXT NOT NULL,"+
            "certificate_hash TEXT NOT NULL,position INTEGER NOT NULL,n1 INTEGER NOT NULL,n2 INTEGER NOT NULL,n3 INTEGER NOT NULL,"+
            "actual_number INTEGER NOT NULL,hit INTEGER NOT NULL,pnl REAL NOT NULL,draw_hash TEXT NOT NULL,"+
            "committed_at INTEGER NOT NULL,settled_at INTEGER NOT NULL,seal TEXT NOT NULL,"+
            "CHECK(length(target_issue)=12 AND trade_id>0 AND generation>0 AND position BETWEEN 1 AND 10 AND actual_number BETWEEN 1 AND 10 "+
            "AND hit IN(0,1) AND length(seal)=64 AND settled_at>=committed_at AND committed_at>0))";

    static void ensure(SQLiteDatabase db){
        db.execSQL(DDL);
        for(String op:new String[]{"UPDATE","INSERT","DELETE"}){
            String collision="INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+TABLE+
                    " WHERE target_issue=NEW.target_issue OR trade_id=NEW.trade_id)":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_result_no_"+op.toLowerCase(java.util.Locale.ROOT)+
                    " BEFORE "+op+" ON "+TABLE+collision+" BEGIN SELECT RAISE(ABORT,'R24_RESULT_IMMUTABLE'); END");
        }
    }

    final String target,version,origin,grant,proof,authorization,candidate,model,certificate,draw,seal;
    final long id,generation,committed,settled;
    final int position,a,b,c,actual,hit;
    final double pnl;

    private ExposureResultR24(FrozenTradeR24 t,String owner,Models.Draw d,long now){
        target=t.target;id=t.trade;version=t.version;origin=owner;grant=t.grant;generation=t.generation;proof=t.proof;
        authorization=HashingSU1.text(t.authorization);candidate=t.candidate;model=t.model;certificate=t.certificate;
        position=t.position;a=t.n1;b=t.n2;c=t.n3;
        actual=d.getNumberAtPosition(position);hit=expectedHit();pnl=expectedPnl();
        draw=DrawHashR36.sha256V2(d);committed=t.committed;settled=now;seal=digest();
    }

    ExposureResultR24(Cursor x){
        target=x.getString(0);id=x.getLong(1);version=x.getString(2);origin=x.getString(3);
        grant=x.getString(4);generation=x.getLong(5);proof=x.getString(6);authorization=x.getString(7);
        candidate=x.getString(8);model=x.getString(9);certificate=x.getString(10);position=x.getInt(11);
        a=x.getInt(12);b=x.getInt(13);c=x.getInt(14);actual=x.getInt(15);hit=x.getInt(16);pnl=x.getDouble(17);
        draw=x.getString(18);committed=x.getLong(19);settled=x.getLong(20);seal=x.getString(21);
    }

    private int expectedHit(){return actual==a||actual==b||actual==c?1:0;}
    private double expectedPnl(){return hit==1?AppConfig.WIN_PNL_K3:AppConfig.MISS_PNL_K3;}
    private Object[] fields(){
        return new Object[]{target,id,version,origin,grant,generation,proof,authorization,candidate,model,certificate,
                position,a,b,c,actual,hit,pnl,draw,committed,settled};
    }
    private String digest(){
        Object[] f=fields();f[17]=Double.toHexString(pnl);
        return HashingSU1.fields("R24_RESULT_V1",V51Repository.GAME_CODE,JsonR27.write(Arrays.asList(f)));
    }
    boolean valid(){
        return id>0&&TargetIssueResolver.isValid(target)&&generation>0&&RealConsentR24.route(candidate)!=null&&
                committed>0&&settled>=committed&&AppConfig.isValidPosition(position)&&DecisionGateEngine.b12K3(a,b,c)&&
                actual>=1&&actual<=10&&hit==expectedHit()&&Double.compare(pnl,expectedPnl())==0&&digest().equals(seal);
    }

    static void record(SQLiteDatabase db,FrozenTradeR24 t,Models.Draw draw,long now){
        if(!db.inTransaction()||!t.target.equals(draw.issue))throw new IllegalStateException("R24_RESULT_OWNER");
        String owner;
        try(Cursor c=db.rawQuery("SELECT seal FROM "+ExactOriginR24.TABLE+
                " WHERE target_issue=? AND trade_id=? AND proof_hash=?",new String[]{t.target,Long.toString(t.trade),t.proof})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_RESULT_NO_ORIGIN");
            owner=c.getString(0);
        }
        var result=new ExposureResultR24(t,owner,draw,now);
        if(!result.valid())throw new IllegalStateException("R24_RESULT_INTEGRITY");
        Object[] row=Arrays.copyOf(result.fields(),22);row[21]=result.seal;
        db.execSQL("INSERT INTO "+TABLE+"("+COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",row);
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE target_issue=?",new String[]{t.target})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_RESULT_NOT_WRITTEN");
            var actual=new ExposureResultR24(c);
            if(!actual.valid()||!actual.seal.equals(result.seal)||c.moveToNext())
                throw new IllegalStateException("R24_RESULT_REBOUND");
        }
    }
}
