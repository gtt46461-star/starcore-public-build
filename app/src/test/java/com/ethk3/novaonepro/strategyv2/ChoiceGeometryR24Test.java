package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ChoiceGeometryR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;

public class ChoiceGeometryR24Test {
    @Test public void allThreeSlotSubsetsHaveSeparateMarginalPairAndTripleSubspaces(){
        int[] d={1,9,35,75};
        for(int a=0;a<1024;a++)if(Integer.bitCount(a)==3){
            double[][] gram=new double[4][4];
            int count=0;
            for(int b=0;b<1024;b++)if(Integer.bitCount(b)==3){
                int k=Integer.bitCount(a&b);count++;
                double[] z={1,axis(1,k),axis(2,k),axis(3,k)};
                for(int i=0;i<=3;i++)for(int j=0;j<=3;j++)gram[i][j]+=z[i]*z[j];
            }
            assertEquals(120,count);
            for(int i=0;i<=3;i++)for(int j=0;j<=3;j++)
                assertEquals(i==j?120./d[i]:0.,gram[i][j],1.e-11);
        }
    }
    static double[] score(int mask){
        double[] x=new double[10];
        for(int k=0;k<10;k++)x[k]=(mask&1<<k)!=0?.17:.07;
        return x;
    }
    @Test public void sameSortedForecastDifferentMasksAndActualPeriodDistances(){
        var d=ReplayDatasetR27.synthetic(973,341,null);
        var raw=new DrawAlgebraR24.Frame();var projector=new ChoiceGeometryR24();
        var x=new double[END];
        assertTrue(raw.coordinates(d,860,x));int source=raw.source;
        Set<String> seen=new HashSet<>();
        for(int bits=0;bits<1024;bits++)if(Integer.bitCount(bits)==3){
            var p=score(bits);projector.read(d,raw,p,x,END);
            seen.add(JsonR27.write(Arrays.copyOfRange(x,FIRST,END)));
            int initial=mask(d.draws[source],bits);
            for(int b=0;b<4;b++){
                for(int k=1;k<=3;k++){
                    double total=0;
                    for(int j=1;j<=WINDOWS[b];j++){
                        int old=mask(d.draws[source-j],bits);
                        total+=axis(k,Integer.bitCount(old&initial));
                    }
                    assertEquals((1+total/WINDOWS[b])/10.,x[BANDS+3*b+k-1],1.e-13);
                }
            }
        }
        assertTrue(seen.size()>50);
        double[] tied=score(7);tied[3]=tied[2];
        projector.read(d,raw,tied,x,END);
        for(int k=FIRST;k<END;k++)assertTrue(Double.isNaN(x[k]));
        assertTrue(raw.coordinates(d,240,x));projector.read(d,raw,score(7),x,END);
        assertTrue(Double.isFinite(x[BANDS+5])&&Double.isNaN(x[BANDS+6]));
    }
    private static int mask(int[] permutation,int symbols){
        int result=0;
        for(int i=0;i<10;i++)if((symbols&1<<(permutation[i]-1))!=0)result|=1<<i;
        return result;
    }
    @Test public void aPureInteractionNominatesAnExecutableConditionAndCannotPassWithoutItsCoordinates(){
        List<RuleInductionR24.Example> sample=new ArrayList<>();
        for(int k=0;k<1024;k++){
            double[] raw=new double[N];Arrays.fill(raw,.1);
            raw[35]=(k&1)>0?.109:.091;
            raw[55]=(k&2)>0?.104:.096;
            sample.add(new RuleInductionR24.Example(raw,(k^(k>>>1))&1));
        }
        var ledger=new ArrayList<Object>();
        int test=RuleCouplingR24.nominate(sample,ledger,1);
        assertEquals(compare(SAME_SIDE,35,55,8),test);
        assertEquals(35,a(test));assertEquals(55,b(test));
        var plan=new LinkedHashMap<String,Object>();
        var rule=RuleInductionR24.learn(sample,0,plan);
        assertNotNull(rule);assertTrue(rule.usesTriples());
        assertEquals(1,rule.depth());
        assertNull(RuleInductionR24.learn(sample,0,new LinkedHashMap<>(),false));
        assertNull(RuleInductionR24.learn(sample,test,new LinkedHashMap<>()));
        for(var row:sample)assertEquals(row.hit==1,rule.choose(row.inputs));
        var unsupported=sample.get(1).inputs.clone();unsupported[55]=Double.NaN;
        assertFalse(rule.choose(unsupported));
        assertEquals(rule.toString(),RuleProgramR24.parse(JsonR27.parse(rule.toString())).toString());
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(test|1<<23,TAKE,WAIT));
        int reserved=(1<<24)|(1<<18)|(8<<12)|(END<<6);
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(reserved,TAKE,WAIT));
        assertThrows(IllegalArgumentException.class,()->compare(TEST,8,N,0));
    }

    @Test public void everyIssuedDecisionReopensWithTheSameHistoryAndNoLaterAnswer(){
        var d=ReplayDatasetR27.synthetic(1950,9173,null);
        var logic=new RuleProgramR24(compare(TEST,8,END-1,0),TAKE,WAIT);
        var p=RuleProgramR24Test.policy(logic);
        var decoded=PolicySpecR27.parse(p.fullJson());
        var description=FormulaDescriptionR24.read(p.policyHash(),p.fullJson());
        assertTrue(description.recipe,description.recipe.contains("720期")&&description.recipe.contains("否则"));
        assertEquals(p.policyHash(),decoded.policyHash());
        var prior=new ReplayEvaluatorR27.SelectorStateR31(p);
        var again=new ReplayEvaluatorR27.SelectorStateR31(decoded);
        int eligible=0,chosen=0;
        for(int t=0;t<d.size();t++){
            var forecast=score(7);
            prior.beginRow(d,t);boolean first=prior.step(d.ordinals[t],.51,forecast);
            if(t<721)assertFalse(first);
            if(t==1150){
                again.restore((Map<?,?>)JsonR27.parse(JsonR27.write(prior.snapshot())));
                again.beforeResume(d,t+1);
            }
            if(t>1150){
                again.beginRow(d,t);
                assertEquals(first,again.step(d.ordinals[t],.51,forecast));eligible++;
                if(first)chosen++;
            }
        }
        assertTrue(chosen>0&&chosen<eligible);
        var left=ReceiptMatrixR24Test.mixed(1950,310,-1,9811);
        var other=ReceiptMatrixR24Test.mixed(1950,310,1628,9811);
        var a=new DrawAlgebraR24.Frame();var b=new DrawAlgebraR24.Frame();
        var projector=new ChoiceGeometryR24();var x=new double[N];var y=new double[N];
        for(int t=0;t<=1628;t++){
            boolean ok=a.coordinates(left,t,x);assertEquals(ok,b.coordinates(other,t,y));if(!ok)continue;
            projector.read(left,a,score(7),x,END);
            projector.read(other,b,score(7),y,END);
            assertArrayEquals(x,y,0);
        }
    }
}
