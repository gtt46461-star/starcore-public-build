package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import org.junit.Test;

public final class RankR24Test {
    static AtomNetSessionR30 restart(AtomNetSessionR30 s){
        byte[] a=s.encode();
        assertTrue(a.length<=s.serializedBoundR31());
        AtomNetSessionR30 t=AtomNetSessionR30.decode(a,StatsR27.sha256(a));
        assertArrayEquals(a,t.encode());
        return t;
    }
    static final class Data {
        final AtomInputPlanR23 plan;
        final List<AtomNetTrainerR27.Sample> rows=new ArrayList<>();
        final AtomNetSessionR30 initial;
        Data(int n)throws Exception{
            ReplayDatasetR27 d=CausalRowsR24Test.dataset(n,-1,-1,n);
            plan=AtomInputPlanR23.prepare(d,d.knownAtR31[n-1]);
            initial=AtomNetSessionR30.rankedR24(plan,737);
            assertNotEquals(AtomNetSessionR30.causal(plan,737).datasetHash,initial.datasetHash);
            for(int i=0;i<plan.rows();i++){
                ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                assertEquals(10,AtomNetRuntimeR30.appendPositionInputs(batch,plan,initial));
                for(int p=0;p<10;p++){
                    Object[] v=batch.ops.get(p).args;
                    double[] x=new double[initial.input];
                    try(DataInputStream in=new DataInputStream(new ByteArrayInputStream((byte[])v[4]))){
                        for(int j=0;j<x.length;j++)x[j]=in.readDouble();
                        assertEquals(-1,in.read());
                    }
                    rows.add(new AtomNetTrainerR27.Sample(x,(int)v[5],(int)v[6],
                            AtomNetSessionR30.eventKey((String)v[2],p+1)));
                }
                initial.cachePeriod++;initial.materializedSamples+=10;
            }
        }
        AtomNetSessionR30 ready(){
            AtomNetSessionR30 s=restart(initial);
            while(!s.ready()){
                assertTrue(s.units<2000);
                s.work(rows::get);
            }
            return restart(s);
        }
        AtomNetTrainerR27.Sample online(String issue,int pos){
            AtomNetTrainerR27.Sample q=rows.get(pos-1);
            return new AtomNetTrainerR27.Sample(q.x,q.y,q.cls,AtomNetSessionR30.eventKey(issue,pos));
        }
    }
    @Test public void evaluationPagesNeverCrossReceiptsOrCombineGradients()throws Exception{
        Data d=new Data(78);
        AtomNetSessionR30 a=restart(d.initial),b=restart(a);
        List<Integer> reference=new ArrayList<>(),actual=new ArrayList<>();
        AtomNetSessionR30.Samples rows=new AtomNetSessionR30.Samples(){
            public AtomNetTrainerR27.Sample get(int i){actual.add(i);return d.rows.get(i);}
            public void prefetch(int[] ids){
                assertTrue(ids.length>0&&ids.length<=64);
                for(int i:ids)assertTrue(i>=0&&i<d.rows.size());
            }
        };
        int singles=0,turns=0,windows=0;
        while(!a.ready()){
            String from=a.phase;
            assertEquals(from,b.phase);
            int round=a.epoch;
            if(from.startsWith("EVAL_")){
                var slow=restart(b);
                assertEquals(firstPage(a),slow.researchSliceR24(d.rows::get,()->true));
                windows++;
            }
            reference.clear();actual.clear();
            do{
                a.work(i->{reference.add(i);return d.rows.get(i);});
                singles++;
                assertTrue(singles<3000);
            }while(from.startsWith("EVAL_")&&a.phase.equals(from)&&a.epoch==round);
            do{
                long gradients=b.pretrainSamples;
                int old=b.offset;
                int n=b.researchSliceR24(rows,()->false);turns++;
                assertTrue(n>0&&n<=120);
                if(from.startsWith("EVAL_")){
                    assertEquals(gradients,b.pretrainSamples);
                    if(from.equals(b.phase)){assertEquals(120,n);assertEquals(old+n,b.offset);}
                    else assertEquals(0,b.offset);
                }else{
                    assertTrue(n<=64);
                    assertEquals(from.equals("TRAIN")?n:0,b.pretrainSamples-gradients);
                }
                if(from.startsWith("EVAL_"))b=restart(b);
            }while(from.startsWith("EVAL_")&&b.phase.equals(from)&&b.epoch==round);
            assertEquals(reference,actual);
            long actualUnits=b.units;
            b.units=a.units;
            AtomInputR24Test.same(a,b);
            b.units=actualUnits;
        }
        assertTrue(windows>=3&&turns<singles);
        assertTrue(b.consumableR31());
        System.out.println("R24_ATOM_EVAL original="+singles+" combined="+turns+" phases="+windows+" synthetic");
    }
    private static int firstPage(AtomNetSessionR30 a){
        int pending=("EVAL_TRAIN".equals(a.phase)?a.trainCount:a.selectCount)-a.offset;
        return Math.min(pending,RankSelectionR24.CONTROL_PHASE.equals(a.phase)?64/RankControlsR24.VARIANTS:64);
    }
    @Test public void contiguousEvaluationCommitsOncePerWindowWithoutCrossingAnEpoch()throws Exception{
        Data d=new Data(112);
        AtomNetSessionR30 a=restart(d.initial),b=restart(a);
        assertThrows(IllegalArgumentException.class,()->AtomNetRuntimeR30.evaluateR24(d.initial,d.rows::get,()->false));
        int pages=0,windows=0,gradients=0;
        Set<String> split=new HashSet<>();
        while(!a.ready()){
            String from=a.phase;
            assertEquals(from,b.phase);
            if(!from.startsWith("EVAL_")){
                int used=a.researchSliceR24(d.rows::get,()->false);
                assertEquals(used,b.researchSliceR24(d.rows::get,()->false));
                if(from.equals("TRAIN"))gradients++;
            }else{
                split.add(from);
                var stopped=restart(a);
                assertEquals(firstPage(a),AtomNetRuntimeR30.evaluateR24(stopped,d.rows::get,()->true));
                int old=a.offset,epoch=a.epoch;
                long trained=b.pretrainSamples;
                var order=new ArrayList<Integer>();
                var reference=new ArrayList<Integer>();
                int count=0;
                do{
                    count+=a.researchSliceR24(i->{reference.add(i);return d.rows.get(i);},()->false);
                    pages++;
                    if(from.equals(a.phase))a=restart(a);
                }while(from.equals(a.phase)&&a.epoch==epoch&&count<960);
                int n=AtomNetRuntimeR30.evaluateR24(b,i->{order.add(i);return d.rows.get(i);},()->false);
                windows++;
                assertEquals(reference,order);assertEquals(count,n);
                assertEquals(trained,b.pretrainSamples);assertTrue(n>0&&n<=960);
                assertEquals(a.receipts.size(),b.receipts.size());
                if(!from.equals(b.phase))assertEquals(1,b.receipts.size());
                else assertEquals(old+n,b.offset);
            }
            assertTrue(windows<2000&&gradients<2000);
            AtomInputR24Test.same(a,b);
            a=restart(a);b=restart(b);
        }
        assertTrue(b.consumableR31());assertTrue(pages>windows&&gradients>0);
        assertTrue(split.containsAll(Arrays.asList("EVAL_TRAIN","EVAL_SELECT",RankSelectionR24.CONTROL_PHASE)));
        System.out.println("R24_CONTIGUOUS_TEST evalPages="+pages+" publications="+windows+
                " trainGradients="+gradients+" samples="+d.rows.size()+" synthetic");
    }
    @Test public void originalInputThroughAdamSelectFallbackAndPublication()throws Exception{
        Data d=new Data(78);
        AtomNetSessionR30 a=restart(d.initial),b=restart(a);
        List<AtomNetSessionR30> candidates=new ArrayList<>();
        boolean mid=false;
        while(!a.ready()){
            if("EVAL_SELECT".equals(a.phase)&&a.offset==0)candidates.add(restart(a));
            assertTrue(a.units<2000);
            assertEquals(a.work(d.rows::get),b.work(d.rows::get));
            AtomInputR24Test.same(a,b);
            if(b.ranking.page.rows%10!=0)mid=true;
            b=restart(b);
        }
        assertTrue(mid);
        assertTrue(b.consumableR31());
        assertEquals(b.epoch,candidates.size());
        RankSelectionR24 r=b.ranking;
        assertTrue(r.selected<b.epoch);
        AtomNetSessionR30 best=candidates.get(r.selected-1),last=candidates.get(b.epoch-1);
        assertNotEquals(best.trainer.rng.state,last.trainer.rng.state);
        assertEquals(best.trainer.rng.state,b.trainer.rng.state);
        assertArrayEquals(best.order,b.order);
        assertEquals(best.lastLr*.1,b.trainer.onlineLr,0);
        assertEquals(best.step,b.trainer.net.updatesR24());
        assertArrayEquals(best.trainer.net.encode(),b.bestNet);
        assertEquals(b.selectCount/10,r.winner.cross.n);
        assertTrue(b.trainer.net.referenceHitReadoutR341());
        assertEquals(r.winner.mean(RankEvaluationR24.BASE_LL),r.winner.appliedLoss(),0);
        assertEquals(r.winner.stream,r.accepted.stream);
        byte[] w=b.trainer.net.encode();
        ModelSurfaceProviderR30.FrozenModelRef f=
            new ModelSurfaceProviderR30.FrozenModelRef(w,b.trainedThroughOrdinal(),200);
        assertEquals(RankSelectionR24.PROTOCOL,f.learningProtocol);
        assertThrows(ModelSurfaceProviderR30.Blocked.class,()->
            ModelSurfaceProviderR30.FrozenModelRef.archived(f.weightsHash,w,f.trainedThroughOrdinal,200));
        assertThrows(ModelSurfaceProviderR30.Blocked.class,()->
            ModelSurfaceProviderR30.FrozenModelRef.archived(HashingSU1.fields("R30_REPAIR_MODEL_REF_2",
                    f.weightsHash,AtomNetSessionR30.ABI,AtomNetSessionR30.LEARNING_PROTOCOL,
                    ""+f.trainedThroughOrdinal,"200"),w,f.trainedThroughOrdinal,200));
        AtomNetR27 reopened=AtomNetR27.decode(ModelSurfaceProviderR30.FrozenModelRef.archived(
                    f.modelHash,w,f.trainedThroughOrdinal,200).weights());
        double ce=0,br=0,hits=0;
        for(int i=b.trainCount;i<d.rows.size();i++){
            AtomNetTrainerR27.Sample sample=d.rows.get(i);
            AtomNetR27.Out out=reopened.forward(sample.x,null);
            assertEquals(.3,out.pHit,0);
            ce-=Math.log(out.pClass[sample.cls]);
            double real=out.pClass[sample.cls];int ahead=0;
            for(int j=0;j<10;j++){
                br+=Math.pow(out.pClass[j]-(sample.cls==j?1:0),2);
                if(out.pClass[j]>real||out.pClass[j]==real&&j<sample.cls)ahead++;
            }
            if(ahead<3)hits++;
        }
        assertEquals(ce/b.selectCount,b.best,1e-13);
        assertEquals(br/(2*b.selectCount),r.winner.mean(RankEvaluationR24.HALF_BR),1e-13);
        assertEquals(hits/b.selectCount,r.winner.mean(RankEvaluationR24.HIT),0);
        System.out.println("R24_RANK_RECEIPT "+r.last);
        // Build an independent continuation directly from the winning epoch.
        AtomNetTrainerR27 direct=best.trainer;
        direct.net.bindHitReadoutR341(r.winner.gain);direct.onlineLr=best.lastLr*.1;
        for(int i=0;i<b.trainCount;i++)direct.remember(d.rows.get(i));
        String issue="202001020100";
        for(int p=1;p<=10;p++){
            AtomNetTrainerR27.Sample sample=d.online(issue,p);
            direct.online(sample);
            b.online(sample,issue,b.observedThroughOrdinal+1,p);
            assertArrayEquals(direct.net.encode(),b.trainer.net.encode());
            AtomInputR24Test.sameGradient(direct.net.lastStep(),b.trainer.net.lastStep());
            assertEquals(direct.rng.state,b.trainer.rng.state);
            assertEquals(p==10,b.consumableR31());
            b=restart(b);
        }
        System.out.println("R24_RANK_ORIGINAL_WINNER_DERIVATION steps=10 selected="+r.selected+
                " executed="+a.epoch+" finalAdam="+b.trainer.net.updatesR24()+" hash="+StatsR27.sha256(b.trainer.net.encode()));
    }

