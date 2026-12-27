package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageContrastR24.*;

public final class LineageStrata35Test {
    private static Map<String,Object> compare(String fault){
        var m=new LinkedHashMap<String,Object>();
        var risk=new LineageRiskR35();var byTime=new LineageRiskR35.Pair();
        var total=new LineageContrastR24();
        for(int t=0;t<720;t++){
            int hit=t%10<9?1:0;
            double q=t/10%2==0?.89:.91;
            if(fault.equals("flat"))q=.90;
            if(fault.equals("unsupported")&&t%10==9)q=.1*(t/10%7)+.05;
            if(fault.equals("uncalibrated"))q=t/10%2==0?.51:.49;
            var a=new Arm(hit,100,q);
            var b=new Arm(fault.equals("reversal")&&t>=540?HIT:(t%10==9?HIT:MISS),110,.3);
            Object child=fault.equals("missing")&&t==252?"NO_FREEZE":a;
            Object other=fault.equals("broken")&&t==381?"NO_FRAME":b;
            risk.add(child);byTime.add(child,other);
            if(child==a&&other==b)total.add(a,b);
        }
        m.put("raw",total.evaluate(1,10).get("state"));
        boolean stable=byTime.assess(m);
        m.put("risk",risk.assess(m,stable,!fault.equals("legacy")));
        return m;
    }
    @Test public void frozenMassSupportAndNonConstantEvidenceAreMandatory(){
        var good=compare("good");
        assertEquals("PAIRED_ADVANTAGE",good.get("raw"));assertEquals(true,good.get("risk"));
        for(String reason:Arrays.asList("flat","unsupported","uncalibrated","legacy")){
            var result=compare(reason);
            assertEquals(reason,"PAIRED_ADVANTAGE",result.get("raw"));
            assertEquals(reason,false,result.get("risk"));
        }
    }
    @Test public void lastCalendarReversalCannotBeMaskedByOtherBlocks(){
        var reversal=compare("reversal");
        assertEquals("PAIRED_ADVANTAGE",reversal.get("raw"));
        assertEquals(false,reversal.get("risk"));
        assertEquals(false,reversal.get("periodsStable"));
        for(String reason:Arrays.asList("missing","broken")){
            var m=compare(reason);assertEquals("INCOMPLETE",m.get("raw"));assertEquals(false,m.get("risk"));
        }
    }
}
