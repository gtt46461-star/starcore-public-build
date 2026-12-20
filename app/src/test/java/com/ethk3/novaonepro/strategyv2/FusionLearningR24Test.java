package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.LineageProgramsR24.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24Test.*;

public final class FusionLearningR24Test {
    private static PolicySpecR27 matrix(){
        return new PolicySpecR27(leaf(ReceiptMatrixR24.TRANSITION,2),1,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                .3,1,false,0,0,IdeaFamilyR27.meta("I03","GENERATE",0,52,"conditional source"));
    }
    @Test public void intrinsicAndOuterLearnersUseTheirOwnRealStateInTenPairedArms(){
        var data=relational(2100,22,false,1200);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var a=spec(path(TrajectoryTreeR24.OFFSET));
            for(PolicySpecR27 b:Arrays.asList(matrix(),BranchTrialR24Test.signalParent(1))){
                assertTrue(BranchScheduleR24.canStudy(a,b,1,6));
                var child=FusionOpsR27.pairedR24(a,b,1,1,"sub",793,1);
                assertNotNull(child);assertTrue(BranchUpdateR24.complete(child));
                assertEquals(BranchUpdateR24.STATE,child.ast.kids[0].op);
                assertTrue(BirthGateR27.candidateContract(child).ok);
                assertEquals(child.fullJson(),PolicySpecR27.parse(child.fullJson()).fullJson());
                var trial=BranchTrialR24.compare(child,a,b,c);
                assertEquals(10,trial.comparisons.size());assertEquals(false,trial.receipt.get("qualification"));
                var source=c.selectTrace(a,1);
                double[] live=eval(child.ast.kids[0],f,1);
                double[] stopped=eval(BranchUpdateR24.branch(a,1,false),f,1);
                int changes=0;
                for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
                    if(source.skipped[t])continue;
                    int digit=data.draws[t][0]-1;
                    assertEquals(source.pActual[t],live[t*10+digit],0);
                    if(Math.abs(live[t*10+digit]-stopped[t*10+digit])>1.e-8)changes++;
                }
                assertTrue(changes>100);
                var p=new Program(a,1);var q=new Program(b,1);
                var parents=Arrays.asList(p,q);
                var line=new LineageProgramsR24(new Program(child,1),parents,p,q,p);
                var rebuilt=LineageProgramsR24.reopen(LineageProgramsR24Test.copy(line.document()));
                assertEquals(line.roles,rebuilt.roles);
                Set<String> controls=new HashSet<>();
                for(String name:new String[]{CHILD,"REMOVE_0","REMOVE_1","FIX_LEFT_UPDATER",
                        "FIX_RIGHT_UPDATER","FIX_BOTH_UPDATERS"}){
                    var id=rebuilt.roles.get(name);assertNotNull(id);assertTrue(controls.add(id));
                }
                assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(new Program(child,1),
                        Arrays.asList(new Program(a,.75),q),p,q,p));
            }
        }
    }
    @Test public void staticZeroRateAndDisabledControlsCannotAdvertiseLearning(){
        var x=spec(leaf("crosscond",2));var y=matrix();
        assertFalse(FusionOpsR27.trainableR24(x));
        assertNull(FusionOpsR27.pairedR24(x,y,1,1,"mul",78,1));
        Node fake=op(BranchUpdateR24.STATE,x.ast,constant(1),constant(0),constant(0));
        assertThrows(IllegalArgumentException.class,()->type(fake));
        Node extra=op(BranchUpdateR24.STATE,y.ast,constant(1),constant(.1),constant(0));
        assertThrows(IllegalArgumentException.class,()->type(extra));
        var strong=spec(path(TrajectoryTreeR24.ENCOUNTER));
        var p=FusionOpsR27.pairedR24(strong,y,1,1,"sub",78,1);
        assertNotNull(p);
        var off=op("sub",BranchUpdateR24.branch(strong,1,false),p.ast.kids[1]);
        assertFalse(BirthGateR27.candidateContract(p.withAst(off,p.meta)).ok);
        assertFalse(FusionOpsR27.trainableR24(p));
    }
}
