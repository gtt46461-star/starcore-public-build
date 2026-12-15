package com.ethk3.novaonepro;

import org.junit.Test;

import com.ethk3.novaonepro.ResearchMainlineContributionAuditR922.Contribution;
import static org.junit.Assert.*;

public final class ContributionIdentityR24Test {
    private static String test(Contribution row,String target,String candidate,String evidence,String rank){
        return ResearchMainlineContributionAuditR922.identityProblemR24(row,target,candidate,evidence,rank);
    }

    @Test public void noMismatchCanBecomeAClockFailureOrAnAdmission(){
        String target="202611240004",candidate="controlled-algorithm",
                evidence=V51ChecksumEngine.sha256("controlled-evidence"),
                action=V51ChecksumEngine.sha256("controlled-action");
        assertEquals("MISSING",test(null,target,candidate,evidence,action));
        String[] problems={"NOT_APPLIED","INELIGIBLE","TARGET","CANDIDATE","EVIDENCE","RANK_ONE"};
        int passed=0;
        for(int mask=0;mask<64;mask++){
            Contribution c=new Contribution(target,"SYNTHETIC_ONLY",candidate,"test","control",
                    (mask&1)==0,0,0,0,0,0,0,0,0,0,0,evidence,action,(mask&2)==0,1);
            String reason=test(c,(mask&4)==0?target:"202611240005",(mask&8)==0?candidate:"other",
                    (mask&16)==0?evidence:action,(mask&32)==0?action:evidence);
            if(mask==0){
                assertNull(reason);
                assertEquals("RANK_ONE",test(c,target,candidate,evidence,null));
            }else assertEquals(problems[Integer.numberOfTrailingZeros(mask)],reason);
            if(reason==null)passed++;
        }
        assertEquals(1,passed);
    }
}
