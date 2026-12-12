package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.r952.TrainingInfrastructurePolicyR343;
import com.ethk3.novaonepro.DatabaseCoordinator.*;
public class ReceiptPageR24Test {
    @Test public void pageIdentity(){
        CommitIdentityR31 id=new CommitIdentityR31("key","payload","task","epoch",7,"input",4,"version");
        for(int i=-1;i<8;i++){
            assertEquals(i<0,DatabaseCoordinator.matchesPageR24(id,"op",i==0?"other":"op",i==1?"x":"task",
                i==2?"x":"epoch",i==3?8:7,i==4?"x":"input",i==5?6:4,i==6?"x":"version",i==7?"x":"payload"));
        }
    }
    static class Cause extends IllegalStateException implements com.ethk3.novaonepro.strategyv2.FailureDispositionR31.ClassifiedFailure {
        final String category,outcome;
        Cause(String category,String outcome,Throwable cause){super(cause);this.category=category;this.outcome=outcome;}
        public String failureCategory(){return category;}
        public String operation(){return "test";}
        public String phase(){return "BODY";}
        public String commitOutcomeName(){return outcome;}
    }
    @Test public void nested40(){
        int cases=0;
        String[] outputs={"NOT_SUBMITTED","ROLLED_BACK","COMMITTED","COMMITTED_DIAGNOSTIC_FAILED","UNKNOWN"};
        for(String outer:outputs)for(String inner:new String[]{"NONE","BUG","INTEGRITY","NOT_SUBMITTED","ROLLED_BACK","COMMITTED","COMMITTED_DIAGNOSTIC_FAILED","UNKNOWN"}){
            boolean hard=inner.equals("BUG")||inner.equals("INTEGRITY");
            Throwable root=inner.equals("NONE")?null:new Cause(hard?inner:"DEPENDENCY",hard?"ROLLED_BACK":inner,null);
            Cause failure=new Cause("DEPENDENCY",outer,root);
            boolean uncertain=outer.equals("UNKNOWN")||inner.equals("UNKNOWN")||
                    (!inner.equals("NONE")&&inner.startsWith("COMMITTED")!=outer.startsWith("COMMITTED"));
            assertEquals(outer+"|"+inner,hard?"":uncertain?"INFRA_COMMIT_RESOLUTION_REQUIRED":
                    outer.startsWith("COMMITTED")?"INFRA_COMMITTED_ACK_RECOVERY":"INFRA_DEPENDENCY",TrainingInfrastructurePolicyR343.reason(failure));
            cases++;
        }
        assertEquals(40,cases);
    }
}
