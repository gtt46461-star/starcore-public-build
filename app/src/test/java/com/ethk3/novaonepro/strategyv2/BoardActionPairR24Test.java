package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardActionPairR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

@SuppressWarnings("unchecked")
public final class BoardActionPairR24Test {
    private static Window sample(int wins,int uplift){
        var w=new Window();
        for(int i=0;i<100;i++)w.add(true,true,i>=wins&&i<wins+uplift,i<wins?1:0,i<wins+uplift?1:0);
        return w;
    }
    @Test public void bothWindowsMustGainWithNoAdditionalMaterialSwing(){
        var a=sample(30,6);var b=sample(31,6);
        assertTrue(retain(a,b));
        assertFalse(retain(a,sample(31,0)));
        var gap=sample(31,6);gap.missing=1;
        assertTrue(retain(a,gap));
        gap.unmatched=1;
        assertFalse(retain(a,Window.read(gap.values())));
        gap.unmatched=2;
        assertThrows(RuntimeException.class,()->Window.read(gap.values()));
        assertFalse(retain(a,sample(31,12)));
        assertFalse(retain(sample(31,0),b));
        assertTrue(retain(sample(26,10),sample(31,5)));
        var loss=sample(31,1);
        loss.add(true,true,true,1,0);
        assertFalse(retain(a,loss));
        // Apparent gain by discarding losing periods, no better position.
        Window fewer=new Window();
        for(int i=0;i<70;i++)fewer.add(true,i<50,false,i<25?1:0,i<25?1:0);
        assertTrue(fewer.gain()>0);assertFalse(retain(a,fewer));
        // Expanding into low-quality trades can also mask a few true rescues.
        var excessive=sample(35,3);
        for(int i=0;i<12;i++)excessive.add(false,true,false,0,0);
        assertTrue(excessive.rescued>excessive.lost);assertFalse(retain(a,excessive));
        assertThrows(IllegalArgumentException.class,()->a.add(true,true,false,0,1));
    }

    @Test public void summaryPreservesPairedCountsAndVetoAndNeverBecomesQualification(){
        var pair=new LinkedHashMap<String,Object>();
        pair.put("scope","H_TRAIN");pair.put("abi",ABI);
        pair.put("before",sample(30,6).values());pair.put("after",sample(31,6).values());
        pair.put("state",APPLIED);pair.put("cuts",Arrays.asList(500,600,700));pair.put("units",100000L);
        var trials=List.of(Map.of("positions",1023,"scope","H_TRAIN",KEY,pair));
        var summary=new LinkedHashMap<String,Object>();publish(summary,trials);
        var text=new StringBuilder();append(text,summary);
        assertTrue(text.toString(),text.toString().contains("挽回 12"));
        assertFalse(summary.containsKey("qualification"));
        pair.put("after",sample(30,0).values());
        assertThrows(RuntimeException.class,()->publish(summary,trials));
        pair.put("state",VETO);publish(summary,trials);
        assertEquals(0,((List<?>)summary.get(KEY)).get(2));
        pair.put("cuts",Arrays.asList(500,601,700));
        assertThrows(RuntimeException.class,()->publish(summary,trials));
    }

    @Test public void exactSelectorReplayUsesOnlyOriginalTrainingRowsAndIndependentClocks(){
        var d=BoardFieldR24Test.moving(3000,1150,4,8,2);
        var s=SplitR27.of(d,null);
        var base=BoardFieldR24Test.contract(TRANSPORT,1,3);
        var child=BoardPreferenceR24Test.sample(TRANSPORT);
        var x=child.ast.ints;
        child=policy(PolicyAstR27.leaf(BoardPreferenceR24.OP,x[0],x[1],x[2]|BoardRoutingR24.MARK),child.meta);
        var result=new ArrayList<String>();
        // Import a valid copy first. Withhold labels from the training
        // evaluator only. A dataset with null draws must be rejected at import.
        for(int turn=0;turn<2;turn++){
            var dataset=turn==0?d:d.withDraws(d.draws);
            var budget=CouplingGrowthR24Test.budget();
            var row=new LinkedHashMap<String,Object>();
            try(var f=new FeatureCacheR27(dataset);var c=new EvalContextR27(f,s,null)){
                if(turn==1)Arrays.fill(dataset.draws,s.trainTo,dataset.draws.length,null);
                var g=new BoardGrowthR24(c,budget,0,row);
                int from=s.trainFrom+s.trainSize()*2/3,mid=s.trainFrom+s.trainSize()*5/6;
                var next=challenge(g,base.ast,child.ast,null,"I04",from,mid,row);
                var proof=(Map<?,?>)row.get(KEY);
                assertEquals(next==child.ast?APPLIED:VETO,proof.get("state"));
                assertEquals(Arrays.asList(from,mid,s.trainTo),proof.get("cuts"));
                assertEquals(base.policyHash(),proof.get("original"));
                assertEquals(child.policyHash(),proof.get("derived"));
                assertEquals(bill(base,child,s.trainSize()),budget.spentThisGeneration());
                assertEquals(budget.spentThisGeneration(),proof.get("units"));
                var a=Window.read(proof.get("before"));var b=Window.read(proof.get("after"));
                assertTrue(a.rows>=50&&b.rows>=50);
                assertEquals(mid-from,a.rows+a.missing);assertEquals(s.trainTo-mid,b.rows+b.missing);
                assertTrue(a.switched+b.switched>0);
                assertTrue(a.added+a.removed+b.added+b.removed>0);
                result.add(JsonR27.write(proof));
                assertSame(base.ast,challenge(g,base.ast,base.ast,null,"I04",from,mid,row));
                assertEquals(bill(base,child,s.trainSize()),budget.spentThisGeneration());
                var other=BoardPreferenceR24Test.sample(RELATION);
                assertThrows(IllegalArgumentException.class,()->challenge(g,base.ast,other.ast,null,"I04",from,mid,row));
            }
        }
        assertEquals(result.get(0),result.get(1));
    }
}
