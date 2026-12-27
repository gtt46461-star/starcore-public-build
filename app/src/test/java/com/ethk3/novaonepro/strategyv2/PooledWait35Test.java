package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Development observations only. No test observation can be used by the live lane. */
public final class PooledWait35Test {
    private static WaitStudyR35 sample(int rate0,int rate1,boolean confounded){
        var w=new WaitStudyR35(640);
        // Every coordinate combination is equally represented.
        for(int h=0;h<2;h++)for(int code=0;code<64;code++)for(int k=0;k<8;k++)
            w.add(h,code,confounded?(code&1):(k<(h==0?rate0:rate1)?1:0));
        return w;
    }
    private static Map<String,Object> report(){
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("rankEligible",true);r.put("samples",1184);
        r.put(BoardDeclineR24.SCREEN,List.of(640,80,32,80,32));
        return r;
    }
    private static BoardActionStudyR24.Table screen(WaitStudyR35 w,Map<String,Object> report){
        assertNull("No interaction to attribute",w.choose());
        report.put(WaitStudyR35.KEY,w.record());
        var result=w.pooled(new int[]{80,80},new int[]{32,32},report);
        if(result!=null)report.put("question",result.record());
        return result;
    }
    @Test public void aDiffuseOpportunityCannotBeMisreportedAsAnInteractionOrAnAuthorization(){
        var r=report();
        var table=screen(sample(5,5,false),r);
        assertNotNull(table);assertEquals(58,table.law);assertTrue(table.evidence()>0);
        var reopened=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(r)));
        StringBuilder text=new StringBuilder();
        assertEquals(58,WaitStudyR35.read(text,reopened,0,1280).law);
        assertTrue(text.toString().contains("后两段"));
        assertFalse(r.containsKey("policy"));
        for(String key:new String[]{WaitStudyR35.POOL,"question",BoardDeclineR24.SCREEN}){
            var bad=new LinkedHashMap<>(reopened);
            var part=new ArrayList<Object>((List<?>)bad.get(key));
            part.set(key.equals(BoardDeclineR24.SCREEN)?2:1,31L);
            bad.put(key,part);
            assertThrows(IllegalStateException.class,()->WaitStudyR35.read(new StringBuilder(),bad,0,1280));
        }
        assertNull(screen(sample(2,2,false),report()));
        assertNull(screen(sample(7,4,false),report()));
        assertNull(screen(sample(4,4,true),report()));
        var flat=sample(4,4,false);
        assertNull(flat.pooled(new int[]{80,80},new int[]{74,74},report()));
        assertNull(flat.pooled(new int[]{23,80},new int[]{9,32},report()));
        var veto=new BoardActionStudyR24.Comparison();
        for(int i=0;i<120;i++)veto.add(i<40,i<60,i<30?1:0);
        assertFalse(BoardActionStudyR24.renew(veto,veto));
    }

    private static BoardFieldR24.Tape field(int n){
        var field=new BoardFieldR24.Tape(n);
        for(int t=0;t<n;t++){
            field.position[t]=(byte)(1+t%10);
            for(int i=0;i<10;i++)
                field.rows.matrix[t*10+i]=(char)(((7<<i)|(7>>>(10-i)))&1023);
        }
        return field;
    }
    private static int[][] labels(int n,int until){
        int[][] y=new int[n][10];
        for(int t=0;t<n;t++)for(int i=0;i<10;i++)y[t][i]=1+(i+(t<until?0:5))%10;
        return y;
    }

    @Test public void allWaitsIncludingRejectedAndReversedOnesRemainInTheOriginalDenominator(){
        int n=600;
        var source=ReplayDatasetR27.synthetic(n,814,null);
        var y=labels(n,305);var field=field(n);
        var rule=BoardTimingR24.rule(58,0,1).joint;
        var model=new BoardTimingR24(rule,source,y,field);
        int waits=0,hits=0,add=0;double peak=0.;
        for(int t=0;t<n;t++){
            model.advance(t);
            assertEquals(waits,model.pooled.n);
            assertEquals(hits,model.pooled.hits);
            assertTrue(model.pooled.peak>=peak);peak=model.pooled.peak;
            double quote=model.utility(t,.42);
            assertTrue(Double.isFinite(quote));
            boolean ref=t%3==0,ranked=t%5!=0;
            boolean act=model.accept(ranked,ref);
            if(ref)assertTrue(act);
            else{
                if(!ranked)assertFalse(act);
                if(act)add++;
                if(t>=50){waits++;if(t<305)hits++;}
            }
            if(t<100||t>=313)assertEquals(ref,act);
            assertThrows(IllegalStateException.class,()->model.accept(true,false));
        }
        assertTrue(add>0);
        assertTrue(peak>model.pooled.logRatio+StrictMath.log(4.));
        assertTrue(model.pooled.n>model.pooled.hits);
        field.holdLearning=true;
        var sealed=new BoardTimingR24(rule,source,y,field);
        for(int t=0;t<n;t++){
            sealed.advance(t);sealed.utility(t,.42);
            assertFalse(sealed.accept(true,false));
        }
        assertEquals(0,sealed.pooled.n);
    }

    @Test public void newExposureStopsWhenReferenceAlreadyFillsTheScheduledWindow(){
        int n=630;
        var d=ReplayDatasetR27.synthetic(n,716,null);
        var model=new BoardTimingR24(BoardTimingR24.rule(58,0,1).joint,d,labels(n,n),field(n));
        boolean[] taken=new boolean[n];
        int active=0,total=0,added=0;
        for(int t=0;t<n;t++){
            model.advance(t);model.utility(t,.5);
            boolean reference=t>=200&&t<430;
            boolean act=taken[t]=model.accept(true,reference);
            if(reference)assertTrue(act);
            if(t>=200&&taken[t-200])active--;
            if(act){active++;total++;}
            if(act&&!reference){
                added++;
                assertTrue(active<=SuccessiveHalvingR27.MAX_ACT*Math.min(t+1,200));
                assertTrue(total<=SuccessiveHalvingR27.MAX_ACT*(t+1));
            }
            if(t>=430&&t<500)assertFalse(act);
        }
        assertTrue(added>0);
    }

    @Test public void visibilityAndTicketConsumptionSurviveDelayAndSkipAGap(){
        var d=BoardQueueR24Test.rows(320,true,i->i==66?7*60000:i==176?9*60000:900);
        var model=new BoardTimingR24(BoardTimingR24.rule(58,0,1).joint,d,labels(d.size(),d.size()),field(d.size()));
        BoardTimingR24.Record late=null;
        for(int t=0;t<190;t++){
            model.advance(t);
            if(t==67)assertEquals(16,model.pooled.n);
            if(t==73)assertEquals(22,model.pooled.n);
            if(t==74)assertEquals(24,model.pooled.n);
            if(t==179){assertEquals(0,model.pooled.n);assertTrue(model.pending.isEmpty());}
            model.utility(t,.4);
            model.accept(true,false);
            if(t==66)late=model.pending.peek();
        }
        var ticket=late;
        assertThrows(IllegalStateException.class,()->model.pooled.settle(ticket,1));
        assertThrows(IllegalArgumentException.class,()->BoardTimingR24.rule(58,1,3));
    }

    @Test public void replayChangesDecisionsWithoutReassigningTheSiteOrK3(){
        var d=BoardFieldR24Test.moving(1370,611,5,3,2);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var child=p.withProgram(BoardTimingR24.rule(58,0,1),.30,new PolicySpecR27.Meta(
                "I13",BoardTimingR24.OP,Collections.singletonList(p.policyHash()),1,1,"WAIT_MIXTURE"));
        assertNotEquals(p.policyHash(),child.policyHash());
        assertTrue(BoardProgramR24.contract(child));
        assertTrue(BirthGateR27.candidateContract(child).ok);
        assertEquals(child.fullJson(),PolicySpecR27.parse(child.fullJson()).fullJson());
        try(var features=new FeatureCacheR27(d)){
            var ref=ReplayEvaluatorR27.run(p,features,d.draws,1.,0,d.size());
            var trial=ReplayEvaluatorR27.run(child,features,d.draws,1.,0,d.size());
            assertArrayEquals(ref.skipped,trial.skipped);assertArrayEquals(ref.hit,trial.hit);
            assertArrayEquals(ref.k3,trial.k3);assertArrayEquals(ref.pHit,trial.pHit,0.);
            assertArrayEquals(ref.physical,trial.physical);
            int added=0,base=0;
            for(int i=0;i<d.size();i++){
                if(ref.skipped[i]){
                    assertFalse(ref.act[i]);assertFalse(trial.act[i]);
                    continue;
                }
                assertEquals(ref.at(i),trial.at(i));
                if(ref.act[i]){assertTrue(trial.act[i]);base++;}
                else if(trial.act[i])added++;
            }
            System.out.println("R35_POOLED_REPLAY n="+d.size()+" reference="+base+" added="+added);
            assertTrue(base>0&&added>0);
            assertTrue(base+added<=d.size()*SuccessiveHalvingR27.MAX_ACT);
            var reopened=ReplayEvaluatorR27.run(PolicySpecR27.parse(child.fullJson()),features,d.draws,1.,0,d.size());
            assertArrayEquals(trial.act,reopened.act);assertArrayEquals(trial.k3,reopened.k3);
        }
    }

    private static Map<String,Object> study(ReplayDatasetR27 d){
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        Map<String,Object> stats=new LinkedHashMap<>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var child=BoardActionStudyR24.train(g,p);
            var row=InductionReadbackR24.row(stats.get(BoardTimingR24.KEY));
            System.out.println("R35_POOLED_TRAIN n="+d.size()+" screen="+row.get(BoardDeclineR24.SCREEN)
                    +" pooled="+row.get(WaitStudyR35.POOL)+" blocks="+row.get("blocks")+" state="+row.get("state"));
            assertEquals(child!=null,row.containsKey("policy"));
            if(child!=null){
                assertEquals(child.policyHash(),row.get("policy"));
                assertTrue(BirthGateR27.candidateContract(child).ok);
                assertEquals(List.of(p.policyHash()),child.meta.parents);
            }
            assertNull(BoardActionStudyR24.train(g,p));
            var parsed=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(stats)));
            StringBuilder body=new StringBuilder();
            BoardActionNoteR24.append(body,parsed,1,d.datasetHash);
            assertTrue(body.toString(),body.toString().contains(row.containsKey(BoardDeclineR24.KEY)?
                    "原信号命中":"原规则未选期"));
            return InductionReadbackR24.row(parsed.get(BoardTimingR24.KEY));
        }
    }
    @Test public void declineEvidenceStillHasPriorityOverWaitExperiments(){
        var decline=study(BoardFieldR24Test.moving(3900,0,5,5,2));
        assertTrue(decline.containsKey(BoardDeclineR24.KEY));
        assertFalse(decline.containsKey(WaitStudyR35.POOL));
        assertEquals("VETO",decline.get("state"));
    }

    // Inject a known response into a private synthetic permutation stream.
    // This is an adversarial branch fixture, never live evidence. Pick the
    // label only after the causal reference has issued its original ticket.
    enum Profile { GLOBAL_CYCLE, PER_GROUP, ONE_THIRD, TWO_FIFTHS }
    private static ReplayDatasetR27 injected(Profile profile,boolean persistent){
        int n=3900;
        boolean periodic=profile==Profile.GLOBAL_CYCLE;
        boolean forty=profile==Profile.TWO_FIFTHS;
        boolean lowerReference=forty||profile==Profile.ONE_THIRD;
        var d=ReplayDatasetR27.synthetic(n,184041,null);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var stream=new BoardFieldR24.Stream(p.ast,d);
        var tape=new BoardFieldR24.Tape(n);
        var selector=new ReplayEvaluatorR27.SelectorStateR31(p);
        double[] scores=new double[n*10],z=new double[10],prob=new double[10];
        int[] order=new int[10];
        int reference=0,rest=0;
        int transfer=SplitR27.of(d,null).trainTo/2;
        // A controlled persistent process (runs of eight, equal halves)
        // contrasts with anti-persistence on the identical prefix.
        int periods=0;
        int[] cells=new int[1<<BoardRowsR24.N];
        for(int t=0;t<n;t++){
            selector.beginRow(d,t);
            stream.emit(tape,d.draws,t,scores,true,false);
            if(!ReplayEvaluatorR27.logitsR24(p.ast,scores,t,z))continue;
            ReplayEvaluatorR27.softmax(z,1.,null,prob);
            ReplayEvaluatorR27.top3(prob,order);
            boolean action=selector.step(d.ordinals[t],prob[order[0]]+prob[order[1]]+prob[order[2]],prob);
            int site=tape.at(t)-1;
            int cell=BoardComplementR35.context(tape,t,site);
            boolean chosen;
            if(action)chosen=forty?(++reference*2%5<2):(++reference%(lowerReference?3:2)==0);
            else if(persistent&&t>=transfer)chosen=periods++%16<8;
            else if(periodic||cell<0)chosen=++rest%3!=0;
            else chosen=++cells[cell]%(lowerReference?2:3)!=0;
            int[] y=d.draws[t];
            int i=site;
            while((y[i]-1==order[0]||y[i]-1==order[1]||y[i]-1==order[2])!=chosen)i=(i+1)%10;
            int v=y[site];y[site]=y[i];y[i]=v;
        }
        return d.withDraws(d.draws);
    }

    @Test public void relativeImprovementStillFailsBelowTheAbsoluteFloor(){
        var r=study(injected(Profile.ONE_THIRD,false));
        assertEquals("NOMINATED",((List<?>)r.get(WaitStudyR35.POOL)).get(4));
        assertFalse((Boolean)r.get("formal"));
        assertFalse((Boolean)r.get("independent"));
        assertEquals("VETO",r.get("state"));
        assertFalse(r.containsKey("policy"));
        var continued=study(injected(Profile.ONE_THIRD,true));
        for(String key:List.of("question","code",WaitStudyR35.POOL,"tested"))
            assertEquals(key,JsonR27.write(r.get(key)),JsonR27.write(continued.get(key)));
        // Both blocks improve, yet the last block misses the absolute floor.
        assertEquals("VETO",continued.get("state"));
        assertFalse(continued.containsKey("policy"));
        var ends=(List<?>)continued.get("blocks");
        for(Object block:ends)assertTrue((Boolean)((List<?>)block).get(8));
        List<?> last=(List<?>)ends.get(1);
        assertTrue(((Number)last.get(4)).longValue()*100<((Number)last.get(3)).longValue()*WinEnvelopeR24.MIN);
        assertFalse((Boolean)continued.get("formal"));
        assertFalse((Boolean)continued.get("independent"));
    }

    @Test public void anAboveFloorControlStillRequiresBothTrainComparisons(){
        for(boolean persistent:new boolean[]{false,true}){
            var r=study(injected(Profile.TWO_FIFTHS,persistent));
            assertEquals("NOMINATED",((List<?>)r.get(WaitStudyR35.POOL)).get(4));
            assertFalse((Boolean)r.get("formal"));
            assertFalse((Boolean)r.get("independent"));
            if(persistent){
                assertEquals("PROPOSED",r.get("state"));
                assertEquals(r.get("tested"),r.get("policy"));
            }else assertEquals("VETO",r.get("state"));
        }
    }

    @Test public void anAggregateCycleCannotHideContextDispersion(){
        var rejected=study(injected(Profile.GLOBAL_CYCLE,false));
        assertEquals("HETEROGENEOUS",((List<?>)rejected.get(WaitStudyR35.POOL)).get(4));
        assertEquals("VETO",rejected.get("state"));
    }

    @Test public void studyUsesOnlyTheFirstTwoTrainBlocksToNominateAndRebuildsItsProof(){
        var d=injected(Profile.PER_GROUP,false);
        var trial=study(d);
        assertEquals("NOMINATED",((List<?>)trial.get(WaitStudyR35.POOL)).get(4));
        var cuts=(List<?>)trial.get("cuts");
        int change=((Number)cuts.get(1)).intValue();
        int[][] newRows=d.draws.clone();
        for(int t=change;t<d.size();t++)newRows[t]=d.draws[(t+103*t+17)%d.size()].clone();
        var failed=study(d.withDraws(newRows));
        for(String k:List.of("question","code",WaitStudyR35.POOL,"tested"))
            assertEquals(k,JsonR27.write(trial.get(k)),JsonR27.write(failed.get(k)));
        assertEquals("VETO",failed.get("state"));assertFalse(failed.containsKey("policy"));
        assertNotEquals(failed.get("blocks"),trial.get("blocks"));
    }
}
