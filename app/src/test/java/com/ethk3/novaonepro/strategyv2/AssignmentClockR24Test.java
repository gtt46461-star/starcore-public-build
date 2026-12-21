package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.lang.reflect.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

public final class AssignmentClockR24Test {
    private static int[] values(ArrivalPathR24.Audit a){
        return new int[]{a.released,a.late,a.pairs,a.reopened,a.propagated,a.withheld,a.restarts,a.settled,a.expired};
    }
    @Test public void twentyIndependentChannelsAgreeThroughReorderExpiryAndBreaks(){
        int end=949;
        var rows=ReceiptMatrixR24Test.mixed(end,479,-1,519);
        Node[] left={leaf("crosscond",1),leaf("trans1"),leaf("trans2"),leaf("crosscond",7),leaf("trans1")};
        Node[] right={leaf("meangap",10,128),leaf("freq",9,32),leaf("fdecay",4,32),leaf("gap",2),leaf("freqnb",8,512)};
        assertThrows(IllegalArgumentException.class,
                ()->new AllocationInputR24(left[4],leaf("freqnb",8,16),rows,9,rows.draws,end,false));
        for(boolean timely:new boolean[]{true,false})for(int k=0;k<left.length;k++){
            int target=2*k+1;
            var panel=new AllocationInputR24(left[k],right[k],rows,target,rows.draws,end,timely);
            var u=new ArrivalPathR24.Audit();var v=new ArrivalPathR24.Audit();
            var mode=timely?ArrivalPathR24.Cut.ON_TIME_ONLY:ArrivalPathR24.Cut.FULL;
            var ref=new ArrivalPathR24[2*N];
            for(int j=0;j<N;j++){
                ref[j]=ArrivalPathR24.cursor(op(ArrivalPathR24.PATH,shift(left[k],target,j+1)),
                        rows,j+1,rows.draws,end,mode,u);
                ref[N+j]=ArrivalPathR24.cursor(op(ArrivalPathR24.WINDOW,shift(right[k],target,j+1)),
                        rows,j+1,rows.draws,end,mode,v);
            }
            var path=new double[CELLS];var context=path.clone();
            for(int t=0;t<end;t++){
                boolean any=true;
                for(int j=0;j<N;j++){
                    any&=ref[j].read(t,path,j*N);
                    any&=ref[j+N].read(t,context,j*N);
                }
                assertEquals(any,panel.read(t));
                assertArrayEquals(path,panel.path,0.);
                assertArrayEquals(context,panel.context,0.);
                assertArrayEquals(values(u),values(panel.transition));
                assertArrayEquals(values(v),values(panel.observation));
            }
            assertEquals(10,u.restarts);
            if(timely)assertEquals(0,u.late);
            else assertTrue(u.late>0&&u.expired>0);
        }
    }
    @Test public void snapshotsCannotBeMovedRepeatedOrBoundToAnExtraPosition(){
        var d=RankSurfaceR24Test.data(111,-1,31,5,-1,false);
        var clock=new ArrivalPathR24.Clock(d,d.draws,d.size(),ArrivalPathR24.Cut.FULL,2);
        var n=op(ArrivalPathR24.PATH,leaf("trans1"));var a=clock.attach(n,1,null);
        var out=new double[N];
        assertThrows(IllegalArgumentException.class,()->clock.step(0));
        assertThrows(IllegalArgumentException.class,()->a.output(0,out,0));
        var b=clock.attach(n,2,null);
        assertThrows(IllegalArgumentException.class,()->a.read(0,out,0));
        clock.step(0);assertFalse(a.output(0,out,0));
        assertThrows(IllegalArgumentException.class,()->a.output(0,out,0));
        assertFalse(b.output(0,out,0));
        assertThrows(IllegalStateException.class,()->clock.attach(n,1,null));
        assertThrows(IllegalArgumentException.class,()->clock.step(2));
        clock.step(1);
        assertThrows(IllegalArgumentException.class,()->a.output(0,out,0));
        assertThrows(IllegalArgumentException.class,()->a.output(1,out,1));
        assertTrue(a.output(1,out,0));
    }
    @Test public void testTheWholeBirthGateAtTheProductionStateLimit(){
        int end=1129;
        var d=RankSurfaceR24Test.data(end,-1,71,6,-1,false);
        try(var cache=new FeatureCacheR27(d)){
            for(String law:HankelScreenR24.LAWS){
                var p=RankSurfaceR24Test.spec(op(law,leaf("trans1"),leaf("meangap",1,32)));
                var g=new BirthGateR27(cache,end);
                assertTrue(160L+HankelReviewR24.BYTES<BirthGateR27.MAX_STATE_BYTES);
                var issue=g.checkCandidate(p);
                assertTrue(issue.reason+" "+issue.detail,issue.ok);
                var doubled=RankSurfaceR24Test.spec(op("add",p.ast,p.ast));
                var blocked=g.checkCandidate(doubled);
                assertFalse(blocked.ok);
                assertEquals(BirthGateR27.Reason.COST,blocked.reason);
                assertTrue(blocked.detail.startsWith("stateBytes="));
            }
        }
    }
    // Overestimate per-object headers and reference widths on the
    // Android/JVM targets. Count the dataset and labels as borrowed.
    static long retained(Object x,IdentityHashMap<Object,Boolean> seen) throws Exception {
        if(x==null||seen.put(x,true)!=null)return 0;
        Class<?> c=x.getClass();
        if(c.isEnum()||x instanceof String||x instanceof Number)return 160;
        long total=48;
        if(c.isArray()){
            Class<?> t=c.getComponentType();int n=Array.getLength(x);
            if(t.isPrimitive())return total+(long)n*(t==int.class?4:t==boolean.class?1:t==char.class?2:8);
            for(int i=0;i<n;i++)total+=8+retained(Array.get(x,i),seen);
        }else if(x instanceof List){
            for(Object o:(List<?>)x)total+=16+retained(o,seen);
        }else{
            assertTrue(c.getName(),c.getName().startsWith("com.ethk3.novaonepro.strategyv2."));
            for(Field f:c.getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())){
                total+=8;
                if(!f.getType().isPrimitive()){f.setAccessible(true);total+=retained(f.get(x),seen);}
            }
        }
        return total;
    }
    @Test public void sharedBuffersAndTheFullDelayedTapeAreCharged()throws Exception{
        var d=ReplayDatasetR27.synthetic(HankelTraceR24.CAP,33,null);
        var seen=new IdentityHashMap<Object,Boolean>();
        seen.put(d,true);seen.put(d.draws,true);
        var clocks=new AllocationInputR24(leaf("trans2"),leaf("freq",2,32),d,2,d.draws,d.size(),false);
        long input=retained(clocks,seen);
        assertTrue(input+"",input<=AllocationInputR24.BYTES);
        assertEquals(1,seen.keySet().stream().filter(x->x instanceof ArrivalPathR24.Clock).count());
        assertEquals(1,seen.keySet().stream().filter(x->x instanceof boolean[]&&((boolean[])x).length==d.size()).count());
        for(boolean path:new boolean[]{false,true}){
            var p=new HankelProgramR24(path,2,d.size(),HankelProgramR24.Cut.FULL);
            long total=input+retained(p,new IdentityHashMap<>());
            // Reserve additional storage for every learned vector pair,
            // all resident and shadow layers, including program metadata.
            assertTrue(total+"",total+(384<<10)<HankelReviewR24.BYTES);
            System.out.println("R24_ASSIGNMENT_STATE path="+path+" clockAndInputs="+input+" initialEstimate="+total
                    +" charged="+HankelReviewR24.BYTES);
        }
    }
}