    /** Artificial scores isolate the comparator from random training outcomes. */
    private static RankEvaluationR24 score(String caseId,int n){
        RankEvaluationR24 r=new RankEvaluationR24();
        for(int row=0;row<n;row++)for(int c=0;c<10;c++){
            String issue="202612"+(100001+row);
            double[] x=new double[11];x[c+1]=1;
            if(caseId.equals("INPUT_DRIFT")&&row==n-1)x[0]=1;
            int y=c<3?1:0;
            AtomNetTrainerR27.Sample q=new AtomNetTrainerR27.Sample(x,y,c,AtomNetSessionR30.eventKey(issue,c+1));
            AtomNetR27.Out s=new AtomNetR27.Out();
            s.pHit="NO_SIGNAL".equals(caseId)?.3:y==1?.8:.04;
            Arrays.fill(s.pClass,.1);
            switch(caseId){
                case "BINARY_ONLY":
                    Arrays.fill(s.pClass,.95/9);s.pClass[c]=.05;break;
                case "WORSE_CALIBRATION":
                    if(c<3){
                        Arrays.fill(s.pClass,.55/7);
                        Arrays.fill(s.pClass,0,3,.135);s.pClass[c]=.18;
                    }else{
                        Arrays.fill(s.pClass,.455/6);
                        Arrays.fill(s.pClass,0,3,.15);s.pClass[c]=.095;
                    }
                    break;
                case "CONTROLLED_LEARNABLE":
                    Arrays.fill(s.pClass,0);s.pClass[c]=1;break;
            }
            r.observe(q,s,x.length);
        }
        return r;
    }
    @Test public void binaryImprovementsNeverSubstituteForClassSelectionOrMoreCoverage(){
        RankEvaluationR24 no=score("NO_SIGNAL",21),b=score("BINARY_ONLY",21);
        assertTrue(no.fallback());
        assertTrue(b.fallback()); // 210 positions, only 21 actual draws
        assertTrue(b.mean(RankEvaluationR24.RAW_LL)<no.mean(RankEvaluationR24.RAW_LL));
        assertTrue(b.cross.mean>no.cross.mean);
        assertEquals("RETAIN_CLASS_CE",RankSelectionR24.verdict(no,b,false));
        assertEquals("ROLLBACK_CLASS_CE",RankSelectionR24.verdict(no,b,true));
        RankEvaluationR24 mis=score("WORSE_CALIBRATION",21);
        assertTrue(mis.cross.mean<no.cross.mean);
        assertTrue(mis.calibration()>no.calibration());
        assertEquals("RETAIN_RANK_CALIBRATION",RankSelectionR24.verdict(no,mis,false));
        RankEvaluationR24 better=score("CONTROLLED_LEARNABLE",21);
        assertEquals("SELECT_LOWER_CLASS_CE",RankSelectionR24.verdict(no,better,false));
        assertEquals("CONTINUE_RESEARCH_ONLY",RankSelectionR24.verdict(no,better,true));
        assertThrows(IllegalArgumentException.class,()->RankSelectionR24.verdict(no,score("CONTROLLED_LEARNABLE",20),false));
        assertThrows(IllegalArgumentException.class,()->RankSelectionR24.verdict(no,score("INPUT_DRIFT",21),true));
        assertEquals("RETAIN_CLASS_CE",RankSelectionR24.verdict(no,score("NO_SIGNAL",21),false));
    }
    @Test public void fullBlocksAndTailAndNoIndependentPositions(){
        RankEvaluationR24 shorter=score("BINARY_ONLY",199);
        assertTrue(shorter.fallback());
        assertFalse(score("BINARY_ONLY",200).fallback());
        RankEvaluationR24 r=score("NO_SIGNAL",721);
        assertEquals(1,r.blocks);assertEquals(721,r.gain.n);
        assertEquals(Math.log(10),r.worstLoss,1e-12);
        assertEquals(.30,r.minHit,1e-12);
        assertEquals(Math.log(10),r.blockLoss,1e-12);
        assertEquals(.45,r.mean(RankEvaluationR24.HALF_BR),1e-12);
        assertEquals(.30,r.mean(RankEvaluationR24.HIT),1e-12);
        assertTrue(r.fallback());
        assertEquals("202612100001",r.worstStart);
        assertEquals("202612100720",r.worstEnd);
        System.out.println("R24_METRICS positions=7210 periods="+r.gain.n+" blocks="+r.blocks+
            " worst="+r.worstLoss+" minHit="+r.minHit+" fallback="+r.fallback());
    }
    @Test public void replayCannotMixRankBitsSelectedEpochOrValidationRoles()throws Exception{
        Data d=new Data(45);
        AtomNetSessionR30 s=d.ready();
        int selected=s.ranking.selected;
        s.ranking.selected++;
        assertThrows(IllegalArgumentException.class,()->restart(s));
        s.ranking.selected=selected;
        s.trainer.net=new AtomNetR27(s.input,27);
        assertThrows(IllegalArgumentException.class,()->restart(s));
        AtomNetSessionR30 legacy=AtomNetSessionR30.causal(d.plan,737);
        legacy.trainer.net=AtomNetR27.decode(s.bestNet);
        assertThrows(IllegalArgumentException.class,()->restart(legacy));
        RankEvaluationR24 m=new RankEvaluationR24();
        AtomNetTrainerR27.Sample first=d.rows.get(0);
        AtomNetR27.Out out=s.trainer.net.rawR24(first.x);
        m.observe(first,out,s.input);
        assertThrows(IllegalArgumentException.class,()->m.observe(first,out,s.input));
        AtomNetTrainerR27.Sample second=d.rows.get(1);
        assertThrows(IllegalArgumentException.class,()->m.observe(
            new AtomNetTrainerR27.Sample(second.x,second.y,first.cls,second.issue),out,s.input));
        assertEquals(1,m.rows);
    }
}
