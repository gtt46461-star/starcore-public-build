package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.PolicyIdentityR26;
import java.text.SimpleDateFormat;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ImportTimingR24Test {
    @Test public void utf8IdentityMatchesOriginalFormatterForHistoryAndPolicyBytes()throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        for(int i=0;i<1050;i++){
            String s=i==0?"":i==1?"中文\u0000\ud801\udc37":i==2?"\ud800":"R26_SETTLED|"
                    +TargetIssueResolver.fromSequenceOrdinalSU1(1000000L+i);
            StringBuilder old=new StringBuilder();
            for(byte x:digest.digest(s.getBytes(StandardCharsets.UTF_8)))old.append(String.format(Locale.ROOT,"%02x",x&255));
            assertEquals(old.toString(),PolicyIdentityR26.sha256(s));
            assertEquals(old.toString(),TypedAtomMoleculeGraphR930.sha256(s));
        }
        assertThrows(NullPointerException.class,()->PolicyIdentityR26.sha256(null));
    }
    @Test public void calendarEvictsWithoutDriftAtLeapDayAndMidnight(){
        SimpleDateFormat format=new SimpleDateFormat("yyyyMMdd",Locale.US);
        format.setLenient(false);format.setTimeZone(TimeZone.getTimeZone("UTC"));
        long max=TargetIssueResolver.sequenceOrdinalSU1("210012311440");
        for(long i:new long[]{1,1440,1441,1440*59L,1440*59L+1,max-49,max}){
            for(int j=0;j<64;j++){
                long n=Math.max(1,i-j*1440L);
                String expected=format.format(new Date(1577836800000L+(n-1)*60000L))+String.format(Locale.US,"%04d",(n-1)%1440+1);
                String result=TargetIssueResolver.fromSequenceOrdinalSU1(n);
                assertEquals(expected,result);assertEquals(n,TargetIssueResolver.sequenceOrdinalSU1(result));
            }
        }
        assertThrows(IllegalArgumentException.class,()->TargetIssueResolver.fromSequenceOrdinalSU1(max+1));
        assertThrows(IllegalArgumentException.class,()->TargetIssueResolver.fromSequenceOrdinalSU1(0));
    }
    @Test public void onlyPreSqlAndExplicitlyRolledBackResourceFailuresAreYields(){
        for(DatabaseCoordinator.CommitOutcome outcome:DatabaseCoordinator.CommitOutcome.values())
            for(String category:new String[]{"TEMP_TIMEOUT","RESOURCE_QUEUE","INTEGRITY","UNKNOWN"})
                for(String phase:new String[]{"BEFORE_SQL","ADMISSION","BODY","COMMIT","AFTER_UNLOCK"}){
                    boolean expect=outcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK&&
                            (phase.equals("BEFORE_SQL")||phase.equals("ADMISSION"))&&
                            (category.equals("TEMP_TIMEOUT")||category.equals("RESOURCE_QUEUE"));
                    assertEquals(expect,ModernSeedFactoryCP12.retryableTurnR24(new DatabaseCoordinator.WriteRejectedR31(
                            category,"R24_TRAIN_CATALOG_TURN",phase,outcome,new IllegalStateException("R24_TEST"))));
                }
    }
}
