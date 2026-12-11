package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.Map;

/** Isolated component fixtures for the existing SQL/Java production readers. */
public final class BusinessCases11 {
    private BusinessCases11() {}

    public static boolean admits(long bytes, boolean bounded) {
        DatabaseCoordinator.WriteContext c = DatabaseCoordinator.WriteContext.of(
            DatabaseCoordinator.WriteClass.RESEARCH_DATA, "R27_CALIBRATION").withWorkload(2, bytes, 2, 0, bounded);
        return WriteBudgetR341.forLane(c, 1000, 10).canAdmit(11);
    }

    private static String settle(SQLiteDatabase db, String issue, long returned, long actualOpen, long seen) {
        db.execSQL("INSERT INTO " + BaselineShadowR34.TABLE
            + "(game_code,target_issue,base_issue,role,position,mask,input_hash,numerical_abi,source_commit,"
            + "deadline_wall,deadline_elapsed,frozen_wall,frozen_elapsed,boot_id,returned_wall,returned_elapsed,state)"
            + " VALUES(?,?,?,'S0_BASELINE',1,14,'input','abi','source',150000,150000,100000,100000,'boot',?,?,'FROZEN')",
            new Object[]{DatabaseCoordinator.GAME_CODE, issue, TargetIssueResolver.fromSequenceOrdinalSU1(TargetIssueResolver.sequenceOrdinalSU1(issue)-1), returned, returned});
        Models.Draw draw = new Models.Draw();
        draw.issue=issue; draw.numbers=new int[]{1,2,3,4,5,6,7,8,9,10}; draw.openTime=actualOpen; draw.fetchTime=seen;
        BaselineShadowR34.settleWithin(db,draw,160000);
        try (Cursor c=db.rawQuery("SELECT state,hit FROM "+BaselineShadowR34.TABLE+" WHERE target_issue=?",new String[]{issue})) {
            c.moveToFirst(); return c.getString(0)+"/"+(c.isNull(1)?"null":c.getInt(1));
        }
    }

    /** Minimal column set read by the unchanged attribution JOIN. Populate only this in-memory test database. */
    static void attribution(Map<String,Object> out) throws Exception {
        try(Connection con=DriverManager.getConnection("jdbc:sqlite::memory:")) {
            SQLiteDatabase db=new SQLiteDatabase(con);
            db.execSQL("CREATE TABLE r974_exact_real_receipt(target_issue TEXT,candidate_id TEXT,model_hash TEXT,certificate_hash TEXT,proof_hash TEXT,authorization_hash TEXT,trade_id INTEGER,action_hash TEXT)");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_TRADES+"(_id INTEGER,target_issue TEXT,authorization_id TEXT,settled INTEGER,actual_number INTEGER,hit INTEGER,pnl REAL,result TEXT,settled_at INTEGER,settle_time INTEGER,action TEXT,stat_scope TEXT,position INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER)");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+"(target_issue TEXT,authorization_hash TEXT,bundle_hash TEXT,contract_hash TEXT,record_hash TEXT,settlement_hash TEXT,commit_at INTEGER,game_code TEXT,pre_draw_frozen INTEGER,decision_action TEXT,position INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER)");
            db.execSQL("CREATE TABLE "+V51Repository.AUTH+"(target_issue TEXT,authorization_hash TEXT,bundle_hash TEXT,contract_hash TEXT)");
            db.execSQL("CREATE TABLE "+ResearchMainlineContributionAuditR922.TABLE+"(target_issue TEXT,candidate_id TEXT,rank1_hash TEXT,applied INTEGER)");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+"(target_issue TEXT,status TEXT,draw_hash TEXT,settlement_hash TEXT)");
            db.execSQL("CREATE TABLE draws(issue TEXT,dirty INTEGER,open_time INTEGER,first_seen_at INTEGER)");
            String old="R27:"+V51ChecksumEngine.sha256("older"),recent="R27:"+V51ChecksumEngine.sha256("newer");
            for(int i=1;i<=81;i++){
                String issue=String.format(java.util.Locale.ROOT,"20261206%04d",i);
                String policy=i==1?old:recent;
                String auth=V51ChecksumEngine.sha256("auth"+i),draw=V51ChecksumEngine.sha256("draw"+i),label=V51ChecksumEngine.sha256("label"+i);
                String real=V51ChecksumEngine.sha256("R36_REAL|"+i+"|"+draw+"|1|1");
                String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+"|"+label+"|"+real+"|COMPLETED");
                db.execSQL("INSERT INTO r974_exact_real_receipt VALUES(?,?,'m','c','p',?,?,'act')",new Object[]{issue,policy,auth,i});
                db.execSQL("INSERT INTO "+DbHelper.TABLE_TRADES+" VALUES(?,?,?,1,1,1,6.9,'WIN',140,140,'BET','REAL_TRADE',1,1,2,3)",new Object[]{i,issue,auth});
                db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" VALUES(?,?,'b','c','s',?,100,?,1,'BET',1,1,2,3)",new Object[]{issue,auth,label,V51Repository.GAME_CODE});
                db.execSQL("INSERT INTO "+V51Repository.AUTH+" VALUES(?,?,'b','c')",new Object[]{issue,auth});
                db.execSQL("INSERT INTO "+ResearchMainlineContributionAuditR922.TABLE+" VALUES(?,?,'act',1)",new Object[]{issue,policy});
                db.execSQL("INSERT INTO "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" VALUES(?,'COMPLETED',?,?)",new Object[]{issue,draw,terminal});
                db.execSQL("INSERT INTO draws VALUES(?,0,120,130)",new Object[]{issue});
            }
            for(int limit:new int[]{80,81}){
                java.util.List<Map<String,Object>> page=ResearchMainlineContributionAuditR922.exactRealAttributionR34(db,limit);
                long exact=page.stream().filter(r->old.equals(r.get("policy"))&&"SETTLED_EXACT".equals(r.get("state"))).count();
                out.put("olderPolicyExactInPage"+limit,exact);
            }
        }
    }

    public static Map<String,Object> run() throws Exception {
        Map<String,Object> out=new LinkedHashMap<>();
        try(Connection connection=DriverManager.getConnection("jdbc:sqlite::memory:")) {
            SQLiteDatabase db=new SQLiteDatabase(connection);
            BaselineShadowR34.schema(db);
            out.put("s0ReturnBeforeActualOpen",settle(db,"202612060325",110000,120000,140000));
            out.put("s0ActualOpenBeforeReturn",settle(db,"202612060326",130000,120000,140000));
            out.put("s0ReturnAfterFirstSeen",settle(db,"202612060327",145000,120000,140000));
        }
        String draw=V51ChecksumEngine.sha256("draw"), label=V51ChecksumEngine.sha256("label");
        String replay=V51ChecksumEngine.sha256("R36_REAL_REPLAY|7|WIN|1");
        String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+'|'+label+'|'+replay+"|COMPLETED");
        out.put("originalReplayHit1Accepted",ResearchMainlineContributionAuditR922.matchesTerminal(7,1,1,"WIN",label,draw,terminal));
        out.put("contradictoryReplayHit0Accepted",ResearchMainlineContributionAuditR922.matchesTerminal(7,1,0,"WIN",label,draw,terminal));
        attribution(out);
        return out;
    }
}
