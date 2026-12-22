package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardOrderR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;

public final class BoardOrderR24Test {
    static void normalized(double[] p){
        for(int i=0;i<K;i++){
            double row=0.,col=0.;
            for(int j=0;j<K;j++){
                assertTrue(p[i*K+j]>0.&&p[i*K+j]<1.);
                row+=p[i*K+j];col+=p[i+K*j];
            }
            assertEquals(1.,row,2.e-11);assertEquals(1.,col,2.e-11);
        }
    }
    @Test public void exactJointMarginalsMatchIndependentLogKernelAndRespondToAnotherRow(){
        var source=new Random(410);
        var solver=new Partition();var x=new double[CELL];var p=new double[CELL];
        double[][] w=new double[K][K];
        for(int t=0;t<4;t++){
            for(int e=0;e<CELL;e++)x[e]=StrictMath.exp(w[e/K][e%K]=t>0?(source.nextDouble()-.5)*8.:0.);
            var oracle=ExactPermutationR26.infer(w,null);
            assertEquals(oracle.logZ,StrictMath.log(solver.solve(x,p)),2.e-11);
            for(int e=0;e<CELL;e++)assertEquals(oracle.marginal[e/K][e%K],p[e],2.e-11);
            normalized(p);
        }
        Arrays.fill(x,1.);x[9*K]=20.;
        solver.solve(x,p);
        assertEquals(20./29.,p[90],1.e-12);
        assertEquals(1./29.,p[0],1.e-12);
        Arrays.fill(x,0.);
        assertThrows(IllegalStateException.class,()->solver.solve(x,p));
    }
    static Ticket cycle(int t,int col){
        var q=new Ticket();q.issued=t;
        for(int k=0;k<H;k++)for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            q.predictions[k*CELL+i*K+j]=(1+(j+K-i-col+K)%K)/55.;
        return q;
    }
    static int[] labels(int col,int k){
        var y=new int[K];for(int i=0;i<K;i++)y[i]=(i+col+k)%K+1;
        return y;
    }
    static double[] forecast(BoardOrderR24 m,Ticket q){
        double[] p=new double[CELL];
        m.score(q,p);normalized(p);
        for(int i=0;i<K;i++)q.masks[i]=top(p,i*K);
        return p;
    }
    @Test public void coupledResponseTransfersAcrossSymbolsAndChangesAfterReversal(){
        var m=new BoardOrderR24();
        double[] right=new double[2],wrong=new double[2];
        for(int t=0;t<600;t++){
            int x=t%K,stage=t/300,y=stage==0?7:3;
            var q=cycle(t,x);var p=forecast(m,q);
            if(t%300>=250)for(int i=0;i<K;i++){
                right[stage]+=p[i*K+(i+x+y)%K]/(K*50.);
                wrong[stage]+=p[i*K+(i+x+10-y)%K]/(K*50.);
            }
            m.reveal(q,labels(x,y),t+1);
        }
        assertEquals(600,m.updates);assertTrue(m.learned>0);
        System.out.println("ORDER_REVERSAL_CONTROLLED "+Arrays.toString(right)+" "+Arrays.toString(wrong));
        for(int i=0;i<2;i++)assertTrue(Arrays.toString(right),right[i]>.1&&right[i]>wrong[i]);
    }
    @Test public void noPrematureOrDuplicateDepositAndNoCreditForATie(){
        var m=new BoardOrderR24();var q=cycle(4,3);
        Arrays.fill(q.predictions,.1);forecast(m,q);
        var actual=labels(3,2);
        assertThrows(IllegalStateException.class,()->m.reveal(q,actual,4));
        m.reveal(q,actual,5);
        assertTrue(m.learned==0);assertArrayEquals(new double[SIZE],m.score,0.);
        assertThrows(IllegalStateException.class,()->m.reveal(q,actual,5));
        var first=cycle(5,6);forecast(m,first);
        var saved=first.order.forecast.clone();
        var later=cycle(6,2);forecast(m,later);
        m.reveal(later,labels(2,4),7);
        assertArrayEquals(saved,first.order.forecast,0.);
        m.reveal(first,labels(6,4),8);
        assertTrue(m.learned>0);
        assertEquals(3,m.updates);
        first.masks[0]=0;m.reveal(first,actual,10);
        assertEquals(3,m.updates);
    }
    @Test public void correctionMustEarnTheSwitchOnPriorPairsAndLoseItAgain(){
        var c=new BoardCorrectionR24();
        var q=new Ticket();q.order=new Receipt();
        Arrays.fill(q.masks,7);
        int used=0;
        for(int t=0;t<120;t++){
            var a=q.order;
            a.issued=q.issued=t;
            Arrays.fill(a.unadjusted,-1.);
            a.unadjusted[0]=.4;a.unadjusted[5]=.39;
            double[] suggested=a.unadjusted.clone();
            suggested[0]=.35;
            c.compare(a,suggested);
            assertEquals(0,a.before);assertEquals(5,a.vote.offered);
            assertEquals(a.vote.active?5:0,a.after);
            assertEquals(a.after,best(suggested));
            if(t<2||t>=100)assertFalse(a.vote.active);
            if(t>=16&&t<40){assertTrue(a.vote.active);used++;}
            c.settle(q,t<40?labels(0,5):labels(0,0),t+1);
        }
        assertEquals(24,used);
        assertTrue(c.minus[0]>c.plus[0]);
        assertThrows(IllegalStateException.class,()->c.tick(100));
    }
    @Test public void persistentRowWeaknessMustPredictOnLaterIssuesAndCanReverse(){
        var fit=new BoardCalibrationR24();
        var stamp=new BoardCalibrationR24.Stamp();
        var q=new Ticket();Arrays.fill(q.masks,7);Arrays.fill(q.mass,.3);
        var neutral=new double[CELL];Arrays.fill(neutral,1.);
        var p=new double[CELL];Arrays.fill(p,.1);
        int[] head=labels(0,0),tail=labels(0,5);
        for(int t=0;t<500;t++){
            q.issued=t;
            fit.project(t,stamp,3628800.,neutral,p);
            fit.propose(stamp);
            if(t<2)assertArrayEquals(new double[K],stamp.adjusted,0.);
            if(t==124)assertTrue(stamp.adjusted[0]>stamp.adjusted[5]);
            if(t==499)assertTrue(stamp.adjusted[5]>stamp.adjusted[0]);
            fit.reveal(q,stamp,t<125?head:tail,t+1);
        }
        assertEquals(.5,stamp.share,1.e-10);
        assertEquals(500,fit.received);
        assertThrows(IllegalStateException.class,()->fit.age(400));
    }
    @Test public void generationSubmitsOrderThroughTheRealI05SeatAndSealsCounts(){
        var d=BoardFieldR24Test.moving(1160,723,1,3,7);
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=0;cfg.minPerFamily=2;cfg.nullControl=false;
        var sink=new R27BirthGateTest.Recorder();
        String snapshot;
        try(var f=new FeatureCacheR27(d);var e=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            e.step();e.step();snapshot=e.snapshot();
        }
        var stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(snapshot)).get("genStats");
        var trials=(List<?>)stats.get(BoardGrowthR24.KEY);
        int ordered=0;
        for(Object value:trials){
            var trial=(Map<?,?>)value;
            if(!OP.equals(trial.get("domain")))continue;
            ordered++;
            assertEquals("I05",trial.get("family"));
            assertEquals(ABI,trial.get("assignmentBasis"));
            assertEquals("PROPOSED",trial.get("state"));
            assertEquals(1023L,trial.get("positions"));assertNotNull(trial.get("policy"));
            assertEquals(Boolean.FALSE,trial.get("independent"));
            assertTrue(((Number)trial.get("jointCells")).longValue()>0);
        }
        assertEquals(1,ordered);
        assertNotNull(stats.get(SubsetGrowthR24.KEY));
    }
    @Test public void actualI05ProposalTrainsBeforeSelectChoosesOnePhysicalPositionAndMutates(){
        assertNull(IdeaI05PermutationConsistencyR27.jointSlot(0,1,0));
        assertEquals(OP,IdeaI05PermutationConsistencyR27.jointSlot(1,2,0));
        assertEquals(COMPATIBLE,IdeaI05PermutationConsistencyR27.jointSlot(1,2,1));
        assertEquals(OP,IdeaI05PermutationConsistencyR27.jointSlot(2,3,1));
        var d=ReplayDatasetR27.synthetic(1360,21752,null);
        var sp=SplitR27.of(d,null);var alt=d.draws.clone();
        for(int t=sp.trainTo;t<d.size();t++)alt[t]=d.draws[t-7].clone();
        String candidate=null;
        for(var rows:List.of(d,d.withDraws(alt))){
            try(var f=new FeatureCacheR27(rows);var c=new EvalContextR27(f,SplitR27.of(rows,null),null)){
                var stats=new LinkedHashMap<String,Object>();
                var rng=new StatsR27.SplitMix(411);
                var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
                var p=g.create(rng,null,null,OP);assertNotNull(p);
                if(candidate!=null){assertEquals(candidate,p.fullJson());continue;}
                candidate=p.fullJson();
                assertEquals("I05",p.meta.idea);assertEquals(0,p.position);
                assertEquals(1023L,p.inputs().get("positions"));
                assertEquals(ABI,p.inputs().get("jointRanks"));
                assertEquals(OP,BoardPreferenceR24.base(p.ast));
                assertTrue(contract(p));assertEquals(p.policyHash(),PolicySpecR27.parse(candidate).policyHash());
                assertTrue(FormulaDescriptionR24.windows(p.ast).contains("同一号码的竞争"));
                assertFalse(valid(PolicyAstR27.leaf(OP,0,0)));
                var tr=c.selectTrace(p,1.);Set<Integer> seats=new HashSet<>();
                for(int i=sp.selectFrom;i<sp.selectTo;i++){
                    if(tr.skipped[i])continue;
                    int at=tr.at(i);assertTrue(at>=1&&at<=10);seats.add(at);
                    boolean yes=false;
                    for(int k=0;k<3;k++)yes|=tr.k3[3*i+k]==d.draws[i][at-1]-1;
                    assertEquals(yes?1:0,tr.hit[i]);
                }
                // The winning site need not rotate on a schedule. Rotate
                // only the input rows. All 100 probabilities and the
                // winner must follow the new coordinates for EVERY issue.
                int[] wins=new int[K];
                int[][] moved=new int[d.size()][K];
                for(int t=0;t<d.size();t++)for(int i=0;i<K;i++)moved[t][(i+1)%K]=d.draws[t][i];
                var rotated=d.withDraws(moved);
                var one=new Stream(p.ast,d);var two=new Stream(p.ast,rotated);
                int scored=0;
                double raw=0.,calibrated=0.,actual=0.;
                var original=new HashSet<>(seats);
                for(int t=0;t<sp.selectTo;t++){
                    Ticket a=one.advance(d.draws,t,true),b=two.advance(moved,t,true);
                    assertEquals(a==null,b==null);if(a==null)continue;
                    for(int i=0;i<K;i++){
                        int j=(i+1)%K;
                        for(int k=0;k<K;k++)assertEquals("permutation "+t,one.p[i*K+k],two.p[j*K+k],1.e-11);
                        assertEquals("mask "+t+" row "+i,a.masks[i],b.masks[j]);
                        assertEquals("merit "+t,one.rank[i],two.rank[j],1.e-11);
                    }
                    assertEquals("choice "+t,one.chosen<0?-1:(one.chosen+1)%K,two.chosen);
                    if(t>=sp.selectFrom&&one.chosen>=0){
                        scored++;wins[one.chosen]++;
                        for(int k=0;k<K;k++){
                            raw+=mass(a.order.forecast,k*K,a.masks[k]);
                            calibrated+=a.mass[k];
                            actual+=(a.masks[k]>>>(d.draws[t][k]-1))&1;
                        }
                        assertEquals(tr.at(t),one.chosen+1);
                        seats.add(two.chosen+1);
                    }
                }
                System.out.println("ORDER_CONTROLLED_SEATS "+Arrays.toString(wins)+" scored="+scored);
                assertTrue(scored>=48);assertEquals(K,seats.size());assertEquals(K,original.size());
                assertTrue(Math.abs(calibrated-actual)<Math.abs(raw-actual));
                BoardOrderAuditR24.verify(tr);
                assertEquals(scored,tr.order.values[0]);
                assertEquals((long)actual,tr.order.values[4]);
                g.bind(List.of(p));
                var selected=SuccessiveHalvingR27.run(List.of(new SuccessiveHalvingR27.Candidate(p,tr,1.)),sp,d);
                BoardProcessNoteR24.record(stats,0,d.datasetHash,selected);
                var line=new StringBuilder();BoardProcessNoteR24.append(line,stats,0,d.datasetHash);
                assertTrue(line.toString(),line.toString().contains("行列联合分配"));
                assertTrue(line.toString().contains("整盘模型平均权重"));
                assertTrue(line.toString().contains("位置偏差修正"));
                var next=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
                next.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
                var child=new IdeaI05PermutationConsistencyR27().mutate(p,rng,next);
                assertNotNull(child);assertEquals(List.of(p.policyHash()),child.meta.parents);
                assertTrue(member(child.ast));assertNotEquals(p.ast,child.ast);
                var mix=BoardBlendR24.contest(p.ast,child.ast);
                assertTrue(member(mix));assertTrue(valid(mix));
            }
        }
    }
}
