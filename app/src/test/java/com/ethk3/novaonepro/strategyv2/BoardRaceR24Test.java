package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class BoardRaceR24Test {
    static BoardGrowthR24.Proposal lane(int lag,int early,int late,boolean selectedBeatsOthers){
        var candidate=new BoardGrowthR24.Proposal(PolicyAstR27.leaf(TRANSPORT,lag,0));
        candidate.train=99;Arrays.fill(candidate.count,100);
        var track=candidate.fixed=candidate.lane=new Lane(0,100,200);
        int[] truth={1,2,3,4,5,6,7,8,9,10};
        int[] masks=new int[10];
        for(int t=0;t<200;t++){
            int row=t%10;boolean win=(t%100)<(t<100?early:late);
            for(int i=0;i<10;i++){
                boolean included=i==row?win:selectedBeatsOthers?i<2:i<6;
                masks[i]=(1<<((i+1)%10))|(1<<((i+2)%10))|(1<<((i+(included?0:3))%10));
            }
            track.submit(t,true,row,masks,truth,.40);
        }
        return candidate;
    }
    @Test public void sameSiteDifferentNumbersAndTwoIndependentPeriodsAreBothRequired(){
        var old=lane(1,25,25,true);
        var child=lane(2,40,40,true);
        var flat=lane(3,38,41,true);
        var weak=lane(4,34,34,true);
        var misleading=lane(5,45,45,false);
        var note=new LinkedHashMap<String,Object>();
        assertTrue(child.lane.superiorTo(old.lane));
        assertFalse(flat.lane.superiorTo(old.lane));
        assertFalse(weak.lane.superiorTo(old.lane));
        assertFalse(misleading.lane.superiorTo(old.lane));
        var candidates=List.of(old,flat,weak,child,misleading);
        assertSame(child,select(candidates,old,Set.of(),note));
        assertEquals(15,old.lane.compare(child.lane,0).rescued);
        assertEquals(15,old.lane.compare(child.lane,1).switched);
        assertEquals(1023,child.lane.band[0].positions);
        note.put("policy","x");note.put("state","PROPOSED");note.put("scope","H_TRAIN");
        note.put("formal",false);note.put("independent",false);note.put("positions",1023);
        var result=new LinkedHashMap<String,Object>();
        publish(result,JsonR27.parse(JsonR27.write(List.of(note))));
        var caption=new StringBuilder();
        append(caption,InductionReadbackR24.row(JsonR27.parse(JsonR27.write(result))));
        assertTrue(caption.toString(),caption.toString().contains("选中位命中 40/100"));
        assertTrue(caption.toString().contains("同场十位平均"));
        result.put(KEY,List.of(ABI,"FUTURE",List.of()));
        assertThrows(IllegalStateException.class,()->append(new StringBuilder(),result));
        note.put("formal",true);
        assertThrows(IllegalStateException.class,()->publish(new LinkedHashMap<>(),List.of(note)));
        child.lane.submitted[101]=-1;
        assertFalse(child.lane.superiorTo(old.lane));
        assertThrows(IllegalArgumentException.class,()->child.lane.compare(new Lane(0,101,200),1));
    }
    @Test public void laterLabelsCannotTrainOrChangeAnyPredrawTicket(){
        var d=BoardFieldR24Test.moving(1478,512,6,2,8);
        var split=SplitR27.of(d,null);
        int begin=split.trainFrom,n=split.trainSize(),fit=begin+n/4,freeze=begin+n*2/3,mid=begin+n*5/6;
        int[][] other=d.draws.clone();
        for(int t=freeze;t<other.length;t++)
            other[t]=t<split.trainTo?d.draws[freeze+(t-freeze+17)%(split.trainTo-freeze)]:null;
        var ast=PolicyAstR27.leaf(TRANSPORT,1,0);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);var control=new EvalContextR27(f,split,other)){
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var h=new BoardGrowthR24(control,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var a=new BoardGrowthR24.Proposal(ast);var b=new BoardGrowthR24.Proposal(ast);
            measure(g,a,fit,freeze,mid,split.trainTo,2);
            measure(h,b,fit,freeze,mid,split.trainTo,2);
            assertEquals(freeze-fit,a.train);assertEquals(a.train,b.train);
            assertArrayEquals(a.count,b.count);assertNotEquals(a.gain[0],b.gain[0],0.);
            int actions=0,changed=0;
            for(int j=0;j<a.lane.submitted.length;j++){
                int x=a.fixed.submitted[j],y=b.fixed.submitted[j];
                assertEquals(x&~HIT,y&~HIT);
                if(x>0)actions++;
                if(x!=y)changed++;
            }
            int adaptive=0,updated=0;
            for(int j=0;j<a.lane.submitted.length;j++){
                int x=a.lane.submitted[j],y=b.lane.submitted[j];
                if(j==0)assertEquals(x&~HIT,y&~HIT);
                if(x>0)adaptive++;
                if((x&~HIT)!=(y&~HIT))updated++;
            }
            System.out.println("RACE_SYNTHETIC fixed="+actions+" diff="+changed+" online="+adaptive+" changed="+updated);
            assertTrue(adaptive>30&&updated>0);
            // Change just the revealed outcome of the first issued action.
            // Include a previously excluded number (or the converse) while
            // keeping a legal permutation. Only the hit bit may change.
            int t=0;
            while(t<a.lane.submitted.length&&a.lane.submitted[t]<=0)t++;
            int[][] after=d.draws.clone();
            int when=freeze+t,claim=a.lane.submitted[t],site=((claim&~HIT)>>>11)-1;
            int[] opened=after[when]=d.draws[when].clone();
            int swap=0;
            while(((claim >>> (opened[site]-1))&1)==((claim >>> (opened[swap]-1))&1))swap++;
            int v=opened[site];opened[site]=opened[swap];opened[swap]=v;
            try(var corrected=new EvalContextR27(f,split,after)){
                var before=new BoardGrowthR24.Proposal(ast);
                measure(new BoardGrowthR24(corrected,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>()),
                        before,fit,freeze,mid,split.trainTo,2);
                for(int i=0;i<t;i++)assertEquals(a.lane.submitted[i],before.lane.submitted[i]);
                assertEquals(HIT,claim^before.lane.submitted[t]);
            }
            assertThrows(IllegalArgumentException.class,()->measure(g,a,fit,freeze,mid,split.trainTo,2));
            assertThrows(IllegalArgumentException.class,()->measure(g,new BoardGrowthR24.Proposal(ast),fit,freeze,mid,split.trainTo+1,2));
        }
    }
}
