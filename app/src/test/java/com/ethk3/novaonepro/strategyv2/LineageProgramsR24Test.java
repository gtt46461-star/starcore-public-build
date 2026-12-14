package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageProgramsR24.*;
import static com.ethk3.novaonepro.strategyv2.BranchTrialR24Test.signalParent;

public class LineageProgramsR24Test {
    static Program parent(int i){return new Program(signalParent(i,.6),.6);}
    static LineageProgramsR24 adaptive(){
        var a=parent(1);var b=parent(2);
        var child=FusionOpsR27.pairedR24(a.spec,b.spec,.6,.6,"sub",92,4);
        assertNotNull(child);
        return new LineageProgramsR24(new Program(child,1),List.of(a,b),a,b,b);
    }
    static Map<?,?> copy(Map<?,?> m){return (Map<?,?>)JsonR27.parse(JsonR27.write(m));}
    @Test public void sameVersionsHaveSeveralRolesButNoInflatedObservation(){
        var group=adaptive();
        var after=LineageProgramsR24.reopen(copy(group.document()));
        assertEquals(12,after.roles.size());
        assertEquals(9,after.unique.size());
        assertEquals(after.roles.get("PARENT_1"),after.roles.get(CURRENT));
        assertEquals(after.roles.get(PRIOR),after.roles.get(CURRENT));
        assertNotEquals(after.roles.get("REMOVE_1"),after.roles.get("REMOVE_0"));
        assertNotEquals(after.roles.get(CHILD),after.roles.get("FIX_BOTH_UPDATERS"));
        var changed=copy(group.document());
        ((Map<?,?>)changed.get("roles")).remove("REMOVE_1");
        assertThrows(IllegalArgumentException.class,()->LineageProgramsR24.reopen(changed));
    }
    @Test public void missingParentSwappedParentAlteredLearnedTemperatureOrDuplicateSlotBlock(){
        var g=adaptive();
        var a=parent(1);var b=parent(2);
        for(var list:List.of(List.of(a,b,a),List.of(a),List.of(b,a),List.of(a,a),List.of(new Program(a.spec,.7),b))){
            assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(g.child,list,a,null,null));
        }
        assertThrows(IllegalArgumentException.class,()->new LineageProgramsR24(g.child,List.of(a,b),g.child,b,null));
    }
    @Test public void restoreThreeLearnedNonuniformWeightsAndRemoveEachSeparately(){
        var a=parent(1);var b=parent(2);var c=parent(3);
        var parents=List.of(a.spec,b.spec,c.spec);
        var w=new double[]{.27,.59,.14};
        var child=FusionOpsR27.weighted(parents,w,a.spec).withMeta(new PolicySpecR27.Meta("I11","F_STACK",
                List.of(a.spec.policyHash(),b.spec.policyHash(),c.spec.policyHash()),5,23,"registered test"));
        var group=new LineageProgramsR24(new Program(child,.8),List.of(a,b,c),a,b,null);
        var shown=LineageProgramsR24.reopen(copy(group.document()));
        var without=FusionOpsR27.weighted(List.of(a.spec,c.spec),new double[]{.27,.14},a.spec);
        assertEquals(without.ast,shown.unique.get(shown.roles.get("REMOVE_1")).spec.ast);
        for(int i=0;i<3;i++)assertNotNull(shown.roles.get("REMOVE_"+i));
        assertNotNull(shown.roles.get(BASELINE));
    }
}
