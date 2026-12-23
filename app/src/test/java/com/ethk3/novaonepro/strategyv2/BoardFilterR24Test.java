package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFilterR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.rule;

/** Constructed sequences for software invariants only. */
public final class BoardFilterR24Test {
    static int[][] observations(BoardFieldR24.Tape board,int cut){
        int n=board.position.length;
        int[][] y=new int[n][10];
        for(int t=0;t<n;t++){
            int selected=t%10;
            board.position[t]=(byte)(selected+1);
            int state=t%4;
            for(int j=0;j<10;j++){
                int mask=(7<<j)|(7>>>(10-j));
                int context=state^((j-selected+10)%10&3);
                board.rows.matrix[t*10+j]=(char)((mask&1023)|(context<<10));
                y[t][j]=1+(j+5)%10;
            }
            if((state==0||state==3)^(t>=cut)){
                int other=(selected+5)%10;
                y[t][selected]=selected+1;y[t][other]=other+1;
            }
        }
        return y;
    }
    @Test public void projectionMatchesACompleteEnumerationOfEveryTwoSiteMarginal(){
        var board=new BoardFieldR24.Tape(32);
        observations(board,16);
        var rng=new Random(3647);
        var masks=new int[]{7,14,49,140,448,770,832};
        for(int t=0;t<32;t++){
            for(int j=0;j<K;j++)board.rows.matrix[t*K+j]=(char)(t==0?7:masks[rng.nextInt(masks.length)]);
            var q=new Issued();
            encode(q,board,t,0,1,.32,false);
            double common=0.,cross=0.;
            int selected=board.at(t)-1;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int count=0,hit=0;
                for(int a=0;a<K;a++)for(int b=0;b<K;b++)if((a==b)==(i==j)){
                    count++;
                    if((board.rows.members(t,i)&(1<<a))!=0&&(board.rows.members(t,j)&(1<<b))!=0)hit++;
                }
                double cov=hit/(double)count-.09;
                common+=cov/100.;if(i==selected)cross+=cov/10.;
            }
            assertEquals(common,q.common*q.common,1.e-13);
            assertEquals(cross,q.loading*common,1.e-13);
            assertEquals(.21,q.loading*q.loading*common+q.residual*q.residual,1.e-13);
            if(t==0){assertEquals(0.,q.common,0.);assertEquals(0.,q.loading,0.);}
        }
    }
    @Test public void aReversalChangesThePredictedOrderUsingOnlyPreviousResults(){
        int n=1250,cut=610;
        var board=new BoardFieldR24.Tape(n);
        int[][] labels=observations(board,cut);
        var d=ReplayDatasetR27.synthetic(n,743,null).withDraws(labels);
        var gate=new BoardTimingR24(rule(KIND,0,1).joint,d,d.draws,board);
        int prior=0,after=0,acts=0;
        for(int t=0;t<n;t++){
            gate.advance(t);
            double value=gate.utility(t,.30);boolean action=gate.accept(value>=.35,t%4==2);
            if(action)acts++;
            if(t==cut)assertTrue(value<.30);
            boolean truth=(t%4==0||t%4==3)^(t>=cut);
            if(truth==(value>=.35)){
                if(t>=cut-200&&t<cut)prior++;
                if(t>=n-200)after++;
            }
            assertEquals(t,gate.learned);
            assertEquals(1.,Arrays.stream(gate.ownership).sum(),1.e-12);
        }
        assertTrue(prior+" / "+after,prior>180&&after>180);
        assertTrue("did not change an action",acts>0);
        assertThrows(IllegalStateException.class,()->gate.accept(true,true));
        for(var m:gate.filter.models)for(var s:List.of(m.common,m.extra))for(int i=0;i<D;i++){
            assertTrue(s.p[i*D+i]>0.);
            for(int j=0;j<D;j++)assertEquals(s.p[i*D+j],s.p[j*D+i],0.);
        }
    }
    @Test public void delayAndGapDoNotReassignAnOutcome(){
        var d=BoardQueueR24Test.rows(370,true,i->i==36?7*60_000:i==176?9*60_000:900);
        var tape=new BoardFieldR24.Tape(d.size());var y=observations(tape,200);
        var model=new BoardTimingR24(rule(KIND,0,1).joint,d,y,tape);
        BoardTimingR24.Record late=null;
        for(int t=0;t<210;t++){
            model.advance(t);
            if(t==37)assertEquals(36,model.learned);
            if(t==43)assertEquals(42,model.learned);
            if(t==44){assertEquals(44,model.learned);assertNull(late.filter);}
            if(t==179){assertEquals(0,model.learned);assertTrue(model.pending.isEmpty());}
            model.utility(t,.3);model.accept(true,false);
            if(t==36)late=model.pending.peek();
        }
        var duplicate=late;
        assertThrows(IllegalStateException.class,()->model.filter.settle(model,duplicate,215));
    }
    @Test public void disagreementBetweenPeriodsDoesNotTrainOnTheSecondValidationBlock(){
        var tape=new BoardFieldR24.Tape(320);
        var y=observations(tape,160);
        var drift=new BoardDeclineR24(160);
        for(int t=0;t<320;t++)drift.observe(tape,t,y[t],t%4==0);
        var q=drift.choose();
        assertNotNull(q);assertEquals(KIND,q.law);
        assertEquals(0,q.a);assertEquals(1,q.b);
        assertArrayEquals(new int[]{40,40},drift.acts);
        assertArrayEquals(new int[]{40,0},drift.hits);
        var record=new LinkedHashMap<String,Object>();
        String parent=StatsR27.sha256("parent"),candidate=StatsR27.sha256("candidate"),x=StatsR27.sha256("input");
        record.put("abi",BoardActionStudyR24.VERSION);record.put("dataset",x);
        record.put("generation",1);record.put("positions",1023);record.put("family","I13");
        record.put("scope","H_TRAIN");record.put("formal",false);record.put("independent",false);
        record.put("parent",parent);record.put("tested",candidate);record.put("policy",candidate);
        record.put("state","PROPOSED");record.put("samples",320);record.put("rankEligible",true);
        record.put("cuts",List.of(0,320,520,720));record.put("question",q.record());
        record.put("code",rule(KIND,q.a,q.b).code());record.put(BoardDeclineR24.KEY,drift.receipt());
        record.put("blocks",List.of(BoardRenewalR24Test.sample(36,25).record(),BoardRenewalR24Test.sample(35,23).record()));
        Map<String,Object> doc=Map.of(BoardTimingR24.KEY,record);
        var text=new StringBuilder();
        BoardActionNoteR24.append(text,PruneLinkR24.decode(JsonR27.write(doc)),1,x);
        assertTrue(text.toString(),text.toString().contains(LABEL)&&text.toString().contains("40/40 → 0/40"));
        drift.second.n[0]++;
        assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),doc,1,x));
        assertFalse(BoardDeclineR24.degraded(100,34,100,30));
        assertFalse(BoardDeclineR24.degraded(100,39,100,37));
        assertTrue(BoardDeclineR24.degraded(100,39,100,36));
    }
    @Test public void childHasItsOwnExecutableIdentityAndCannotMoveCreditBetweenPositions(){
        int n=1050,cut=715;
        var d=BoardFieldR24Test.moving(n,515,1,7,6);
        var parent=BoardFieldR24Test.contract(TRANSPORT,1,2);
        var child=BoardTimingR24Test.child(parent,KIND);
        assertEquals(COST,child.program.setCost());assertTrue(child.program.describe().contains(LABEL));
        assertTrue(BirthGateR27.candidateContract(child).ok);
        assertEquals(child.fullJson(),PolicySpecR27.parse(child.fullJson()).fullJson());
        assertNotEquals(BoardTimingR24Test.child(parent,BoardRenewalR24.KIND).policyHash(),child.policyHash());
        int[][] y=d.draws.clone();for(int j=cut;j<n;j++)y[j]=d.draws[(j+13)%n].clone();
        var e=d.withDraws(y);
        try(var f=new FeatureCacheR27(d);var g=new FeatureCacheR27(e)){
            var a=ReplayEvaluatorR27.run(parent,f,d.draws,1.,0,n);
            var b=ReplayEvaluatorR27.run(child,f,d.draws,1.,0,n);
            var c=ReplayEvaluatorR27.run(child,g,e.draws,1.,0,n);
            assertArrayEquals(a.k3,b.k3);assertArrayEquals(a.physical,b.physical);
            assertArrayEquals(a.pHit,b.pHit,0.);assertArrayEquals(a.hit,b.hit);
            assertArrayEquals(a.skipped,b.skipped);
            assertFalse(b.skipped[cut]);
            for(int i=0;i<=cut;i++){
                assertEquals(b.act[i],c.act[i]);assertEquals(b.physical[i],c.physical[i]);
                for(int j=0;j<3;j++)assertEquals(b.k3[3*i+j],c.k3[3*i+j]);
            }
            assertNotEquals(Arrays.toString(a.act),Arrays.toString(b.act));
        }
    }
    @Test public void absoluteQualityAppliesEvenToAnOlderRuleKindAndOldProofStillReads(){
        var record=new LinkedHashMap<String,Object>();
        String parent=StatsR27.sha256("old"),candidate=StatsR27.sha256("child"),x=StatsR27.sha256("src");
        record.put("abi",BoardActionStudyR24.LEGACY);record.put("dataset",x);
        record.put("generation",1);record.put("positions",1023);record.put("family","I13");
        record.put("scope","H_TRAIN");record.put("formal",false);record.put("independent",false);
        record.put("parent",parent);record.put("tested",candidate);record.put("policy",candidate);
        record.put("state","PROPOSED");record.put("samples",724);record.put("rankEligible",true);
        record.put("cuts",List.of(0,777,2573,2950));record.put("code",rule(BoardOpportunityR24.KIND,0,5).code());
        record.put("blocks",List.of(List.of(561,93,32,66,27,59,86,31,true),List.of(361,97,29,41,13,22,78,8,true)));
        Map<String,Object> doc=Map.of(BoardTimingR24.KEY,record);
        var old=new StringBuilder();
        BoardActionNoteR24.append(old,doc,1,x);
        assertTrue(old.toString().contains("旧版记录"));
        record.put("abi",BoardActionStudyR24.VERSION);
        assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),doc,1,x));
        record.remove("policy");record.put("state","VETO");
        record.put(BoardDeclineR24.SCREEN,List.of(389,100,32,87,30));
        var text=new StringBuilder();
        BoardActionNoteR24.append(text,doc,1,x);
        assertTrue(text.toString(),text.toString().contains("起段未达")&&text.toString().contains("31.71%")
                &&text.toString().contains("9.20 个百分点")&&text.toString().contains("未提交"));
        record.put(BoardDeclineR24.SCREEN,List.of(389,100,101,87,30));
        assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),doc,1,x));
    }
    @Test public void discoveryRespondsToAPlantedLossBeforeTheTwoVetoBlocks(){
        int n=3200;
        var raw=ReplayDatasetR27.synthetic(n,18352,null);
        int cut=SplitR27.of(raw,null).trainTo/4;
        var base=BoardFieldR24Test.moving(n,cut,4,6,7);
        int[][] drawn=raw.draws.clone();
        System.arraycopy(base.draws,0,drawn,0,cut);
        var d=raw.withDraws(drawn);
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        var stat=BoardActionStudyR24Test.input(d,p);
        var m=PruneLinkR24.map(stat.get(BoardTimingR24.KEY));
        assertTrue(JsonR27.write(m),m.containsKey(BoardDeclineR24.KEY));
        assertEquals(KIND,RuleProgramR24.parse(m.get("code")).joint.kind);
        assertFalse(m.containsKey(BoardDeclineR24.SCREEN));
    }
    @Test public void wholeNeuralRulesUseOnePublicationOrAbort(){
        var d=ReplayDatasetR27.synthetic(1190,1281,null);
        var p=BoardNeuralR24Test.issue(BoardNeuralR24Test.SEED);
        var q=BoardTimingR24Test.child(p,KIND);
        var rows=new HashMap<Long,ModelSurfaceProviderR30.Surface>();
        var s=SplitR27.of(d,null);
        for(int t=1;t<s.trainTo;t++)BoardNeuralR24Test.add(rows,d,t);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null)){
            BoardNeuralR24Test.load(f,rows);
            assertThrows(IllegalArgumentException.class,()->new ReplayEvaluatorR27.RulePassR24(c,p,1.,false));
            try(var r=new ReplayEvaluatorR27.RulePassR24(c,p,1.,true)){
                var old=r.apply(p);var test=r.apply(q);
                assertTrue(r.fieldRows().scored>0);
                assertArrayEquals(old.physical,test.physical);assertArrayEquals(old.k3,test.k3);
                f.bindModelSurfaces(null);
                assertThrows(ModelSurfaceProviderR30.Blocked.class,()->r.apply(q));
                assertThrows(ModelSurfaceProviderR30.Blocked.class,r::fieldRows);
            }
            BoardNeuralR24Test.load(f,rows);
            var stats=new LinkedHashMap<String,Object>();
            var growth=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            BoardActionStudyR24.train(growth,p);
            var trial=PruneLinkR24.map(stats.get(BoardTimingR24.KEY));
            assertTrue(((Number)trial.get("samples")).intValue()>0);
        }
    }
}
