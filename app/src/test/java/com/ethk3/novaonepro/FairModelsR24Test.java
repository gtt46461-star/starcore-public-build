package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.DeepModelFamilyR929.*;

public final class FairModelsR24Test {
    static ModelCandidate candidate(String id,String content){
        return new ModelCandidate(id,NumberModelKind.BASE_NUMBER_Q,RankerKind.R0_RAW_ACTION_P,sha256(content),
                "S1","","202611010010",30,10);
    }
    final ModelCandidate base=candidate("base","base"),a=candidate("A","a"),b=candidate("B","b");
    final List<ModelCandidate> models=Arrays.asList(base,a,b);
    static Metrics summary(String id,double ce,double brier,double top,int n){
        return new Metrics(id,n,ce,.1,.3,brier,top,.1,.2,10,10);
    }
    @Test public void prescribedTradeoffAllSixOrdersAndMaps(){
        var m=Arrays.asList(summary("base",2.30,.09,.30,500),summary("A",2.25,.084,.35,500),
                summary("B",2.20,.086,.34,500));
        int checked=0;
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)if(i!=j){
            var order=Arrays.asList(m.get(i),m.get(j),m.get(3-i-j));
            for(boolean hash:new boolean[]{true,false}){
                Map<String,ModelCandidate> roster=hash?new HashMap<>():new LinkedHashMap<>();
                for(int ix:new int[]{i,j,3-i-j})roster.put(models.get(ix).candidateId,models.get(ix));
                assertSame(base,chooseChampion(order,roster,"base"));
                var decision=FairModelsR24.review(order,roster,"base");
                assertEquals("TRADEOFF_REQUIRES_INDEPENDENT_COMPARISON",decision.decision);
                assertEquals(Arrays.asList("A","B"),decision.eligible);
                assertEquals(decision.eligible,decision.frontier);checked++;
            }
        }
        assertEquals(12,checked);
    }
    static void rejects(Runnable call){
        try{call.run();fail();}catch(IllegalArgumentException ok){assertTrue(ok.getMessage(),ok.getMessage().startsWith("R929_"));}
    }
    static String day(int i){return "20261101"+(1000+i);}
    EvaluationCase row(int n,double left,double right,long work){
        var outputs=new HashMap<String,CandidateOutput>();
        for(ModelCandidate c:models){
            double diagonal=c==a?left:c==b?right:.1;
            double[][] p=new double[10][10];
            for(int i=0;i<10;i++)for(int j=0;j<10;j++)p[i][j]=i==j?diagonal:(1-diagonal)/9;
            outputs.put(c.candidateId,new CandidateOutput(c,day(n),new Matrix100(p,day(n-1),day(n),sha256("S1")),
                    new double[1200],c==a?work:c==base?15:10));
        }
        return new EvaluationCase("fold1",day(n),new int[]{1,2,3,4,5,6,7,8,9,10},outputs);
    }
    FairModelsR24.Plan plan(String... priority){
        return new FairModelsR24.Plan("base",models,Arrays.asList(day(1),day(2)),20,Arrays.asList(priority));
    }
    @Test public void compareSameCasesUsesStableIdOrFrozenPriority(){
        var registered=plan("B","A","base");
        var first=row(1,.25,.25,10);var second=row(2,.25,.25,10);
        var tied=Arrays.asList(first,second);
        var m=compare(tied,registered);
        assertSame(b,chooseChampion(m,registered.roster,"base"));
        var unranked=compare(tied,plan());
        var reversed=new ArrayList<>(unranked);Collections.reverse(reversed);
        assertSame(a,chooseChampion(reversed,registered.roster,"base"));
        assertEquals("EXACT_TIE_STABLE_ID",FairModelsR24.review(unranked,registered.roster,"base").decision);
        var strict=compare(Arrays.asList(row(1,.35,.2,10),row(2,.35,.2,10)),registered);
        assertSame(a,chooseChampion(strict,registered.roster,"base"));
        var split=compare(Arrays.asList(row(1,.35,.2,12),row(2,.35,.2,12)),plan());
        assertSame(base,chooseChampion(split,registered.roster,"base"));
        var slower=compare(Arrays.asList(row(1,.35,.2,16),row(2,.35,.2,16)),plan());
        assertSame(b,chooseChampion(slower,registered.roster,"base"));
    }
    @Test public void mixedDaysDriftMissingCostsDuplicateAndInvalidOrder(){
        var p=plan();
        var x=row(1,.2,.25,10);var y=row(2,.3,.35,10);
        var paired=compare(Arrays.asList(x,y),p);
        var roster=p.roster;
        rejects(()->chooseChampion(paired,roster,"B"));
        rejects(()->chooseChampion(paired,roster,"absent"));
        rejects(()->compare(Arrays.asList(y,x),p));
        rejects(()->compare(Arrays.asList(x,x),models,20));
        rejects(()->compare(Arrays.asList(x,row(2,.2,.25,21)),p));
        rejects(()->new FairModelsR24.Plan("base",Arrays.asList(a,a,base),p.calendar,20,p.priority));
        rejects(()->new FairModelsR24.Plan("base",Arrays.asList(a,candidate("C","a"),base),p.calendar,20,p.priority));
        rejects(()->plan("base","A","A"));
        var fake=new HashMap<>(roster);fake.put("B",candidate("B","new"));
        rejects(()->chooseChampion(paired,fake,"base"));
        var mixed=new ArrayList<>(paired);mixed.add(paired.get(0));
        rejects(()->chooseChampion(mixed,roster,"base"));
        mixed.remove(mixed.size()-1);
        mixed.set(0,compare(Arrays.asList(y,row(3,.2,.35,10)),models,20).get(0));
        rejects(()->chooseChampion(mixed,roster,"base"));
        mixed.set(0,compare(Arrays.asList(x,y),plan("base","B","A")).get(0));
        rejects(()->chooseChampion(mixed,roster,"base"));
    }
}
