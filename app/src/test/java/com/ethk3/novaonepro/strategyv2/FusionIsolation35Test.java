package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageProgramsR24.*;
import static com.ethk3.novaonepro.strategyv2.BranchTrialR24Test.signalParent;

public class FusionIsolation35Test {
    static PolicySpecR27 distinct(int i){
        var p=signalParent(i,.6);
        return new PolicySpecR27(p.ast,1,PolicySpecR27.Rule.QUANTILE,0,.25,.6,false,.012,.01,p.meta);
    }
    @Test public void zeroFirstParentCannotControlSelectionOrBias(){
        var dead=distinct(1);var live=signalParent(2,.6);
        var h=FusionOpsR27.weighted(List.of(dead,live),new double[]{0,1},dead);
        var only=FusionOpsR27.weighted(List.of(live),new double[]{1},live);
        assertEquals(only.canonical(),h.canonical());
        assertEquals(live.lr,h.lr,0);assertEquals(live.forget,h.forget,0);
    }
    @Test public void zeroFirstParentCannotChangeRealCalendarActions(){
        var dead=distinct(1);var live=signalParent(2,.6);
        var d=BranchTrialR24Test.data(true);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var h=FusionOpsR27.weighted(List.of(dead,live),new double[]{0,1},dead);
            var only=FusionOpsR27.weighted(List.of(live),new double[]{1},live);
            var a=c.selectTrace(h,c.temperature(h));
            var b=c.selectTrace(only,c.temperature(only));
            int common=0,gate=0,changed=0;
            for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
                if(a.skipped[t]||b.skipped[t])continue;
                common++;if(a.act[t]!=b.act[t])gate++;
                if(a.signature(t)!=b.signature(t))changed++;
            }
            System.out.println("FUSION_REMOVED common="+common+" gate="+gate+" changed="+changed);
            assertTrue(common>0);assertEquals(0,changed);assertArrayEquals(a.pHit,b.pHit,0);
        }
    }
    @Test public void allZeroDoesNotResurrectFirstParentOrAcceptNonFiniteFit(){
        var a=signalParent(1);var b=signalParent(2);
        for(var w:new double[][]{{0,0},{Double.NaN,1},{1,Double.POSITIVE_INFINITY},{-1,1},{1},{1,1,1}})
            assertThrows(IllegalArgumentException.class,()->FusionOpsR27.weighted(List.of(a,b),w,a));
    }
    static LineageProgramsR24 group(boolean online,PolicySpecR27 dead){
        var a=new Program(dead,.6);var b=new Program(signalParent(2,.6),.6);
        var c=online?FusionOpsR27.pairedR24(a.spec,b.spec,.6,.6,"sub",93,4):
                FusionOpsR27.weighted(List.of(a.spec,b.spec),new double[]{2,1},dead).withMeta(
                    new PolicySpecR27.Meta("I11","F_STACK",List.of(a.spec.policyHash(),b.spec.policyHash()),4,93,"test"));
        assertNotNull(c);
        return new LineageProgramsR24(new Program(c,online?1:.8),List.of(a,b),a,b,b);
    }
    static Program removed(LineageProgramsR24 group,int i){
        var opened=LineageProgramsR24.reopen((Map<?,?>)JsonR27.parse(JsonR27.write(group.document())));
        return opened.unique.get(opened.roles.get("REMOVE_"+i));
    }
    @Test public void weightedRemovalForgetsFirstParentAndItsReadout(){
        var isolated=removed(group(false,distinct(1)),0);
        assertEquals(PolicySpecR27.Rule.ALWAYS,isolated.spec.rule);
        assertEquals(.12,isolated.spec.lr,0);
        assertEquals(removed(group(false,signalParent(1,.6)),0).key,isolated.key);
        assertNotEquals(.8,isolated.tau,0);
    }
    @Test public void liveBranchRemovalForgetsFirstParentGateWithoutDoubleLearning(){
        var isolated=removed(group(true,distinct(1)),0);
        assertEquals(PolicySpecR27.Rule.ALWAYS,isolated.spec.rule);
        assertEquals(0,isolated.spec.lr,0);assertEquals(0,isolated.spec.forget,0);
        assertEquals(removed(group(true,signalParent(1,.6)),0).key,isolated.key);
        assertEquals(PolicySpecR27.Rule.QUANTILE,removed(group(true,distinct(1)),1).spec.rule);
    }

    @Test public void existingJointReadoutRemainsReopenableButCannotProveSourceRemoval(){
        var same=group(true,signalParent(1,.6));
        assertTrue(same.hasSourceControls());
        var legacy=same.document();
        assertNotNull(legacy.remove("sourceRemoval"));
        var old=LineageProgramsR24.reopen(legacy);
        assertFalse(old.hasSourceControls());
        assertEquals(JsonR27.write(legacy),JsonR27.write(old.document()));
        legacy.put("sourceRemoval","UNSUPPORTED");
        assertThrows(IllegalArgumentException.class,()->LineageProgramsR24.reopen(legacy));
    }
    @Test public void undeclaredSourceOfSelectorAndSameGenerationParentBlocked(){
        var valid=group(false,distinct(1));
        var a=new Program(distinct(1),.6);var b=new Program(signalParent(2,.6),.6);
        var injected=valid.child.spec.withSelector(1,PolicySpecR27.Rule.ALWAYS,0,1,valid.child.spec.meta);
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(
                new Program(injected,.8),List.of(a,b),a,b,null));
        var wrong=a.spec.withMeta(new PolicySpecR27.Meta("I01","SEED",List.of(),4,3,"late"));
        assertEquals(a.spec.policyHash(),wrong.policyHash());
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(
                valid.child,List.of(new Program(wrong,.6),b),a,b,null));
    }
    @Test public void noSourceRemovalUsesNoJointScalesAndReplaysEveryControl(){
        var a=new Program(distinct(1),.6);
        var b=new Program(signalParent(2,.6),.6);var c=new Program(signalParent(3,.6),.6);
        var fitted=FusionOpsR27.weighted(List.of(a.spec,b.spec,c.spec),new double[]{1,2,.5},a.spec)
                .withMeta(new PolicySpecR27.Meta("I11","F_STACK",List.of(a.spec.policyHash(),b.spec.policyHash(),
                    c.spec.policyHash()),5,1,"known nonuniform"));
        var full=new LineageProgramsR24(new Program(fitted,.82),List.of(a,b,c),a,b,c);
        var opened=LineageProgramsR24.reopen((Map<?,?>)JsonR27.parse(JsonR27.write(full.document())));
        for(int i=0;i<3;i++){
            var others=new ArrayList<>(List.of(a.spec,b.spec,c.spec));others.remove(i);
            var unit=FusionOpsR27.weighted(others,new double[]{1,1},others.get(0));
            var role=opened.unique.get(opened.roles.get("NO_SOURCE_"+i));
            assertEquals(unit.ast,role.spec.ast);assertEquals(1,role.tau,0);
            assertEquals(others.get(0).rule,role.spec.rule);
            assertFalse(role.spec.fitTemperature);assertNull(role.spec.meta);
        }
    }
    @Test public void activeRefitIsIdempotentWithNoRetiredSelectors(){
        var d=ReplayDatasetR27.synthetic(3000,5397,null).planted(.66,53);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var nominees=new ArrayList<>(List.of(distinct(3),signalParent(1),signalParent(2)));
            var excluded=new LinkedHashMap<String,String>();
            var result=FusionOpsR27.fitActive(nominees,c,excluded);
            assertNotNull(result);assertFalse(excluded.isEmpty());
            assertEquals(3,nominees.size()+excluded.size());
            var next=new LinkedHashMap<String,String>();
            assertArrayEquals(result,FusionOpsR27.fitActive(nominees,c,next),0);
            assertTrue(next.isEmpty());
            System.out.println("FUSION_REFIT kept="+result.length+" excluded="+excluded.size());
            for(int i=0;i<result.length;i++){
                assertTrue(result[i]>0);assertFalse(excluded.containsKey(nominees.get(i).policyHash()));
            }
        }
    }
}
