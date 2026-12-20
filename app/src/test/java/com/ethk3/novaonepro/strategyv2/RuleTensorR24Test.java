package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.RuleTensorR24.*;

/** The eight-cell laws below are mathematical tests, not development scores. */
public class RuleTensorR24Test {
    private static Map<String,Object> plan(){
        var p=new LinkedHashMap<String,Object>();p.put("comparisons",265);return p;
    }
    private static List<Example> samples(int local,int wide,int support,int mask){
        var rows=new ArrayList<Example>();
        for(int t=0;t<support;t++)for(int bits=0;bits<8;bits++){
            double[] x=new double[N];Arrays.fill(x,.1);
            x[5]=(bits&4)>0?.13:.09;x[local]=(bits&2)>0?.08:.12;x[wide]=(bits&1)>0?.08:.12;
            int pct=Integer.bitCount(bits&mask)%2==0?80:10;
            rows.add(new Example(x,(t*100/support)<pct?1:0));
        }
        return rows;
    }
    @Test public void exactNuisanceFitEliminatesMainEffectsAndEveryPair(){
        int[] n={100,100,100,100,100,100,100,100};int[] h=new int[8];
        for(int mask=1;mask<8;mask++){
            for(int i=0;i<8;i++)h[i]=(Integer.bitCount(i&mask)%2==0)?80:10;
            if(mask!=7){
                assertEquals(0,remaining(n,h),1.e-9);assertEquals(0,alternating(n,h,0),1.e-12);
            }else{
                assertTrue(remaining(n,h)>180);assertTrue(alternating(n,h,0)>1.);
            }
        }
        Arrays.fill(h,100);assertEquals(0,remaining(n,h),1.e-9);
        for(int i=0;i<8;i++)h[i]=(Integer.bitCount(i)%2==0)?100:0;
        assertEquals(800*Math.log(2),remaining(n,h),1.e-8);
        // Non-additive rates but exactly additive log-odds.
        int[] counts={9,8,7,6,5,4,3,2};
        for(int i=0;i<8;i++){int odds=1<<Integer.bitCount(i);h[i]=counts[i]*16*odds;n[i]=counts[i]*16*(1+odds);}
        assertEquals(0,remaining(n,h),1.e-8);
    }
    @Test public void threeAxisInteractionSurvivesWhileAllSingleAndTwoAxisSignalsVanish(){
        Set<String> discovered=new HashSet<>();
        for(int shift:new int[]{0,4,9}){
            var rows=samples(ChoiceGeometryR24.FIRST+shift,ChoiceGeometryR24.BANDS+shift,100,7);
            var config=plan();var program=learn(rows,0,config);
            assertNotNull(JsonR27.write(config),program);
            assertTrue(program.usesTriples());assertEquals(3,program.depth());
            assertTrue(discovered.add(program.toString()));
            assertEquals(265L+DIM,config.get("comparisons"));
            var copy=RuleProgramR24.parse(program.code());
            for(int i=0;i<8;i++)assertEquals(Integer.bitCount(i)%2==0,copy.choose(rows.get(i).inputs));
            assertNull(learn(rows,program.code().get(0),plan()));
        }
    }
    @Test public void displayRecalculatesEvidenceAndRejectsInventedGains(){
        for(int count:new int[]{7,100}){
            var rows=samples(ChoiceGeometryR24.FIRST,ChoiceGeometryR24.BANDS,count,7);
            var config=plan();config.put("available",rows.size());learn(rows,0,config);
            var copy=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(config)));
            assertTrue(describe(copy).contains(count==7?"样本":"已生成条件"));
            var evidence=InductionReadbackR24.row(copy.get(RuleTensorR24.KEY));
            if(count==100)evidence.put("conditionalGain",999.);else evidence.put("state","FORMED");
            try{describe(copy);fail();}catch(IllegalStateException expected){}
        }
    }
    @Test public void noRuleFromOneDeadAxisTinySupportOrAParameterChange(){
        int a=ChoiceGeometryR24.FIRST,b=ChoiceGeometryR24.BANDS;
        assertNull(learn(samples(a,b,23,7),0,plan()));
        for(int mask:new int[]{1,3,5,6})assertNull(learn(samples(a,b,40,mask),0,plan()));
        var rows=samples(a,b,100,7);
        for(var r:rows)r.inputs[b]=Double.NaN;
        assertNull(learn(rows,0,plan()));
    }
}
