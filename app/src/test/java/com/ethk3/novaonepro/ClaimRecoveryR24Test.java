package com.ethk3.novaonepro;
import java.util.*;
public class ClaimRecoveryR24Test {
 static Map<String,String> out=new TreeMap<>();
 static DatabaseCoordinator.TransactionResult<Object> failure(String kind,String op,String phase,String outcome) {
  return DatabaseCoordinator.TransactionResult.fail(null,"WRITE_COORDINATION_FAILED","a",0,
    new DatabaseCoordinator.WriteRejectedR31(kind,op,phase,DatabaseCoordinator.CommitOutcome.valueOf(outcome),
      new IllegalStateException("CP3_DB_BUSY_DEADLINE")));
 }
 @org.junit.Test public void recovery17(){
  for(String scenario:"clean missing unknown committed diagnostic foreign integrity wrongPhase retry spent closing clock stale live drawn frozen wait".split(" ")){
   String mode=scenario.equals("unknown")?"UNKNOWN":scenario.equals("committed")?"COMMITTED":scenario.equals("diagnostic")?"COMMITTED_DIAGNOSTIC_FAILED":"ROLLED_BACK";
   DatabaseCoordinator.TransactionResult<?> a=failure(scenario.equals("integrity")?"INTEGRITY":"TEMP_TIMEOUT",
       scenario.equals("foreign")?"OTHER":"R366_ANALYSIS_CLAIM",scenario.equals("wrongPhase")?"COMMIT":"WAIT",mode);
   if(scenario.equals("missing"))a=DatabaseCoordinator.TransactionResult.fail(null,"TEMP_TIMEOUT","a",0);
   R36AnalysisLeasePolicyR365.Decision d=R36AnalysisLeasePolicyR365.decide(scenario.equals("live")?"RUNNING":"REQUESTED",
       5,"q",scenario.equals("stale")?4:5,"q","owner","other",2000,scenario.equals("wait")?2000:0,1000,
       scenario.equals("drawn"),scenario.equals("frozen"));
   out.put(scenario,ClaimRecoveryR24.plan(a,d,!scenario.equals("clock"),1000,1000,
       scenario.equals("spent")?6100:8000,scenario.equals("closing")?5999:8000,100,scenario.equals("retry")?1:0).name());
  }
  org.junit.Assert.assertEquals("RETRY_ORIGINAL_ONCE",out.get("clean"));
  org.junit.Assert.assertEquals("END_BUDGET",out.get("clock"));
  org.junit.Assert.assertEquals("END_BUDGET",out.get("closing"));
  org.junit.Assert.assertEquals("HOLD_RECONCILE",out.get("committed"));
  org.junit.Assert.assertEquals("HOLD_RECONCILE",out.get("diagnostic"));
  org.junit.Assert.assertEquals("STOP_DRAWN",out.get("drawn"));
  org.junit.Assert.assertEquals("HOLD_RECONCILE",out.get("foreign"));
  org.junit.Assert.assertEquals("READ_EXISTING",out.get("frozen"));
  org.junit.Assert.assertEquals("REJECT_FAILURE",out.get("integrity"));
  org.junit.Assert.assertEquals("WAIT_OWNER",out.get("live"));
  org.junit.Assert.assertEquals("HOLD_RECONCILE",out.get("missing"));
  org.junit.Assert.assertEquals("END_BUDGET",out.get("retry"));
  org.junit.Assert.assertEquals("END_BUDGET",out.get("spent"));
  org.junit.Assert.assertEquals("STOP_STALE",out.get("stale"));
  org.junit.Assert.assertEquals("HOLD_RECONCILE",out.get("unknown"));
  org.junit.Assert.assertEquals("WAIT_OWNER",out.get("wait"));
  org.junit.Assert.assertEquals("REJECT_FAILURE",out.get("wrongPhase"));

 }
 @org.junit.Test public void deadlines(){
  org.junit.Assert.assertTrue(ClaimRecoveryR24.permitted(5000,5000));
  org.junit.Assert.assertFalse(ClaimRecoveryR24.permitted(5001,5000));
  org.junit.Assert.assertFalse(ClaimRecoveryR24.permitted(5000,4999));
  org.junit.Assert.assertTrue(ClaimRecoveryR24.timely(6000,5100,61000,60100,0));
  org.junit.Assert.assertFalse(ClaimRecoveryR24.timely(6001,5100,61000,60100,0));
  org.junit.Assert.assertFalse(ClaimRecoveryR24.timely(6000,5101,61000,60100,0));
  org.junit.Assert.assertFalse(ClaimRecoveryR24.timely(6000,5100,61000,60100,1));
 }
 @org.junit.Test public void ledger(){
   Models.RuntimeStats stats=new Models.RuntimeStats(); stats.ledgerRead=true;
   stats.openTrades=3;stats.recalc();
   org.junit.Assert.assertTrue(UiFormatter.statsLine2(stats).contains("暂无样本"));
   stats.betCount=2;stats.hitCount=1;stats.recentDraws=5;stats.recentReal=1;stats.recalc();
   org.junit.Assert.assertEquals(.5,stats.hitRate,0);org.junit.Assert.assertEquals(.2,stats.freq100,0);
 }
}
