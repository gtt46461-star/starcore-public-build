package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;

public final class BoardTimingR24Test {
    static PolicySpecR27 child(PolicySpecR27 p,int k){
        return p.withProgram(rule(k,1,3),.30,new PolicySpecR27.Meta("I13",OP,
                Collections.singletonList(p.policyHash()),1,1,"TEST"));
    }
    @Test public void jointRuleCannotBeAttachedToASingleRowOrAnUnboundSelector(){
        var parent=BoardFieldR24Test.contract(TRANSPORT,0,1);
        Set<String> ids=new HashSet<>();
        for(int k=0;k<3;k++){
            var p=child(parent,k);
            assertTrue(BoardProgramR24.contract(p));assertTrue(ids.add(p.policyHash()));
            assertNotEquals(p.policyHash(),parent.policyHash());
            assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
            assertTrue(BirthGateR27.candidateContract(p).ok);
            assertFalse(BoardProgramR24.contract(p.withSelector(2,p.rule,0,p.rate,p.meta)));
            assertFalse(BoardProgramR24.contract(p.withAst(PolicyAstR27.leaf("lag",3),p.meta)));
            assertFalse(BoardProgramR24.contract(parent.withProgram(RuleProgramR24.golden(),.3,p.meta)));
            assertThrows(IllegalStateException.class,()->p.program.choose(new double[256]));
            assertThrows(IllegalStateException.class,()->new ReplayEvaluatorR27.SelectorStateR31(p).step(1,.4));
        }
        assertThrows(IllegalArgumentException.class,()->rule(3,1,2));
        assertThrows(IllegalArgumentException.class,()->rule(2,1,1));
        assertThrows(IllegalArgumentException.class,()->rule(1,0,6));
        assertThrows(IllegalArgumentException.class,()->RuleProgramR24.parse(Arrays.asList(TAG,1,0,3,0)));
    }
    @Test public void noParentScoreIsRewrittenAndMasksCanDiverge(){
        var d=BoardFieldR24Test.moving(1370,611,5,3,2);
        // The second portion loses its planted correspondence.
        var flat=ReplayDatasetR27.synthetic(d.size(),874,null);
        var changed=d.draws.clone();
        for(int i=851;i<d.size();i++)changed[i]=flat.draws[i].clone();
        d=d.withDraws(changed);
        var base=BoardFieldR24Test.contract(TRANSPORT,0,0);
        try(var f=new FeatureCacheR27(d)){
            var ref=ReplayEvaluatorR27.run(base,f,d.draws,1.,0,d.size());
            Set<String> actions=new HashSet<>();
            for(int k=0;k<3;k++){
                var p=child(base,k);
                var gate=new BirthGateR27(f,SplitR27.of(d,null).trainTo).checkCandidate(p);
                assertTrue(gate.detail,gate.ok);
                var t=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
                assertArrayEquals(ref.skipped,t.skipped);assertArrayEquals(ref.pHit,t.pHit,0.);
                assertArrayEquals(ref.k3,t.k3);assertArrayEquals(ref.hit,t.hit);
                assertTrue(actions.add(Arrays.toString(t.act)));
                int changes=0,active=0,lost=0;
                for(int i=0;i<d.size();i++){
                    if(t.skipped[i])continue;
                    assertEquals(ref.at(i),t.at(i));
                    if(k==CONTEXT)assertTrue(!t.act[i]||ref.act[i]);
                    if(t.act[i]!=ref.act[i])changes++;
                    if(t.act[i])active++;else lost++;
                }
                String trace="RULE "+k+" diff="+changes+" active="+active+" skipped="+lost;
                System.out.println(trace);
                assertTrue(trace,changes>0);assertTrue(trace,active>0&&lost>0);
                assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).recipe.contains(p.program.describe()));
            }
        }
    }
    @Test public void delayedFeedbackCountsOneOpeningAndCannotLearnFromTheTarget(){
        var d=CausalRowsR24Test.dataset(220,175,95,220);
        var tape=new BoardFieldR24.Tape(d.size());
        int[] masks={7,14,28,56,112,224,448,896,769,515};
        double[] flat=new double[100];Arrays.fill(flat,.1);
        for(int i=0;i<d.size();i++){
            tape.position[i]=(byte)(i%10+1);tape.rows.capture(i,flat,masks);
        }
        var logic=new BoardTimingR24(rule(CHANGE,2,4).joint,d,d.draws,tape);
        for(int i=0;i<180;i++){
            logic.advance(i);
            if(i==95||i==96)assertEquals(95,logic.learned);
            if(i==97)assertEquals(97,logic.learned);
            if(i==174)assertEquals(174,logic.learned);
            if(i==175)assertEquals(0,logic.learned);
            if(i==179)assertEquals(4,logic.learned);
            double c=logic.utility(i,.30);assertTrue(c>=0&&c<=1);
            assertTrue(logic.learned<=i);
        }
        assertThrows(IllegalArgumentException.class,()->logic.utility(179,.30));
    }
    @Test public void chronologyAndAllTenOriginalChoicesSurviveAShift(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(all,0,n,n-5,-1);
        var e=subset(all,1,n+1,n-5,-1);
        var p=child(BoardFieldR24Test.contract(TRANSPORT,1,2),CHANGE);
        try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
            assertEquals(n-1,owner.stage(n-1,()->false));owner.bind(e,after,"abi|1");
            BoardFieldR24.Frame[] hot={null},cold={null};
            var a=ReplayEvaluatorR27.predictNext(p,after,1.,owner,null,hot);
            var b=ReplayEvaluatorR27.predictNext(p,after,1.,null,null,cold);
            assertArrayEquals(b,a,0.);assertEquals(15,a.length);assertNotNull(hot[0]);
            assertArrayEquals(BoardOriginalR24.pack(cold[0]),BoardOriginalR24.pack(hot[0]));
            assertEquals(n-1,stat(owner,"consumedRows"));
        }
    }
    @Test public void frozenMissesDislodgeLongMemoryWithoutChangingThePast(){
        int cut=500;
        var src=ReplayDatasetR27.synthetic(900,418,null);
        int[][] picks=new int[src.size()][10];
        for(int t=0;t<src.size();t++)for(int i=0;i<10;i++)picks[t][i]=(i+(t<cut?0:5))%10+1;
        var d=src.withDraws(picks);
        var tape=new BoardFieldR24.Tape(d.size());
        double[] flat=new double[100];Arrays.fill(flat,.1);
        int[] masks={7,14,28,56,112,224,448,896,769,515};
        var gate=new BoardTimingR24(rule(CONTEXT,2,3).joint,d,d.draws,tape);
        double before=0.,early=0.;int first=-1;
        for(int t=0;t<d.size();t++){
            tape.position[t]=1;tape.rows.capture(t,flat,masks);
            gate.advance(t);gate.utility(t,.30);
            if(t==cut){before=gate.predicted;assertTrue(gate.accept(true,true));}
            if(t==cut+32)early=gate.predicted;
            if(t>cut&&first<0&&!gate.accept(true,true))first=t-cut;
            assertEquals(t,gate.learned);
            assertEquals(1.,Arrays.stream(gate.ownership).sum(),1e-12);
        }
        System.out.println("CONTROLLED_TRANSFER before="+before+" after32="+early+" firstVeto="+first);
        assertTrue(before>.7&&early<before);assertTrue(first>0&&first<100);
        assertFalse(gate.accept(true,true));
    }
    @Test public void noActionChangesWhenThisOrAFutureResultIsReplaced(){
        int cut=615;
        var d=BoardFieldR24Test.moving(811,453,7,4,1);
        var rows=d.draws.clone();
        for(int j=cut;j<d.size();j++)rows[j]=d.draws[(j+14)%d.size()].clone();
        var alt=d.withDraws(rows);
        for(int k=0;k<3;k++){
            var p=child(BoardFieldR24Test.contract(COMPATIBLE,1,3),k);
            try(var f=new FeatureCacheR27(d);var g=new FeatureCacheR27(alt)){
                var a=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
                var b=ReplayEvaluatorR27.run(p,g,alt.draws,1.,0,d.size());
                assertFalse(a.skipped[cut]);
                for(int j=0;j<=cut;j++){
                    assertEquals(a.act[j],b.act[j]);assertEquals(a.pHit[j],b.pHit[j],0.);
                    assertEquals(a.skipped[j],b.skipped[j]);
                    if(!a.skipped[j])assertEquals(a.at(j),b.at(j));
                }
            }
        }
    }
}
