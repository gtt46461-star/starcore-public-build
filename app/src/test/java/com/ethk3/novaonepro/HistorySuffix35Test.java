package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Compare the admission count with the original canonical verifier across calendar and fault boundaries. */
public final class HistorySuffix35Test {
    private static final String BASE="202803010013";

    static List<Models.Draw> history(String base,int depth){
        List<Models.Draw> result=new ArrayList<>();
        for(int n=0;n<depth;n++){
            Models.Draw d=new Models.Draw();
            d.issue=base;
            for(int k=0;k<10;k++)d.numbers[k]=(n+k)%10+1;
            d.openTime=1700000000000L-60000L*n;
            d.fetchTime=d.openTime+100;
            result.add(d);
            base=TargetIssueResolver.previous(base);
        }
        Collections.reverse(result);
        return result;
    }
    private static int canonical(List<Models.Draw> rows,String base){
        if(!TargetIssueResolver.isValid(base))return 0;
        List<Models.Draw> clean=new ArrayList<>();
        if(rows!=null)for(Models.Draw d:rows){
            if(d!=null&&d.dirty==0&&d.isValid()&&TargetIssueResolver.isValid(d.issue)
                    &&!TargetIssueResolver.isAfter(d.issue,base))clean.add(d);
        }
        HistoryIntegrityVerifierR815.Result proof=HistoryIntegrityVerifierR815.verifyAscending(clean);
        return base.equals(proof.maxIssue)&&!proof.hasHardConflict()?proof.contiguousSuffix:0;
    }
    private static void check(List<Models.Draw> rows,String base){
        int expected=canonical(rows,base);
        int depth=R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,base);
        assertEquals(expected,depth);
        assertEquals(expected>=24,R36AnalysisHistoryPolicyR364.usable(depth));
    }
    @Test public void leapDayAndBoundaryKeepSeparateShadowAndLiveCounts(){
        for(String base:Arrays.asList(BASE,"202601010001","202612251440")){
            for(int n:new int[]{0,1,11,12,13,23,24,25,48,240}){
                List<Models.Draw> rows=history(base,n);
                assertEquals(n,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,base));
                check(Collections.unmodifiableList(rows),base);
                if(n>0){
                    rows.get(0).dirty=1;
                    check(rows,base);
                    rows.get(n-1).issue="202602290123";
                    check(rows,base);
                }
            }
        }
        check(null,BASE);
        check(history(BASE,25),null);
    }
    @Test public void conflictingParentOutsideTheRecentSuffixStillBlocksAdmission(){
        List<Models.Draw> rows=history(BASE,240);
        rows.remove(5);
        assertEquals(234,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,BASE));
        Models.Draw copy=rows.get(0).copy();
        copy.fetchTime++;
        rows.add(0,copy);
        assertEquals(234,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,BASE));
        int k=copy.numbers[0];copy.numbers[0]=copy.numbers[1];copy.numbers[1]=k;
        assertEquals(0,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,BASE));
        Collections.reverse(rows);
        check(rows,BASE);
        assertEquals(0,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(rows,BASE));
    }
    @Test public void holesFutureRowsAndOutOfOrderReplaysMatchCanonicalDecision(){
        Random random=new Random(0x3524);
        List<Models.Draw> original=history("202803010015",82);
        for(int step=0;step<240;step++){
            List<Models.Draw> changed=new ArrayList<>();
            for(Models.Draw d:original)changed.add(d.copy());
            for(int j=0;j<1+step%9;j++){
                int i=random.nextInt(changed.size());
                Models.Draw d=changed.get(i);
                if(d==null)continue;
                switch(random.nextInt(8)){
                    case 0: changed.remove(i);break;
                    case 1: d.dirty=1;break;
                    case 2: changed.add(random.nextInt(changed.size()),d.copy());break;
                    case 3: d.numbers[0]=d.numbers[1];break;
                    case 4: d.issue="202803011441";break;
                    case 5: changed.set(i,null);break;
                    case 6: d.numbers=null;break;
                    default: Collections.swap(changed,i,random.nextInt(changed.size()));
                }
            }
            check(changed,BASE);
        }
    }
}
