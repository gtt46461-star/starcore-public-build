package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageProgramsR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class BoardBlendR24Test {
    static PolicySpecR27 arm(int slot){
        Node a=slot==0?leaf(BoardPreferenceR24.OP,1,4,BoardPreferenceR24.code(0,1,5,2)):
                slot==1?leaf(BoardSequenceR24.PATH,2,1):leaf(EXCHANGE,0,3);
        return policy(a,IdeaFamilyR27.meta("I04","GENERATE",0,slot,"test"));
    }
    static PolicySpecR27 mix(){
        var a=arm(0);var b=arm(1);
        return policy(BoardBlendR24.contest(a.ast,b.ast),IdeaFamilyR27.meta("I11",BoardGrowthR24.COMBINE,1,393,"fixture",a.policyHash(),b.policyHash()));
    }
    @Test public void symmetricParentsHaveOneExecutableAndEveryRoleCanBeRebuilt(){
        var p=mix();var a=arm(0);var b=arm(1);
        assertEquals(p.ast,BoardBlendR24.contest(b.ast,a.ast));
        assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
        assertTrue(PolicyContractR30.violations(p).toString(),PolicyContractR30.violations(p).isEmpty());
        var first=new Program(a,1);var second=new Program(b,1);
        var g=new LineageProgramsR24(new Program(p,1),List.of(first,second),first,null,null);
        var restored=reopen(LineageProgramsR24Test.copy(g.document()));
        assertEquals(first.key,restored.roles.get("REMOVE_1"));
        assertEquals(second.key,restored.roles.get("REMOVE_0"));
        var fixed=restored.unique.get(restored.roles.get(BASELINE));
        assertTrue(PolicyContractR30.controlOnly(fixed.spec));
        assertNotEquals(p.policyHash(),fixed.spec.policyHash());
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(new Program(p,1),List.of(second,first),first,null,null));
        var forged=p.withAst(BoardBlendR24.contest(a.ast,arm(2).ast),p.meta);
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(new Program(forged,1),List.of(first,second),first,null,null));
        assertThrows(IllegalArgumentException.class,()->BoardBlendR24.join(p.ast,a.ast,true));
        assertThrows(IllegalArgumentException.class,()->BoardBlendR24.join(a.ast,underlying(a.ast),true));
        assertThrows(IllegalArgumentException.class,()->new Program(a,1.1));
        for(int j=0;j<BoardBlendR24.WIDTH;j++){
            int[] bad=p.ast.ints.clone();bad[j]=-1;
            assertFalse(valid(leaf(BoardBlendR24.OP,bad)));
        }
    }
    @Test public void blendAndStructuralMutationAreTrainedWithNoBorrowedCredit(){
        var d=BoardFieldR24Test.moving(1350,841,4,6,8);
        var r=new StatsR27.SplitMix(1052);
        var a=arm(0);var b=arm(1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var study=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            var child=study.join(List.of(a,b),r);assertNotNull(child);
            assertTrue(BoardBlendR24.blend(child.ast));assertEquals(mix().policyHash(),child.policyHash());
            study.bind(List.of(child));
            assertEquals(child.policyHash(),study.trials.get(0).get("policy"));
            assertEquals(8,((List<?>)study.trials.get(0).get("brierTotals_ABEqualMix")).size());
            assertEquals((long)c.split.trainSize()*3*WORK,study.trials.get(0).get("units"));
            assertNull(study.join(List.of(a,b),r));
            var later=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),2,new LinkedHashMap<>());
            var changed=later.create(r,child,null);assertNotNull(changed);
            assertEquals(List.of(child.policyHash()),changed.meta.parents);
            assertNotEquals(child.policyHash(),changed.policyHash());
            var group=new LineageProgramsR24(new Program(changed,1),List.of(new Program(child,1)),new Program(a,1),null,null);
            assertEquals(group.roles,reopen(LineageProgramsR24Test.copy(group.document())).roles);
            for(var x:List.of(child,changed)){
                var run=FormulaExecutionR24.evaluate(c,x);
                var measured=FormulaExecutionR24.measure(c,x,x.meta.generation,run.trace);
                assertTrue(measured.trained());assertTrue(measured.used());assertTrue(measured.changed>0);
            }
        }
    }
    @Test public void auditRejectsAmbiguousCoordinatesAndRebuildsBothDistinctDonors(){
        var a=arm(0);var b=arm(1);
        var n=leaf(RELATION,extend(a.ast.ints[0],2),b.ast.ints[1]);
        var c=policy(n,IdeaFamilyR27.meta("I04",BoardGrowthR24.JOIN,1,1,"test cross",a.policyHash(),b.policyHash()));
        var left=new Program(a,1);var right=new Program(b,1);
        var group=new LineageProgramsR24(new Program(c,1),List.of(left,right),left,null,null);
        var stored=reopen(LineageProgramsR24Test.copy(group.document()));
        assertNotEquals(stored.roles.get("REMOVE_0"),stored.roles.get("REMOVE_1"));
        assertNotEquals(stored.roles.get(BASELINE),stored.roles.get(CHILD));
        assertNull(BoardBlendR24.reductions(n,a.ast,a.ast));
        var arbitrary=c.withAst(leaf(RELATION,21,20),c.meta);
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(new Program(arbitrary,1),List.of(left,right),left,null,null));
    }
    @Test public void ifObservedOutcomesSwitchTheLearnedMixtureCanMoveAgainstItsPrior(){
        var d=BoardFieldR24Test.moving(240,133,4,6,8);
        var stream=new Stream(BoardBlendR24.join(arm(0).ast,arm(1).ast,true),d);var x=stream.fusion;
        var left=new Ticket();var right=new Ticket();var held=new Ticket();
        int[] hitA=new int[K],hitB=new int[K];
        for(int i=0;i<K;i++){
            hitA[i]=i+1;hitB[i]=1+(i+3)%K;
            for(int j=0;j<K;j++){
                x.a.p[i*K+j]=i==j?.55:.05;
                x.b.p[i*K+j]=(i+3)%K==j?.55:.05;
            }
            left.masks[i]=top(x.a.p,i*K);right.masks[i]=top(x.b.p,i*K);
            x.a.rank[i]=left.mass[i]=mass(x.a.p,i*K,left.masks[i]);
            x.b.rank[i]=right.mass[i]=mass(x.b.p,i*K,right.masks[i]);
        }
        x.score(stream,held,left,right,0);
        assertEquals(.3,stream.p[0],1e-12);
        for(int t=1;t<130;t++){
            for(var f:x.fits)f.clock();
            x.learn(held,t<=30?hitA:hitB,t);
            x.score(stream,held,left,right,t);
            if(t==30)assertTrue(stream.p[0]>.5);
        }
        assertTrue(stream.p[3]>.5);
        var rival=new Stream(BoardBlendR24.equal(stream.node),d);
        for(int i=0;i<CELL;i++){rival.fusion.a.p[i]=x.a.p[i];rival.fusion.b.p[i]=x.b.p[i];}
        rival.fusion.score(rival,held,left,right,1);rival.fusion.learn(held,hitB,2);
        rival.fusion.score(rival,held,left,right,2);
        assertEquals(.3,rival.p[3],1e-12);
    }
    @Test public void replacingTheFutureOrDelayingAResultCannotChangeAnIssuedFrame(){
        var schedule=CausalRowsR24Test.dataset(620,300,440,620);
        int cutoff=288;
        // Exact cyclic shifts give ten equivalent forecasts. The selector
        // must abstain instead of silently preferring the first position.
        var equal=new Stream(mix().ast,schedule).run(schedule.draws,cutoff+1,new double[6200],false);
        assertNull(equal.last);assertEquals(0,equal.at(cutoff));
        // Keep exactly the same gap and disclosure clocks. Unequal evidence
        // now yields a non-empty frame on which to test future replacement.
        var d=schedule.withDraws(BoardFieldR24Test.moving(620,304,4,7,2).draws);
        var changed=d.draws.clone();
        for(int t=cutoff;t<d.size();t++)changed[t]=d.draws[(t+149)%d.size()].clone();
        var p=mix();double[] s=new double[10*d.size()],z=s.clone();
        var a=new Stream(p.ast,d).run(d.draws,cutoff+1,s,false);
        var b=new Stream(p.ast,d.withDraws(changed)).run(changed,cutoff+1,z,false);
        assertNotNull(a.last);
        assertArrayEquals(BoardOriginalR24.pack(a.last),BoardOriginalR24.pack(b.last));
        assertArrayEquals(s,z,0.);
        var hot=new Stream(p.ast,d);
        for(int i=0;i<441;i++)hot.advance(d.draws,i,true);
        int before=hot.receipts;
        assertNull(hot.advance(d.draws,441,true));
        assertNotNull(hot.advance(d.draws,442,true));
        assertTrue(hot.receipts>=before);
    }
}
