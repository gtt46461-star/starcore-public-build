package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.BoardAdaptiveR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;
import static org.junit.Assert.*;

public final class BoardAdaptiveR24Test {
    @Test public void endpointFitsLearnOppositeSignsAndUseOriginalNotCurrentClock(){
        Bank first=new Bank(100),late=new Bank(100);
        Ticket q=new Ticket();q.issued=195;q.hidden=new double[PAYLOAD];
        for(int i=0;i<K;i++)q.column[i]=(i+4)%K;
        int[] y={1,2,3,4,5,6,7,8,9,10};
        q.hidden[0]=1.;q.hidden[11]=-1.;
        assertThrows(IllegalStateException.class,()->first.update(q,y,195));
        first.update(q,y,196);late.update(q,y,296);
        assertEquals(0.,first.field.beta[0],1e-14);
        assertEquals(.45,first.site[0].beta[0],1.e-14);
        assertEquals(-.45,first.site[1].beta[0],1.e-14);
        assertEquals(.30,late.path[4].beta[0],1.e-14);
        assertEquals(-.30,late.path[5].beta[0],1.e-14);
        assertEquals(0.,late.path[0].beta[0],1e-14);
        assertThrows(IllegalStateException.class,()->late.update(q,y,200));
    }
    @Test public void leaveOutContractionEqualsFullDistinctPathSumAndRejectsSelfPaths(){
        var r=new BoardAdaptiveR24(GRAPH);
        Ticket q=new Ticket();Arrays.fill(q.predictions,.1);
        q.predictions[1]=.25;q.predictions[CELL+1]=.55;
        q.predictions[2*CELL+1]=.2;
        double[] x=new double[CELL];
        r.contract(q,0,1,2,x,0);assertArrayEquals(new double[CELL],x,0.);
        Random rnd=new Random(871);
        for(int i=0;i<q.predictions.length;i++)q.predictions[i]=.015+rnd.nextDouble()*.18;
        r.contract(q,0,1,2,x,0);
        double[] z=new double[CELL],row=new double[K],col=new double[K];
        double total=0.,norm=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)for(int k=0;k<K;k++)for(int p=0;p<K;p++){
            if(i==k||j==p)continue;
            double v=(q.predictions[i*K+p]-.1)*(q.predictions[CELL+k*K+p]-.1)*
                    (q.predictions[2*CELL+k*K+j]-.1);
            z[i*K+j]+=v;row[i]+=v;col[j]+=v;total+=v;
        }
        for(int i=0;i<CELL;i++){
            z[i]+=total/CELL-row[i/K]/K-col[i%K]/K;
            norm+=z[i]*z[i];
        }
        for(int i=0;i<CELL;i++)z[i]*=StrictMath.sqrt(.1/(norm+1.e-12));
        assertArrayEquals(z,x,1e-13);
    }
    @Test public void eachSiteAdaptsSeparatelyAndOnlyAfterItsForecast(){
        var r=new BoardAdaptiveR24(LOCAL);
        Ticket q=new Ticket();q.issued=100;q.hidden=new double[PAYLOAD];
        int[] y=new int[K];
        for(int i=0;i<K;i++){
            y[i]=i+1;q.column[i]=i;q.masks[i]=7;
            q.hidden[SHORT+i*K+i]=i==7?.6:.1;
            q.hidden[LONG+i*K+i]=i==5?.6:.1;
        }
        assertThrows(IllegalStateException.class,()->r.reveal(q,y,100));
        assertArrayEquals(new double[K],r.odds,0.);
        r.reveal(q,y,101);
        assertTrue(r.odds[7]>0.);assertEquals(-r.odds[7],r.odds[5],1e-12);
        for(int i=0;i<K;i++)if(i!=7&&i!=5)assertEquals(0.,r.odds[i],1e-12);
        q.issued=102;
        q.hidden[SHORT+77]=.05;q.hidden[LONG+77]=.8;
        r.reveal(q,y,103);assertTrue(r.odds[7]<0.);
    }
    @Test public void oldIdsAndNewMultiWindowProgramsCannotAlias(){
        int old=BoardPreferenceR24.code(7,1,3,2);
        assertEquals(7|(1<<3)|(3<<7)|(2<<11),old);
        assertEquals(BoardSequenceR24.SWITCH,BoardPreferenceR24.base(leaf(BoardPreferenceR24.OP,1,2,old)));
        var prior=BoardFieldR24Test.contract(TRANSPORT,0,0);
        assertEquals(List.of(),prior.inputs().get("windows"));
        Set<Integer> codes=new HashSet<>();
        for(String law:OPS){
            int gene=BoardPreferenceR24.code(BoardPreferenceR24.index(law),1,3,2);
            assertTrue(codes.add(gene));
            var node=leaf(BoardPreferenceR24.OP,1,2,gene);
            assertEquals(law,BoardPreferenceR24.base(node));
            assertTrue(valid(node));
            if(!supports(law))continue;
            var mix=BoardBlendR24.contest(prior.ast,node);
            assertTrue(BoardBlendR24.legal(mix));
            assertTrue(node.equals(BoardBlendR24.arm(mix,0))||node.equals(BoardBlendR24.arm(mix,1)));
            for(var x:List.of(node,mix)){
                var p=policy(x,IdeaFamilyR27.meta("I11","GENERATE",0,1,"test"));
                assertEquals(List.of(10L,100L,1000L,4096L),p.inputs().get("windows"));
                assertEquals(1023L,p.inputs().get("positions"));assertEquals(3L,p.inputs().get("requiredSuffix"));
                assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
                assertTrue(FormulaDescriptionR24.windows(x).length()>24);
            }
        }
        assertFalse(valid(leaf(ORBIT,1,1)));
        assertFalse(BoardPreferenceR24.validGene(old|(64<<13)));
    }
    @Test public void oneLocalModelTracksBothChangingDestinationAndCausalFeedback(){
        var d=BoardFieldR24Test.moving(2110,970,5,2,7);
        var p=BoardFieldR24Test.contract(LOCAL,0,0);
        try(var f=new FeatureCacheR27(d)){
            var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
            int[] n=new int[2],selected=new int[2],seen=new int[2],correct=new int[2];
            for(int t=0;t<d.size();t++){
                if(t<400||t>=970&&t<1550||tr.skipped[t])continue;
                int phase=t<970?0:1;
                n[phase]++;if(tr.at(t)==(phase==0?6:3))selected[phase]++;
                if(tr.act[t]){seen[phase]++;correct[phase]+=tr.hit[t];}
            }
            for(int i=0;i<2;i++){
                System.out.println("CONTROLLED_SWITCH_ONLY phase="+i+" tracked="+selected[i]+"/"+n[i]+
                        " signals="+seen[i]+" hits="+correct[i]);
                assertTrue(n[i]>=500);assertTrue(selected[i]>.8*n[i]);assertTrue(seen[i]>=10);
                assertTrue(correct[i]>.55*seen[i]);
            }
        }
    }
    @Test public void allThreeLawsAreCreatedAndOnlyTrainCanChangeTheirPrograms(){
        var d=BoardFieldR24Test.moving(1450,710,1,4,3);
        var split=SplitR27.of(d,null);
        int[][] alternate=d.draws.clone();
        for(int t=split.trainTo;t<d.size();t++)alternate[t]=d.draws[t-10].clone();
        List<String> original=null;
        for(var data:List.of(d,d.withDraws(alternate))){
            try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                var driver=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
                var rng=new StatsR27.SplitMix(689);var created=new ArrayList<String>();
                for(String op:List.of(LOCAL,ORBIT,GRAPH)){
                    var p=driver.create(rng,null,null,op);
                    assertNotNull(op,p);assertEquals(op,BoardPreferenceR24.base(p.ast));
                    assertEquals(source(op),p.meta.idea);assertEquals(0,p.position);
                    assertEquals("H_TRAIN",driver.issued.get(p.ast).get("scope"));
                    created.add(p.fullJson());
                }
                if(original==null)original=created;
                else assertEquals(original,created);
            }
        }
    }
}
