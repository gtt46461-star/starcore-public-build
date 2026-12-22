package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.TRANSPORT;
import static com.ethk3.novaonepro.strategyv2.BoardProcessR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardWordsR24.*;
import static org.junit.Assert.*;

public final class BoardProcessR24Test {
    private static Ticket frame(int t){
        Ticket q=new Ticket();q.issued=t;
        for(int i=0;i<K;i++){
            q.row[i]=q.column[i]=i;
            q.masks[i]=7;
        }
        return q;
    }
    private static double[] issue(BoardProcessR24 model,Ticket q,int[] input){
        double[] values=new double[CELL];Arrays.fill(values,.1);
        model.context(q,input);model.score(q,values);
        for(int i=0;i<K;i++){
            double row=0.,column=0.;
            for(int j=0;j<K;j++){
                assertTrue(values[i*K+j]>0.);
                row+=values[i*K+j];column+=values[j*K+i];
            }
            assertEquals(1.,row,1.e-9);
            assertEquals(1.,column,1.e-5);
        }
        return values;
    }
    @Test public void theTwoMapsDoNotCommuteAndNewWordsStartAtZero(){
        int[] a={4,0,7,2,5,6,9,8,1,3},b={8,5,3,4,2,7,9,1,0,6};
        long x=pack(a),y=pack(b);
        assertEquals(IDENTITY,apply(x,reverse(x)));assertEquals(IDENTITY,apply(reverse(x),x));
        assertNotEquals(apply(x,y),apply(y,x));
        assertEquals(0,extend(extend(1,0),1));
        double[] values=new double[MEMO+4];values[MEMO]=x;values[MEMO+2]=y;
        int code=extend(extend(1,0),2);
        assertEquals(apply(x,y),evaluate(code,values));
        assertEquals(apply(y,x),evaluate(extend(extend(1,2),0),values));
        var model=new BoardProcessR24(PRODUCT);
        var q=frame(0);
        issue(model,q,new int[]{1,2,3,4,5,6,7,8,9,10});
        model.words.add(code);model.words.add(code);
        assertEquals(ROOTS+1,model.words.size);
        assertThrows(IllegalStateException.class,()->model.reveal(q,new int[K],0));
        model.reveal(q,new int[]{1,2,3,4,5,6,7,8,9,10},11);
        assertEquals(1,model.words.unmatched);
        for(int h=0;h<LEVELS;h++)assertEquals(0.,model.words.active[ROOTS].n[h],0.);
        assertEquals(.5,model.words.active[0].n[0],1.e-12);
    }
    @Test public void followTheOrderChangeOnlyAfterTheEarlierReveals(){
        var model=new BoardProcessR24(PRODUCT);
        var rng=new StatsR27.SplitMix(2222);
        int[] prev={1,2,3,4,5,6,7,8,9,10};double[][] held=new double[2][2];
        for(int t=0;t<900;t++){
            int[] now=ReplayDatasetR27.randomPermutation(rng);
            int[] answer=new int[K];
            var q=frame(t);var v=issue(model,q,now);
            for(int r=0;r<K;r++){
                int left=prev[now[r]-1],right=now[prev[r]-1];
                answer[r]=t<450?left:right;
                if(t%450>=300){
                    held[t/450][0]+=v[r*K+answer[r]-1]/(150*K);
                    held[t/450][1]+=v[r*K+(t<450?right:left)-1]/(150*K);
                }
            }
            model.reveal(q,answer,t+1);prev=now;
        }
        assertTrue(model.words.issued>ROOTS);
        for(int i=0;i<2;i++)assertTrue(Arrays.deepToString(held),held[i][0]>held[i][1]+.15);
        System.out.println("CONTROLLED_MAP_ORDER mass="+Arrays.deepToString(held)+" words="+model.words.issued);
    }
    @Test public void splitOnlyUsesPreviousGeometryAndRevealedLabels(){
        var m=new BoardProcessR24(BRANCH);
        var rng=new StatsR27.SplitMix(311L);
        int[] prev={1,2,3,4,5,6,7,8,9,10};
        double right=0.,opposite=0.;
        for(int t=0;t<600;t++){
            int[] x=t%3==0?prev:ReplayDatasetR27.randomPermutation(rng);
            var q=frame(t);double[] p=issue(m,q,x);
            int[] labels=new int[K];
            for(int i=0;i<K;i++){
                int same=i+1,next=(i+1)%K+1;
                boolean commute=x[prev[i]-1]==prev[x[i]-1];
                labels[i]=commute?same:next;
                if(t>=300){
                    right+=p[i*K+labels[i]-1]/3000.;
                    opposite+=p[i*K+(commute?next:same)-1]/3000.;
                }
            }
            m.reveal(q,labels,t+1);prev=x;
        }
        assertTrue(right+" vs "+opposite,right>opposite+.18);
        assertEquals(600,m.updates);
    }
    @Test public void newProgramsAndTheirBlendsRetainBothFramesAcrossReload(){
        var d=BoardFieldR24Test.moving(1500,850,2,7,4);
        var split=SplitR27.of(d,null);var replacement=d.draws.clone();
        for(int t=split.trainTo;t<d.size();t++)replacement[t]=d.draws[t-11].clone();
        List<String> fixed=null;
        for(var data:List.of(d,d.withDraws(replacement))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
                var rng=new StatsR27.SplitMix(15);var born=new ArrayList<String>();
                for(String op:List.of(PRODUCT,BRANCH)){
                    var p=g.create(rng,null,null,op);
                    assertNotNull(op,p);
                    assertTrue(BoardProgramR24.contract(p));
                    assertEquals(op,BoardPreferenceR24.base(p.ast));
                    assertEquals(0,p.position);
                    assertEquals(1023L,p.inputs().get("positions"));
                    assertEquals(List.of(10L,100L,1000L,4096L),p.inputs().get("windows"));
                    assertTrue(FormulaDescriptionR24.windows(p.ast).contains(detail(op)));
                    var peer=PolicyAstR27.leaf(TRANSPORT,0,0);
                    var blend=BoardBlendR24.contest(peer,p.ast);
                    assertTrue(BoardBlendR24.legal(blend));
                    assertTrue(BoardProcessR24.member(blend));
                    assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
                    born.add(p.fullJson());
                }
                if(fixed==null)fixed=born;else assertEquals(fixed,born);
            }
        }
    }
    @Test public void generationReceiptSeparatesWordReplacementsFromSubmittedAndSelectedFormulas(){
        var d=BoardFieldR24Test.moving(1300,800,1,6,9);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var rng=new StatsR27.SplitMix(95);
            var proposed=new ArrayList<PolicySpecR27>();
            var entered=new ArrayList<SuccessiveHalvingR27.Candidate>();
            for(String op:List.of(PRODUCT,BRANCH)){
                var p=g.create(rng,null,null,op);assertNotNull(p);
                proposed.add(p);
                entered.add(new SuccessiveHalvingR27.Candidate(p,c.selectTrace(p,1.),1.));
            }
            g.bind(proposed);
            var selected=SuccessiveHalvingR27.run(entered,c.split,d);
            BoardProcessNoteR24.record(stats,1,d.datasetHash,selected);
            stats.put("generation",1L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String info=DiscoverySummaryR24.describe(1,d.datasetHash,JsonR27.write(stats));
            assertTrue(info,info.contains("十位联选 · 历史送筛 2 条 · 通过三轮 "+selected.survivors.size()+" 条"));
            assertTrue(info.contains("内部路径新增")&&info.contains("替换")&&info.contains("较上层更受支持的分支"));
            assertTrue(DiscoveryPagesR24.keep(BoardProcessNoteR24.KEY));
            assertThrows(RuntimeException.class,()->DiscoverySummaryR24.describe(1,d.datasetHash,
                    JsonR27.write(stats).replace(BoardProcessNoteR24.ABI,"FORGED")));
        }
    }
}
