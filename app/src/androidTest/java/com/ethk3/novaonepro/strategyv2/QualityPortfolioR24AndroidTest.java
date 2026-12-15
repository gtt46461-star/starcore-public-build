package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PairedCalendarR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.FIRST;
import static com.ethk3.novaonepro.strategyv2.LateSegmentR24AndroidTest.end;
import static com.ethk3.novaonepro.strategyv2.QualityPortfolioR24.*;
import static com.ethk3.novaonepro.strategyv2.MetricEvaluatorR29.map;

@RunWith(AndroidJUnit4.class)
public class QualityPortfolioR24AndroidTest {
    static Map<String,Object> metric(Map<String,Object> portfolio,String key){
        var data=new TreeMap<String,Object>();
        data.put(KEY,portfolio);
        var in=new ReportR27.R30Input(Collections.emptyMap(),Collections.emptyMap(),data,Collections.emptyList());
        for(var r:in.metricResults)if(key.equals(r.get("metricId")))return r;
        throw new AssertionError(key);
    }
    static Map<String,Object> reason(Map<String,Object> r,String id,String expected){
        assertEquals(r.toString(),"MEASURED",r.get("state"));
        assertTrue(r.toString(),consistent(r));
        assertEquals(0,r.get("verifiedCertificates"));
        var member=map(map(r.get("observations")).get(id));
        assertEquals(expected,member.get("reason"));
        var q=metric(r,"Q07");
        assertEquals(q.toString(),"INSUFFICIENT",q.get("qualityDecision"));
        assertEquals(0L,q.get("value"));assertEquals(false,q.get("canGrant"));
        return member;
    }
    @Test public void staleOrUnbackedActiveIsNotCountedAndNoWriterRunsDuringMeasurement()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var h=historical(db);
            for(var ddl:CertificateRevocationR30.DDL)db.execSQL(ddl);
            add(db,h,0,-1,Kind.GOOD);close(db,0);
            long at=end(0)+100;
            assertEquals("FIXED_READ_CLOCK_REQUIRED",capture(db,at,false,null).get("state"));
            reason(read(db,at,null),h.id,"UNASSESSED");
            db.execSQL("INSERT INTO r27_certificate VALUES(?,'ACTIVE','{}',?,?,?,?)",
                    new Object[]{h.id,StatsR27.sha256("fabricated"),at-10,at+70000,CertificateGateR27.GATE_VERSION});
            reason(read(db,at-20,null),h.id,"ISSUANCE_CONFLICT");
            reason(read(db,at+70000,null),h.id,"EXPIRED");
            reason(read(db,at+60000,null),h.id,"STALE_TARGET");
            reason(read(db,at,null),h.id,"QUALITY_OR_ORIGINALS");
            db.execSQL("INSERT INTO r30_revoked_policy VALUES('R27',?,'issue','CONTROL',?)",new Object[]{h.id,at});
            db.execSQL("PRAGMA query_only=ON");long before=number(db,"SELECT total_changes()",null);
            var result=capture(db,at,true,null);reason(result,h.id,"REVOKED");
            assertEquals(1L,result.get("storedActive"));assertEquals(1L,result.get("revokedPolicies"));
            assertEquals(before,number(db,"SELECT total_changes()",null));
            result.put("verifiedCertificates",1L);result.remove("proof");result.put("proof",FreezeReturnR24.hash(result));
            assertFalse(consistent(result));assertEquals("DATA_CONFLICT",metric(result,"Q07").get("status"));
        }
    }
    @Test public void readOriginalPaidSuffixAndRejectMissingOrChangedOrdinal()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var h=historical(db);
            for(var ddl:CertificateRevocationR30.DDL)db.execSQL(ddl);
            for(int i=0;i<250;i++)add(db,h,i,-1,Kind.GOOD);
            close(db,249);PairedBoundariesR24AndroidTest.through(db,h,249);
            var members=Collections.singletonList(new PortfolioActionsR24.Member(h.id,h.first,h.spec));
            var actions=PortfolioActionsR24.read(db,members,FIRST+249,null);
            assertEquals(1,actions.get("distinctNonemptyBehaviors"));
            assertEquals(250,actions.get("periods"));
            var r=read(db,end(249)+1000,null);
            var q=map(reason(r,h.id,"UNASSESSED").get("quality"));
            var checks=map(q.get("checks"));
            assertEquals("PASS",map(checks.get("Q01")).get("state"));
            assertEquals(125L,map(map(checks.get("Q01")).get("values")).get("hits"));
            assertNotEquals("PASS",map(checks.get("Q06")).get("state"));
            for(String k:CHECKS){
                var summary=metric(r,k);
                var row=(List<?>)map(map(summary.get("observations")).get("experiments")).get(h.id);
                assertEquals(k,map(checks.get(k)).get("state"),row.get(0));
                assertEquals(q.get("decisionHash"),row.get(2));
            }
            for(String sql:new String[]{"UPDATE r27_live_frozen SET hit=1-hit","DELETE FROM r27_live_frozen"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql+" WHERE policy_hash=? AND target_ordinal=?",new Object[]{h.id,FIRST+135});
                    try{PortfolioActionsR24.read(db,members,FIRST+249,null);fail(sql);}
                    catch(IllegalArgumentException expected){assertTrue(expected.getMessage().startsWith("R24_PORTFOLIO_"));}
                }finally{db.endTransaction();}
            }
            System.out.println("R24_Q07_FIXED_ACTIONS "+JsonR27.write(actions));
        }
    }
}
