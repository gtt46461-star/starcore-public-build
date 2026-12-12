package com.ethk3.novaonepro;
import java.util.*;
class Claims {
 static Map<String,String> out=new TreeMap<>();
 static DatabaseCoordinator.TransactionResult<Object> failure(String kind,String op,String phase,String outcome) {
  return DatabaseCoordinator.TransactionResult.fail(null,"WRITE_COORDINATION_FAILED","a",0,
    new DatabaseCoordinator.WriteRejectedR31(kind,op,phase,DatabaseCoordinator.CommitOutcome.valueOf(outcome),
      new IllegalStateException("CP3_DB_BUSY_DEADLINE")));
 }
 public static void main(String[] args){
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
  out.forEach((k,v)->System.out.println(k+" "+v));
 }
}
