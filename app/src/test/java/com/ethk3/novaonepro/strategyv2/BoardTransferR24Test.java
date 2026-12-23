package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardTransferR24.*;

public class BoardTransferR24Test {
    // Moving the incoming address of site i into the next role of i+3
    // creates predictable cross-site dependence with no privileged digit.
    static ReplayDatasetR27 wired(int n,int lag){
        var d=ReplayDatasetR27.synthetic(n,31508,null);
        var out=d.draws.clone();
        for(int t=lag+1;t<n;t++){
            int[] prior=out[t-lag-1],prev=out[t-1],inv=new int[10];
            for(int i=0;i<10;i++)inv[prior[i]-1]=i;
            int[] y=out[t]=new int[10];
            for(int i=0;i<10;i++)y[(i+3)%10]=prev[inv[prev[i]-1]];
        }
        return d.withDraws(out);
    }
    static BoardGrowthR24 growth(EvalContextR27 c){
        return new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
    }
    @Test public void observedMotionSurvivesRenamingAndDoesNotUseLabelsPastTheDiscoveryBoundary(){
        var d=wired(8800,3);var split=SplitR27.of(d,null);
        int start=split.trainFrom,end=start+4200;
        assertTrue(end<=split.trainTo);
        int[][] alt=d.draws.clone(),rename=d.draws.clone();
        for(int i=0;i<alt.length;i++){
            if(i>=end)alt[i]=null;
            rename[i]=d.draws[i].clone();
            for(int j=0;j<10;j++)rename[i][j]=11-rename[i][j];
        }
        String original;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);
                var control=new EvalContextR27(f,split,alt)){
            var s=new Study(growth(c),start,end);
            var z=fit(s,3);
            assertEquals(4,z.scales().size());
            for(var w:z.scales()){
                assertTrue(w.supported());assertEquals(w.span/2,w.first);assertEquals(w.first,w.last);
                if(w.span>=100)for(int i=0;i<10;i++){
                    int k=i*10+(i+3)%10;
                    assertTrue(w.edge(k)>w.contrast(k));
                    assertTrue(w.edge(k)>w.edge(i*10+i));
                }
            }
            z.state="REFERENCE";original=JsonR27.write(z.freeze());
            assertEquals(original,JsonR27.write(read(JsonR27.parse(original)).freeze()));
            var b=fit(new Study(growth(control),start,end),3);b.state="REFERENCE";
            assertEquals(original,JsonR27.write(b.freeze()));
            var nomination=discover(growth(c),List.of(1,3,4),1,4,start,end);
            assertEquals(1,nomination.tested());assertEquals(1,nomination.eligible());assertEquals(3,nomination.lag);
            assertThrows(IllegalArgumentException.class,()->new Study(growth(c),start,split.trainTo+1));
            var tooEarly=new Study(growth(c),start,start+100);
            assertNull(tooEarly.measure(3,100));
        }
        var renamed=d.withDraws(rename);
        try(var f=new FeatureCacheR27(renamed);var c=new EvalContextR27(f,SplitR27.of(renamed,null),null)){
            var b=fit(new Study(growth(c),start,end),3);b.state="REFERENCE";
            assertEquals(original,JsonR27.write(b.freeze()));
        }
    }
    @Test public void constantMarginsCarryNoCrossSiteDependence(){
        var f=new Frames();var block=new Block();
        int[] p={1,2,3,4,5,6,7,8,9,10},q={1,3,4,5,6,7,8,9,10,2};
        for(int i=0;i<50;i++)f.add(block,p,p,p,i%2==0?p:q);
        var out=new Scale(100,50,50);
        evaluate(block,block,block,out);
        for(int i=0;i<100;i++)assertEquals(0,out.edge(i));
        assertEquals(0,out.signal());assertEquals(0,out.rotated());
    }
    @Test public void measuredPathInActualGenerationHasNoAutomaticPrecedence(){
        var d=wired(1580,3);var s=SplitR27.of(d,null);var stats=new LinkedHashMap<String,Object>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null)){
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var p=g.create(new StatsR27.SplitMix(279),null,null,BoardInnovationR24.OP);
            assertNotNull(p);g.bind(List.of(p));
            var trial=g.trials.get(0);assertTrue(trial.containsKey(KEY));
            var u=read(trial.get(KEY));assertTrue(u.end<s.trainTo);
            var race=(Map<?,?>)trial.get(BoardRaceR24.KEY);
            if(!u.program.isEmpty()){
                assertNotEquals(race.get("baseline"),u.program);
                assertEquals("ACCEPT".equals(u.state()),u.program.equals(race.get("selected")));
            }
            var note=new LinkedHashMap<String,Object>();
            var raw=JsonR27.parse(JsonR27.write(g.trials));
            BoardRaceR24.publish(note,raw);publish(note,raw);
            var receipt=BoardTurnR24.decode(note,0,d.datasetHash);
            assertEquals(JsonR27.write(u.freeze()),JsonR27.write(receipt.transfer().freeze()));
            var bad=new ArrayList<>(u.freeze());bad.set(2,0);
            assertThrows(IllegalStateException.class,()->read(bad));
            var missing=new ArrayList<>(u.freeze());missing.set(9,Collections.emptyList());
            assertThrows(IllegalStateException.class,()->read(missing));
        }
    }
}
