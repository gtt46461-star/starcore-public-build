package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.research.slowstage.ShadowDatabaseR35;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;
import org.json.*;

/** The primary file is immutable. The research ledger has its own read
 * interval, owner and change counter. Never wait for an idle research loop
 * or grant credit to a label which arrived after the primary watermark. */
final class ShadowReportR35 {
    static final String KEY="researchCalendarR35",MEMBER="shadow-ledger-calendar-r35.json";
    private static final String FORMAT="R35_SHADOW_REVIEW_1",G=StageClock.PROTOCOL;
    private static final int LIMIT=120;
    private ShadowReportR35(){}
    static void check(ReportNativeCP4.Control control)throws InterruptedIOException{
        if(!control.shouldContinue()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("REPORT_RESEARCH_CANCELLED");
    }
    static void need(boolean ok,String what)throws IOException{
        if(!ok)throw new IOException("REPORT_RESEARCH_"+what);
    }
    static JSONObject capture(Context app,SQLiteDatabase main,RuntimeObservationScopeR341 scope,
                              ReportNativeCP4.Control control)throws Exception{
        need(main.isReadOnly()&&scope.identified()&&scope.scopeKind==RuntimeObservationScopeR341.Kind.SQL_SNAPSHOT
                &&scope.databaseIdentity.equals(RuntimeObservationScopeR341.databaseIdentity(main)),"OWNER");
        return observe(ShadowDatabaseR35.reportFile(app,scope.databaseIdentity),main,scope.databaseIdentity,
                scope.sqlWatermark,scope.sampleWallAt,control);
    }
    private static long scalar(SQLiteDatabase db,String sql,String... args)throws IOException{
        try(Cursor c=db.rawQuery(sql,args)){
            need(c.moveToFirst()&&!c.isNull(0),"MISSING_COUNTER");
            return c.getLong(0);
        }
    }
    private static String token(String s){return RuntimeScenarioRecorderR341.redact(s);}
    private static JSONObject header(String owner,String hash,long at)throws JSONException{
        return new JSONObject().put("format",FORMAT).put("database",owner).put("snapshot",hash)
                .put("protocol",G).put("mode",StageClock.MODE).put("canGrant",false)
                .put("primarySample",at).put("basis","SEPARATE_READ_INTERVAL_MATCHED_TO_PRIMARY_SNAPSHOT");
    }
    private static JSONObject unavailable(JSONObject h,String state)throws Exception{
        h.put("state",state);
        return h.put("summary",ShadowTotalsR35.recount(h));
    }
    static JSONObject observe(File path,SQLiteDatabase main,String owner,String hash,long at,
                              ReportNativeCP4.Control control)throws Exception{
        check(control);
        need(owner.equals(RuntimeObservationScopeR341.databaseIdentity(main))&&hash.matches("[0-9a-f]{64}"),"SOURCE");
        var body=header(owner,hash,at);
        long opened=System.currentTimeMillis();
        body.put("shadowStart",opened);
        try{
            if(!path.getCanonicalFile().equals(path.getAbsoluteFile()))return unavailable(body,"UNTRUSTED_LEDGER_PATH");
            if(!path.exists())return unavailable(body,"NO_LEDGER");
            if(!path.isFile()||!path.canRead())return unavailable(body,"UNREADABLE_LEDGER");
            try(SQLiteDatabase db=ShadowDatabaseR35.readOnly(path,owner)){
                need(db.isReadOnly(),"WRITABLE");
                long version=scalar(db,"PRAGMA data_version");
                check(control);
                boolean quarantined=scalar(db,"SELECT EXISTS(SELECT 1 FROM s35_conflict WHERE game=?)",G)>0;
                long written=scalar(db,"SELECT coalesce(max(rowid),0) FROM s35_ack");
                long schema=scalar(db,"PRAGMA user_version");
                var issues=new TreeMap<String,JSONObject>();
                for(String table:new String[]{"s35_plan","s35_gap"}){
                    boolean plan=table.equals("s35_plan");
                    try(Cursor c=db.rawQuery("SELECT issue,due,"+(plan?"at":"detected,reason")+
                            " FROM "+table+" WHERE game=? ORDER BY issue DESC LIMIT 120",new String[]{G})){
                        while(c.moveToNext()){
                            String i=c.getString(0);
                            need(StageClock.due(i)==c.getLong(1),"CALENDAR");
                            var row=new JSONObject().put("issue",i).put("due",c.getLong(1))
                                    .put("state",plan?"PLANNED":"GAP").put("recorded",c.getLong(2));
                            if(!plan)row.put("reason",token(c.getString(3)));
                            need(issues.put(i,row)==null,"DUPLICATE");
                        }
                    }
                }
                var rows=new JSONArray();
                if(!issues.isEmpty()){
                    String cursor=issues.lastKey(),first=issues.firstKey();
                    List<JSONObject> ordered=new ArrayList<>();
                    for(int n=0;n<LIMIT&&cursor.compareTo(first)>=0;n++){
                        check(control);
                        var row=issues.get(cursor);
                        if(row==null)row=new JSONObject().put("issue",cursor).put("due",StageClock.due(cursor))
                                .put("state","UNRECORDED");
                        else if("PLANNED".equals(row.getString("state"))){
                            try{period(db,main,owner,row,at,control);}
                            catch(OperationCanceledException|InterruptedIOException cancelled){throw cancelled;}
                            catch(SQLiteException unavailable){check(control);row.put("error","SQL_READ");}
                            catch(IllegalStateException|IllegalArgumentException|IOException|JSONException bad){
                                row.put("error","INCONSISTENT_LEDGER_ROW");
                            }
                        }
                        ordered.add(row);
                        if(cursor.equals(first))break;
                        cursor=TargetIssueResolver.previous(cursor);
                    }
                    for(int j=ordered.size()-1;j>=0;j--)rows.put(ordered.get(j));
                }
                check(control);
                if(version!=scalar(db,"PRAGMA data_version")||written!=scalar(db,"SELECT coalesce(max(rowid),0) FROM s35_ack"))
                    return unavailable(body,"CHANGED_DURING_READ");
                long ended=System.currentTimeMillis();
                if(ended<opened)return unavailable(body,"CLOCK_CHANGED");
                body.put("state",rows.length()>0?"OBSERVED":"EMPTY_LEDGER").put("shadowEnd",ended)
                        .put("shadowDataVersion",version).put("ackWatermark",written).put("schema",schema)
                        .put("quarantined",quarantined).put("rows",rows);
                return body.put("summary",ShadowTotalsR35.recount(body));
            }
        }catch(OperationCanceledException|InterruptedIOException cancelled){throw cancelled;}
        catch(SQLiteException unavailable){check(control);return unavailable(header(owner,hash,at),"SQL_READ_ERROR");}
        catch(IllegalArgumentException|IllegalStateException|SecurityException|IOException malformed){
            check(control);return unavailable(header(owner,hash,at),"LEDGER_OR_SCOPE_UNVERIFIED");
        }
    }
    private static final String ACTION="SELECT s.lane,s.frame_id,s.version,s.state,s.pos,s.n1,s.n2,s.n3,s.depth,"+
            "f.at,f.prior_first,f.latest,f.feedback,f.published,s.at,a.digest,"+
            "CASE WHEN length(a.proof)<=131072 THEN a.proof END,s.real_allowed,s.mode "+
            "FROM s35_selected s JOIN s35_frame f USING(game,issue,lane) JOIN s35_action a USING(game,issue,lane) "+
            "WHERE s.game=? AND s.issue=?";
    private static void period(SQLiteDatabase db,SQLiteDatabase main,String owner,JSONObject row,long now,
                               ReportNativeCP4.Control control)throws Exception{
        String i=row.getString("issue");String[] args={G,i};
        long due=row.getLong("due");
        Map<String,Long> durable=new HashMap<>();
        JSONObject acks=new JSONObject();
        try(Cursor c=db.rawQuery("SELECT event,status,committed,elapsed_ns FROM s35_ack WHERE game=? AND issue=? LIMIT 17",args)){
            while(c.moveToNext()){
                need(acks.length()<16&&c.getLong(3)>=0,"ACK_COUNT");
                String event=c.getString(0);
                acks.put(event,new JSONArray().put(c.getString(1)).put(c.getLong(2)).put(c.getLong(3)));
                if("DURABLE".equals(c.getString(1)))durable.put(event,c.getLong(2));
            }
        }
        row.put("acks",acks);
        try(Cursor c=db.rawQuery("SELECT stage,reason,at FROM s35_notice WHERE game=? AND issue=? ORDER BY at,stage LIMIT 1",args)){
            if(c.moveToFirst())row.put("firstNotice",token(c.getString(0))+"/"+token(c.getString(1))).put("noticeAt",c.getLong(2));
        }
        try(Cursor c=db.rawQuery("SELECT lane,state FROM s35_end WHERE game=? AND issue=?",args)){
            while(c.moveToNext())row.put("end"+c.getString(0),c.getString(1));
        }
        try(Cursor c=db.rawQuery("SELECT state FROM s35_trial_wait WHERE game=? AND issue=?",args)){
            if(c.moveToFirst())row.put("queue",c.getInt(0));
        }
        check(control);
        try(Cursor c=db.rawQuery(ACTION,args)){
            if(!c.moveToFirst())return;
            String lane=c.getString(0);
            int d=c.getInt(8);
            boolean early=lane.equals("EARLY")&&d>=24;
            long cut=StageClock.cutoff(i,StageClock.Lane.valueOf(lane));
            long deadline=StageClock.deadline(i,StageClock.Lane.valueOf(lane));
            String ticket="PASS".equals(c.getString(3))?"PASS":c.getInt(4)+"-"+c.getInt(5)+"-"+c.getInt(6)+"-"+c.getInt(7);
            need(c.getInt(17)==0&&StageClock.MODE.equals(c.getString(18))&&!c.isNull(16)
                    &&StatsR27.sha256(c.getBlob(16)).equals(c.getString(15))&&d>=12&&d<=5000
                    &&c.getLong(10)<=c.getLong(11)&&c.getLong(11)<=c.getLong(9)&&c.getLong(9)<=cut
                    &&c.getLong(12)<=c.getLong(13)&&c.getLong(13)<=c.getLong(9),"ACTION");
            row.put("lane",lane).put("frame",c.getString(1)).put("model",c.getString(2)).put("ticket",ticket)
                    .put("depth",d).put("inputWatermark",c.getLong(11)).put("feedbackWatermark",c.getLong(12))
                    .put("published",c.getLong(13)).put("actionHash",c.getString(15)).put("early",early);
            Long plan=durable.get("PLAN"),frame=durable.get("FRAME_"+lane),end=durable.get("END_"+lane);
            if(plan==null||frame==null||end==null){row.put("observation","PENDING_OR_LATE_RETURN");return;}
            need(plan<=due-56000&&frame>=c.getLong(9)&&frame<=cut&&end>=c.getLong(14)
                    &&end>=frame&&end<=deadline&&!c.moveToNext(),"RETURN");
            row.put("confirmed",true).put("frozenMs",frame-(due-60000)).put("elapsedMs",end-(due-60000));
        }
        check(control);
        int[] truth=match(db,main,owner,row,args,durable,now);
        check(control);
        TrialReportR35.inspect(db,row,truth);
    }
    private static final String TRUTH="SELECT r.at,r.first_visible,r.result,s.revision,s.draw_hash,s.settled,s.owner,"+
            "l.at,l.prior,l.version,m.digest,m.trained_through,v.frame,v.action_hash,v.frozen_version,v.revision,"+
            "v.cross_entropy,v.brier,v.probability,v.actual,v.hit,v.proof,"+
            "CASE WHEN length(l.checkpoint)<=4096 THEN l.checkpoint END,l.lane,m.abi "+
            "FROM s35_receipt r JOIN s35_source s USING(game,issue) LEFT JOIN s35_learn l USING(game,issue) "+
            "LEFT JOIN s35_score v USING(game,issue) LEFT JOIN s35_model m USING(game,issue) "+
            "WHERE r.game=? AND r.issue=?";
    private static int[] match(SQLiteDatabase db,SQLiteDatabase main,String owner,JSONObject row,
                               String[] args,Map<String,Long> stamps,long now)throws Exception{
        try(Cursor c=db.rawQuery(TRUTH,args)){
            if(!c.moveToFirst())return null;
            long received=c.getLong(0),first=c.getLong(1),settled=c.getLong(5);
            String result=StageClock.expanded(c.getString(2)),revision=c.getString(3),draw=c.getString(4);
            String issue=row.getString("issue"),lane=row.getString("lane"),ticket=row.getString("ticket");
            row.put("revision",revision).put("drawHash",draw).put("received",received)
                    .put("firstVisible",first).put("settled",settled);
            need(owner.equals(c.getString(6))&&first<=settled&&settled<=received
                    &&stamps.get("END_"+lane)<first,"LABEL_CLOCK");
            if(!stamps.containsKey("RECEIPT")){row.put("link","NO_RECEIPT_RETURN");return null;}
            need(stamps.get("RECEIPT")>=received,"RECEIPT_RETURN");
            row.put("receipt",true);
            SettlementReceiptR35 authority;
            try{authority=SettlementReceiptR35.read(main,issue,now);}
            catch(IllegalStateException missing){
                row.put("link","PRIMARY_UNVERIFIED");return null;
            }
            if(authority==null){row.put("link","NO_PRIMARY_AT_SNAPSHOT");return null;}
            if(!revision.equals(authority.revision)||!draw.equals(authority.truth.hash)
                    ||!result.equals(authority.truth.result())||authority.first!=first||authority.body>settled){
                row.put("link","REVISION_CONFLICT");return null;
            }
            row.put("linked",true).put("link","MATCHED_PRIMARY");
            int[] y=new int[10];String[] labels=result.split("-");
            for(int i=0;i<10;i++)y[i]=Integer.parseInt(labels[i])-1;
            int value=0,hit=-1;
            if(!"PASS".equals(ticket)){
                String[] pick=ticket.split("-");value=y[Integer.parseInt(pick[0])-1]+1;hit=0;
                for(int n=1;n<=3;n++)if(value==Integer.parseInt(pick[n]))hit=1;
                row.put("hit",hit);
            }
            if(c.isNull(7))return null;
            row.put("learningWritten",true);
            Long returned=stamps.get("LEARN");
            if(returned==null)return null;
            need(returned>=c.getLong(7)&&c.getLong(7)>=received&&lane.equals(c.getString(23))
                    &&ShadowFrameR35.ABI.equals(c.getString(24))&&row.getString("frame").equals(c.getString(12))
                    &&row.getString("actionHash").equals(c.getString(13))&&row.getString("model").equals(c.getString(14))
                    &&revision.equals(c.getString(15))&&c.getInt(19)==value&&c.getInt(20)==hit&&!c.isNull(22)
                    &&StatsR27.sha256(c.getBlob(22)).equals(c.getString(10)),"ASSESSMENT");
            String proof=StatsR27.sha256("R35_PREQUENTIAL_V1|"+G+'|'+issue+'|'+lane+'|'+c.getString(12)+'|'
                    +c.getString(14)+'|'+c.getString(13)+'|'+ticket+'|'+result+'|'+revision+'|'+draw+'|'
                    +first+'|'+settled+'|'+received+'|'+c.getString(16)+'|'+c.getString(17)+'|'+c.getString(18)+'|'+value+'|'+hit);
            need(proof.equals(c.getString(21)),"SCORE_DIGEST");
            // Reuse the original range checks for a PASS, a loss or a hit.
            var score=new StageClock.Evaluation(c.getString(13),Double.parseDouble(c.getString(16)),
                    Double.parseDouble(c.getString(17)),Double.parseDouble(c.getString(18)),value,hit,proof);
            String prior=c.getString(8),before=ShadowFrameR35.SEED_HASH;
            if(!"seed".equals(prior))try(Cursor previous=db.rawQuery("SELECT m.digest FROM s35_learn l "+
                    "JOIN s35_model m USING(game,issue) JOIN s35_ack a USING(game,issue) "+
                    "WHERE l.game=? AND l.version=? AND a.event='LEARN' AND a.status='DURABLE' AND a.committed<=?",
                    new String[]{G,prior,Long.toString(c.getLong(7))})){
                need(previous.moveToFirst(),"MODEL_PARENT");before=previous.getString(0);
            }
            need(c.getString(9).equals(StatsR27.sha256(ShadowFrameR35.ABI+'|'+prior+'|'+before+'|'+proof
                    +'|'+c.getString(11)+'|'+c.getString(10))),"MODEL_DIGEST");
            row.put("scoreProof",proof).put("crossEntropy",score.crossEntropy).put("brier",score.brier)
                    .put("predictedMass",score.mass).put("prior",prior).put("publishedModel",c.getString(9))
                    .put("through",c.getString(11)).put("learned",true).put("learnMs",returned-first);
            return y;
        }
    }
    static JSONObject reopen(File job,JSONObject reference,String snapshot,String owner,
                             ReportNativeCP4.Control control)throws Exception{
        check(control);
        String digest=reference.getString("sha256");
        need(MEMBER.equals(reference.getString("member"))&&digest.matches("[a-f0-9]{64}"),"MEMBER");
        File path=ReportArchiveVerifierCP12.inside(job,ReportAttachmentClosureCP12.fixedPath(digest));
        long size=path.length();
        need(path.isFile()&&size>0&&size<=1048576&&size==reference.getLong("bytes"),"LENGTH");
        byte[] raw=new byte[(int)size];
        try(var input=new BufferedInputStream(new FileInputStream(path))){
            for(int n=0;n<raw.length;){
                check(control);
                int k=input.read(raw,n,Math.min(32768,raw.length-n));
                need(k>0,"TRUNCATED");n+=k;
            }
            need(input.read()==-1,"TRAILING");
        }
        need(StatsR27.sha256(raw).equals(digest),"DIGEST");
        JSONObject doc=new JSONObject(new String(raw,java.nio.charset.StandardCharsets.UTF_8));
        JSONObject totals=verify(doc,snapshot,owner);
        need(snapshot.equals(reference.getString("snapshot"))&&owner.equals(reference.getString("database"))
                &&JsonR27.parse(totals.toString()).equals(JsonR27.parse(reference.getJSONObject("summary").toString())),
                "PROJECTION");
        return totals;
    }
    static JSONObject verify(JSONObject doc,String snapshot,String owner)throws Exception{
        need(FORMAT.equals(doc.getString("format"))&&G.equals(doc.getString("protocol"))
                &&snapshot.equals(doc.getString("snapshot"))&&owner.equals(doc.getString("database"))
                &&StageClock.MODE.equals(doc.getString("mode"))&&!doc.getBoolean("canGrant"),"SCOPE");
        JSONObject totals=ShadowTotalsR35.recount(doc);
        need(JsonR27.parse(totals.toString()).equals(JsonR27.parse(doc.getJSONObject("summary").toString())),"TOTALS");
        return totals;
    }
}
