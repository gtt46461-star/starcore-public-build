package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24.*;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24Test.*;

@SuppressWarnings("unchecked")
public final class StateMatchR24Test {
    static final long LAST=22070,OPEN=1_580_000_000_000L,CUT=OPEN+1200;
    static final int N=1600;
    static ReplayDatasetR27 data(int n,int phase,boolean rename,int late,int gap){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        int[] row={1,2,3,4,5,6,7,8,9,10};
        for(int age=n-1;age>=0;age--){
            // A persistent permutation, then a different one. The first
            // mechanism returns briefly just before the pending decision.
            int step=phase==0?1:age>=500||age<phase?3:7;
            int[] next=new int[10],visible=new int[10];
            for(int j=0;j<10;j++){
                int x=next[j]=row[(j+step)%10];
                visible[j]=rename?1+(3*x+2)%10:x;
            }
            row=next;
            if(age==gap)continue;
            long ord=LAST-age,open=OPEN-age*60000L;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ord),ord,
                    visible,open,age==late?CUT+1:open+820,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static StateMatchR24 fit(ReplayDatasetR27 d){
        return StateMatchR24.create(d,LAST,CUT,11,()->false);
    }
    static int count(StateMatchR24 x,int lo,int hi){
        int count=0;
        for(int i=lo;i<=hi;i++)if(x.applies(i))count++;
        return count;
    }
    @Test public void recurrenceMatchesEarlierPositionsDespiteRenamedDigitsAndAnInterveningRegime(){
        var a=fit(data(N,40,false,-1,-1));var b=fit(data(N,40,true,-1,-1));
        assertNotNull(a);assertNotNull(b);assertNotEquals(a.source,b.source);assertNotEquals(a.seal,b.seal);
        assertTrue(a.score>0);
        System.out.println("PROBE MATCH "+a.width+" "+a.available+" "+count(a,1,40)+" "+
                count(a,41,499)+" "+count(a,500,720)+" "+a.score);
        for(int i=1;i<=720;i++)assertEquals(a.applies(i),b.applies(i));
        assertEquals(a.score,b.score,1.e-10);
        assertTrue(count(a,530,720)>135);
        assertTrue(count(a,90,460)<80);
        assertTrue(count(a,1,20)>12);
        assertNotEquals(a.seal,StateMatchR24.create(data(N,40,false,-1,-1),LAST,CUT,12,()->false).seal);
        assertThrows(IllegalArgumentException.class,()->a.applies(0));
    }
    @Test public void timestampsGapsHeadAndCancellationAreBinding(){
        var d=data(N,0,false,-1,-1);
        assertNull(fit(data(330,0,false,-1,-1)));
        assertNull(fit(data(N,0,false,0,-1)));
        assertNull(fit(data(N,0,false,2,-1)));
        assertNull(fit(data(N,0,false,-1,1)));
        assertNull(fit(ReplayDatasetR27.synthetic(640,7,new int[]{})));
        assertNull(StateMatchR24.create(d,LAST,CUT,-1,()->false));
        assertNull(StateMatchR24.create(d,LAST+1,CUT,11,()->false));
        assertNull(StateMatchR24.create(d,LAST,OPEN+600,11,()->false));
        int[] polls={0};
        assertNull(StateMatchR24.create(d,LAST,CUT,11,()->++polls[0]>8));
        var a=fit(data(N,0,false,260,180));
        assertNotNull(a);assertTrue(a.available>680);
        assertFalse(a.applies(181));assertFalse(a.applies(180));assertFalse(a.applies(260));
        assertTrue(a.applies(166));
    }
    @Test public void ordinaryGatesAreMandatoryAndCalendarIsSharedAndBoundToThePanel(){
        var context=fit(data(N,0,false,-1,-1));
        var b=base();var y=stronger();
        var x=entry("unreliable",y.tape,125,619,1400,.019,4);
        var pool=new StablePoolR24(LAST,b.e.policyHash);
        pool.remember(b);pool.remember(y);pool.remember(x);
        var before=pool.decide(Arrays.asList(x.e,b.e),b.e.policyHash,context);
        assertEquals(b.e.policyHash,before.choice);assertFalse(before.record.containsKey("downsideRank"));
        Decision d=pool.decide(Arrays.asList(b.e,x.e,y.e),b.e.policyHash,context);
        var reversed=pool.decide(Arrays.asList(y.e,b.e,x.e),b.e.policyHash,context);
        assertEquals(y.e.policyHash,d.choice);
        assertEquals(JsonR27.write(d.record),JsonR27.write(reversed.record));
        var rank=(Map<String,Object>)d.record.get("downsideRank");
        var saved=(Map<String,Object>)rank.get(StateMatchR24.KEY);
        assertEquals(context.seal,saved.get("calendar"));
        var reward=(Map<String,Object>)((Map<?,?>)rank.get("winner")).get(MatchedReturnR24.KEY);
        assertEquals("SUPPORTED_IN_CURRENT_PATTERN",reward.get("finding"));
        assertEquals(720,reward.get("periods"));
        assertEquals(30,reward.get("groups"));
        assertEquals(320,reward.get("hits"));assertEquals(720,reward.get("actions"));
        String view=explain(d);
        assertTrue(view,view.contains("当前结构")&&view.contains("320/720"));
        saved.put("through",LAST+1);assertTrue(explain(d).isEmpty());
        assertThrows(IllegalStateException.class,()->new MatchedReturnR24(context,y,b,721));
    }
    static String explain(Decision d){
        var frame=new LinkedHashMap<String,Object>();
        var raw=new LinkedHashMap<String,Object>();
        raw.put("qualified",d.record.get("size"));raw.put("choice",d.choice);
        raw.put(StablePoolR24.KEY,d.record);
        StabilityPanelR24.capture(frame,JsonR27.write(raw));
        return StabilityPanelR24.explain(frame);
    }
    @Test public void noPredictiveEdgeAndColdControlMustNotSwitchTheClock(){
        var d=data(1400,0,false,-1,-1);
        int[][] shuffled=new int[d.size()][];
        var rng=new Random(231479L);
        for(int i=0;i<shuffled.length;i++){
            int[] row=shuffled[i]=d.draws[i].clone();
            for(int j=9;j>0;j--){int k=rng.nextInt(j+1),a=row[k];row[k]=row[j];row[j]=a;}
        }
        var random=fit(d.withDraws(shuffled));
        assertNotNull(random);assertTrue(random.score<=0);
        var a=base();var b=stronger();var denied=new MatchedReturnR24(random,b,a,720);
        assertEquals("NO_ASSIGNMENT_EDGE",denied.decision);
        assertFalse(denied.positive);assertFalse(denied.veto);
        var p=new StablePoolR24(LAST,a.e.policyHash);
        p.remember(a);p.remember(b);
        var list=Arrays.asList(a.e,b.e);
        var first=p.decide(list);var next=p.decide(list,a.e.policyHash,random);
        assertEquals(first.choice,next.choice);
        assertTrue(explain(next).contains("位置预测未胜过均匀分配"));
    }
    @Test public void matchingEpisodeCanBlockAFormerWinnerButCannotMintAReplacement(){
        var context=fit(data(N,40,false,-1,-1));
        var b=base();
        var x=entry("recent",times(80,"HLL")+times(52,"HLHLHLHLL")+"HLHLHLHLLHLL",93,595,1400,.01,4);
        var pool=new StablePoolR24(LAST,b.e.policyHash);
        pool.remember(x);pool.remember(b);
        var ordinary=pool.decide(Arrays.asList(b.e,x.e));
        assertEquals(JsonR27.write(ordinary.record),x.e.policyHash,ordinary.choice);
        var effects=new MatchedReturnR24(context,x,b,720);
        assertTrue(JsonR27.write(effects.describe()),effects.veto&&effects.upper<0);
        assertTrue(effects.groups>=4);
        Decision chosen=pool.decide(Arrays.asList(x.e,b.e),b.e.policyHash,context);
        assertEquals(b.e.policyHash,chosen.choice);
        assertEquals("RETAINED",chosen.record.get("result"));
        String note=explain(chosen);
        assertTrue(note,note.contains("拦下 1 次替换")&&note.contains("被拦候选示例"));
        var shortOne=new MatchedReturnR24(context,x,b,240);
        assertFalse(shortOne.veto);assertFalse(shortOne.positive);
        assertEquals("TOO_FEW_MATCHES",shortOne.decision);
        var identical=new MatchedReturnR24(context,x,x,720);
        assertFalse(identical.positive);assertEquals(0.,identical.lower,0.);
        var better=stronger();pool.remember(better);
        var next=pool.decide(Arrays.asList(x.e,b.e,better.e),b.e.policyHash,context);
        assertEquals(better.e.policyHash,next.choice);
        assertNull(pool.decide(Collections.emptyList(),null,context).choice);
    }
}
