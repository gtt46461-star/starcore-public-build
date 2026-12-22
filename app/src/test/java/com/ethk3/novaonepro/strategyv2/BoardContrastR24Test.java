package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardContrastR24.*;

/** Mechanism tests. All rows in this fixture are controlled inputs. */
public class BoardContrastR24Test {
    static Ticket sample(int t){
        Ticket q=new Ticket();q.issued=t;
        var r=new Random(78L*t+9);
        for(int h=0;h<H;h++){
            for(int e=0;e<CELL;e++)q.predictions[h*CELL+e]=.2+r.nextDouble();
            balance(q.predictions,h*CELL);
        }
        return q;
    }
    static int[] label(){return new int[]{8,6,1,5,3,4,9,10,7,2};}
    static double likelihood(BoardContrastR24 n,Ticket q,double[] w,double[] p){
        n.forward(q,w);
        double loss=-StrictMath.log(n.z.solve(n.potential,p));int[] y=label();
        for(int i=0;i<K;i++)loss+=StrictMath.log(n.potential[i*K+y[i]-1]);
        return loss;
    }
    static void act(BoardContrastR24 model,Ticket q){
        double[] p=new double[CELL];model.score(q,p);BoardOrderR24Test.normalized(p);
        for(int i=0;i<K;i++)q.masks[i]=top(p,i*K);
    }
    @Test public void rectangleMessagesMatchExplicitReassignmentsAndRemoveOffsets(){
        var m=new BoardContrastR24();var q=sample(6);
        m.forward(q,m.prior);
        double[] old=m.message.clone();
        for(int h=0;h<H;h++){
            int b=h*CELL;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                double sum=0.,squares=0.;
                for(int r=0;r<K;r++)for(int c=0;c<K;c++){
                    double diff=m.a[b+i*K+j]+m.a[b+r*K+c]-m.a[b+i*K+c]-m.a[b+r*K+j];
                    sum+=diff;squares+=diff*diff;
                }
                double mean=sum/CELL;
                assertEquals(mean,m.centered[b+i*K+j],1.e-12);
                assertEquals(mean/StrictMath.sqrt(RIDGE+squares/CELL-mean*mean),old[b+i*K+j],2.e-12);
            }
            for(int i=0;i<K;i++)for(int j=0;j<K;j++)m.a[b+i*K+j]+=i-3.*j;
            m.pool(b);
        }
        assertArrayEquals(old,m.message,1.e-12);
    }
    @Test public void wholeDrawGradientMatchesIndependentTwoSidedDifferences(){
        var n=new BoardContrastR24();var q=sample(3);double[] w=n.prior.clone(),p=new double[CELL];
        for(int j=0;j<W;j++)w[j]+=.2*StrictMath.cos(.3+j);
        likelihood(n,q,w,p);BoardOrderR24Test.normalized(p);
        n.backward(w,p,label());double[] g=n.grad.clone();
        double delta=1.e-6;
        for(int j=0;j<W;j++){
            double tmp=w[j];w[j]=tmp+delta;double hi=likelihood(n,q,w,p);
            w[j]=tmp-delta;double lo=likelihood(n,q,w,p);w[j]=tmp;
            assertEquals("weight "+j,(hi-lo)/(2.*delta),g[j],3.e-7);
        }
    }
    @Test public void oldForecastSurvivesAnInterveningUpdateAndNeverPaysTwice(){
        var a=new BoardContrastR24();var b=new BoardContrastR24();
        var first=sample(25);var later=sample(26);var changed=sample(25);
        act(a,first);act(b,changed);
        double[] saved=first.contrast.weights.clone();
        a.score(later,new double[CELL]);Arrays.fill(later.masks,7);
        assertThrows(IllegalStateException.class,()->a.reveal(later,label(),26));
        a.reveal(later,label(),27);
        assertArrayEquals(saved,first.contrast.weights,0.);
        a.reveal(first,label(),30);b.reveal(changed,label(),30);
        assertArrayEquals(b.grad,a.grad,0.);
        assertEquals(2,a.updates);
        assertThrows(IllegalStateException.class,()->a.reveal(first,label(),31));
        assertEquals(2,a.updates);
        for(int t=31;t<120;t++){
            var q=sample(t);act(a,q);a.reveal(q,label(),t+1);
        }
        assertTrue(a.learned>H*S);
        assertEquals(1.,Arrays.stream(a.weight).sum(),1.e-12);
        assertTrue(Arrays.stream(a.weight).anyMatch(x->Math.abs(x-.25)>1.e-6));
    }
    @Test public void allRowsCanChangeACompetitorWithNoPositionOrNumberBias(){
        var original=new BoardContrastR24();var q=sample(59);
        act(original,q);
        var base=q.order.forecast;
        for(int i=0;i<K;i++){
            var changed=sample(59);var other=new BoardContrastR24();
            for(int h=0;h<H;h++){
                int a=h*CELL+i*K;double tmp=changed.predictions[a];
                changed.predictions[a]=changed.predictions[a+1];changed.predictions[a+1]=tmp;
            }
            act(other,changed);
            assertNotEquals(base[((i+1)%K)*K],changed.order.forecast[((i+1)%K)*K],1.e-10);
        }
        var rotated=sample(59);
        for(int h=0;h<H;h++)for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            rotated.predictions[h*CELL+((i+3)%K)*K+(j+4)%K]=q.predictions[h*CELL+i*K+j];
        act(new BoardContrastR24(),rotated);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            assertEquals(base[i*K+j],rotated.order.forecast[((i+3)%K)*K+(j+4)%K],1.e-11);
    }
    @Test public void trainFromHistoricalPermutationsAndKeepSelectAndModelCallsSeparate(){
        assertEquals(OP,IdeaI08NeuralRepresentationR27.jointSlot(1,2,0));
        assertEquals(EXCHANGE,IdeaI08NeuralRepresentationR27.jointSlot(1,2,1));
        assertEquals(OP,IdeaI08NeuralRepresentationR27.jointSlot(1,3,1));
        var d=ReplayDatasetR27.synthetic(1200,38459,null);var sp=SplitR27.of(d,null);
        int[][] changed=d.draws.clone();
        for(int t=sp.trainTo;t<d.size();t++)changed[t]=d.draws[t-3].clone();
        String identity=null;
        for(var data:List.of(d,d.withDraws(changed))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var stats=new LinkedHashMap<String,Object>();var rng=new StatsR27.SplitMix(99);
                var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
                var p=g.create(rng,null,null,OP);assertNotNull(p);
                if(identity!=null){assertEquals(identity,p.fullJson());continue;}
                identity=p.fullJson();
                assertTrue(contract(p));assertEquals(0,p.position);assertEquals(0,p.ast.modelPositions);
                assertEquals("I08",p.meta.idea);assertEquals(1023L,p.inputs().get("positions"));
                assertEquals(ABI,p.inputs().get("jointContrast"));assertFalse(p.inputs().containsKey("jointAtomNet"));
                assertEquals(p.policyHash(),PolicySpecR27.parse(identity).policyHash());
                var tr=c.selectTrace(p,1.);var seats=new HashSet<Integer>();BoardOrderAuditR24.verify(tr);
                for(int t=sp.selectFrom;t<sp.selectTo;t++)if(!tr.skipped[t]){
                    int pos=tr.at(t);assertTrue(pos>=1&&pos<=10);seats.add(pos);
                    boolean hit=false;
                    for(int j=0;j<3;j++)hit|=tr.k3[t*3+j]+1==data.draws[t][pos-1];
                    assertEquals(hit?1:0,tr.hit[t]);
                }
                assertEquals(10,seats.size());
                g.bind(List.of(p));
                var r=SuccessiveHalvingR27.run(List.of(new SuccessiveHalvingR27.Candidate(p,tr,1.)),sp,d);
                BoardProcessNoteR24.record(stats,0,d.datasetHash,r);
                var msg=new StringBuilder();BoardProcessNoteR24.append(msg,stats,0,d.datasetHash);
                assertTrue(msg.toString(),msg.toString().contains("四尺度竞争网络"));
                var next=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
                next.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
                var child=new IdeaI08NeuralRepresentationR27().mutate(p,rng,next);
                assertNotNull(child);assertEquals(List.of(p.policyHash()),child.meta.parents);
                assertTrue(member(child.ast));assertNotEquals(p.ast,child.ast);
                var fusion=BoardBlendR24.contest(p.ast,PolicyAstR27.leaf(TRANSPORT,0,0));
                assertTrue(valid(fusion));assertTrue(member(fusion));assertEquals(0,fusion.modelPositions);
                assertTrue(PolicyAstR27.parse(fusion.toString()).equals(fusion));
                var stream=new Stream(p.ast,d);
                for(int t=0;t<sp.trainTo;t++)stream.advance(d.draws,t,true);
                for(int t=sp.trainTo;t<sp.selectTo;t++)stream.advance(d.draws,t,false);
                stream.reset();
            }
        }
    }
}
