package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrderedMovementR24.*;

/** Controlled algebra and chronology cases, never evidence of future wins. */
public class OrderedMovementR24Test {
    static BoardGrowthR24 growth(EvalContextR27 c){
        return new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
    }
    static int find(int[] row,int value){
        for(int i=0;i<10;i++)if(row[i]==value)return i;
        throw new IllegalArgumentException();
    }
    // A = previous member's address one row earlier.
    // B = previous member's address two rows earlier.
    // A fixed derangement after B(A(i)) defeats direct overlap tests.
    static int[] next(int[][] x,int t,int sign,boolean reversed){
        int[] prev=x[t-1],a=x[t-(reversed?3:2)],b=x[t-(reversed?2:3)],y=new int[10];
        for(int i=0;i<10;i++){
            int first=find(a,prev[i]),second=find(b,prev[first]);
            y[i]=prev[(second+10+sign)%10];
        }
        return y;
    }
    static final int CODE=BoardProgramR24.extend(BoardProgramR24.extend(0,1),2);
    @Test public void learnsOffDiagonalTransportAndVetoCannotSelectRunnerUp(){
        var d=ReplayDatasetR27.synthetic(1800,915442,null);
        var split=SplitR27.of(d,null);
        int stop=720;
        assertTrue(split.trainTo>stop);
        int[][] y=d.draws.clone(),late=d.draws.clone(),wrong=d.draws.clone(),renamed=d.draws.clone(),z=d.draws.clone();
        for(int i=0;i<d.size();i++){
            renamed[i]=d.draws[i].clone();
            for(int j=0;j<10;j++)renamed[i][j]=11-renamed[i][j];
            if(i<3)continue;
            y[i]=next(d.draws,i,3,false);
            z[i]=next(renamed,i,3,false);
            late[i]=i>=stop?null:y[i];
            wrong[i]=i>=480?next(d.draws,i,-3,true):y[i];
        }
        String reference;
        try(var f=new FeatureCacheR27(d);var normal=new EvalContextR27(f,split,y);
                var blocked=new EvalContextR27(f,split,late);var challenge=new EvalContextR27(f,split,wrong)){
            Plan p=discover(growth(normal),0,stop,9);
            assertNotNull(p);assertEquals(CODE,p.proposed);assertTrue(p.held());
            assertEquals(224,p.tested());assertArrayEquals(new int[]{231,231,231},p.counts);
            String op=BoardSequenceR24.LINK;String node=PolicyAstR27.leaf(op,p.proposed,0).toString();
            var rec=encode(p,op,HELD,node);
            reference=JsonR27.write(rec);
            var q=read(JsonR27.parse(reference));assertArrayEquals(p.gains,q.gains);
            var shadow=discover(growth(blocked),0,stop,9);
            assertEquals(reference,JsonR27.write(encode(shadow,op,HELD,node)));
            var veto=discover(growth(challenge),0,stop,9);
            assertEquals(p.proposed,veto.proposed);assertEquals(p.advantage,veto.advantage);
            assertFalse(veto.held());
            assertThrows(IllegalStateException.class,()->read(encode(veto,op,APPLIED,node)));
            var edit=new ArrayList<>(rec);edit.set(6,2);
            assertThrows(IllegalStateException.class,()->read(edit));
            assertThrows(IllegalStateException.class,()->read(encode(p,op,APPLIED,"(field_transfer 2 0)")));
            assertThrows(IllegalArgumentException.class,()->discover(growth(normal),0,split.trainTo+1,9));
        }
        try(var f=new FeatureCacheR27(d.withDraws(renamed));var c=new EvalContextR27(f,split,z)){
            var same=discover(growth(c),0,stop,9);
            assertEquals(reference,JsonR27.write(encode(same,BoardSequenceR24.LINK,HELD,
                    PolicyAstR27.leaf(BoardSequenceR24.LINK,same.proposed,0).toString())));
        }
    }
    @Test public void delayedMiddleUsesSupportWithoutLookingAtNumbers(){
        var source=ReplayDatasetR27.synthetic(1800,9145,null);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        int stop=720;
        for(int i=0;i<source.size();i++){
            String issue=String.format(Locale.ROOT,"202001%02d%04d",1+i/1440,i%1440+1);
            long open=1_577_836_800_000L+i*60000L;
            long lag=i>=240&&i<480&&i%5==0?900000L:500L;
            rows.add(new ReplayDatasetR27.Row(issue,i+1L,source.draws[i],
                    open,open+lag,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var d=ReplayDatasetR27.of(rows);
        int[][] y=d.draws.clone();
        for(int i=3;i<stop;i++)y[i]=next(d.draws,i,3,false);
        Plan a;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),y)){
            var g=growth(c);
            Blocks old=new Blocks(g,0,stop,9,240,480);
            var b=partition(g,0,stop,9);
            assertTrue(b.enough());assertTrue(b.least()>old.least());
            assertTrue(b.one.end<240&&b.two.end>480);
            for(var dates:List.of(b.one,b.two,b.three)){
                for(int j=0;j<dates.n;j++){
                    int t=dates.at[j];
                    assertTrue(t-9>=dates.start&&t<dates.end);
                    assertTrue(g.allowed(t,dates.end));
                    assertEquals(9,BoardProgramR24.visible(d,t,9));
                }
            }
            a=discover(g,0,stop,9);
            assertEquals(9,a.depth);assertEquals(CODE,a.proposed);assertTrue(a.held());
            String op=BoardSequenceR24.LINK,node=PolicyAstR27.leaf(op,a.proposed,0).toString();
            var rec=encode(a,op,HELD,node);
            var q=read(rec);assertEquals(a.cut,q.cut);assertEquals(a.later,q.later);
            var altered=new ArrayList<>(rec);altered.set(13,a.cut);
            assertThrows(IllegalStateException.class,()->read(altered));
            altered.set(13,a.later);altered.set(12,a.counts[0]);
            assertThrows(IllegalStateException.class,()->read(altered));
            System.out.println("PROBE SYNTHETIC_SPARSE "+old.least()+" -> "+b.least()+" "+Arrays.toString(a.counts));
        }
        var other=d.withDraws(ReplayDatasetR27.synthetic(1800,9901,null).draws);
        try(var f=new FeatureCacheR27(other);var c=new EvalContextR27(f,SplitR27.of(other,null),null)){
            var q=discover(growth(c),0,stop,9);
            assertEquals(a.cut,q.cut);assertEquals(a.later,q.later);
            assertArrayEquals(a.counts,q.counts);
        }
    }
    @Test public void stationaryOrVeryShortHistoriesSupplyNoOrderEvidence(){
        var source=ReplayDatasetR27.synthetic(1024,6629,null);
        int[][] x=source.draws.clone();
        for(int i=0;i<x.length;i++)x[i]=x[0].clone();
        var d=source.withDraws(x);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var g=growth(c);
            assertNull(discover(g,0,63,4));
            var p=discover(g,0,500,11);
            assertNotNull(p);assertEquals(0,p.proposed);assertFalse(p.held());
            assertEquals(0,p.advantage);
            assertNotNull(read(encode(p,BoardAdaptiveR24.GRAPH,NO_PATH,"")));
        }
    }
    @Test public void actualFamilySlotUsesNewIdentityAndAnIndependentRace(){
        var d=ReplayDatasetR27.synthetic(1960,275271,null);
        var s=SplitR27.of(d,null);
        int[][] y=d.draws.clone();
        for(int i=3;i<d.size();i++){
            y[i]=next(d.draws,i,3,false);
            if(i%3==1){int v=y[i][1];y[i][1]=y[i][4];y[i][4]=v;}
        }
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,y)){
            var g=growth(c);
            var rng=new StatsR27.SplitMix(391);
            var a=g.create(rng,null,null,BoardSequenceR24.LINK);
            assertNotNull(a);
            var b=g.create(rng,null,null,BoardSequenceR24.PATH);
            assertNotNull(b);
            g.bind(List.of(a,b));
            assertEquals(0,a.position);assertEquals(0,b.position);
            var raw=JsonR27.parse(JsonR27.write(g.trials));
            var note=new LinkedHashMap<String,Object>();publish(note,raw);
            assertTrue(note.containsKey(KEY));
            var summary=(List<?>)note.get(KEY);
            assertEquals(2,((Number)summary.get(1)).intValue());
            assertEquals(2,((Number)summary.get(2)).intValue());
            assertEquals(2,((Number)summary.get(3)).intValue());
            for(var child:List.of(a,b)){
                assertEquals(child.ast.toString(),(1<<30)|CODE,BoardProgramR24.underlying(child.ast).ints[0]);
                assertEquals(child.policyHash(),PolicySpecR27.parse(child.fullJson()).policyHash());
                assertTrue(BoardProgramR24.contract(child));
            }
            var p=read(summary.get(0));
            assertEquals(CODE,p.proposed);assertTrue(p.held());
            var log=new StringBuilder();append(log,note);
            assertTrue(log.toString(),log.toString().contains("第三段复现"));
            int costs=0;
            for(var m:g.trials){
                if(m.containsKey("orderedDiscoveryUnits"))costs++;
                var candidate=(List<?>)m.get(KEY);
                var race=(Map<?,?>)m.get(BoardRaceR24.KEY);
                assertNotEquals(candidate.get(11),race.get("baseline"));
                assertEquals(APPLIED.equals(candidate.get(10)),candidate.get(11).equals(race.get("selected")));
                assertEquals(1023,m.get("positions"));
            }
            assertEquals(1,costs);
            System.out.println("PROBE SYNTHETIC_ORDERED_PATH "+log.toString().replace('\n',' '));
            g.trials.get(0).put("positions",1);
            assertThrows(IllegalStateException.class,()->publish(new LinkedHashMap<>(),g.trials));
        }
    }
}
