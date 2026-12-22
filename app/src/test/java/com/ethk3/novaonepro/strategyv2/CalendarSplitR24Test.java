package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CalendarSplitR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;

public final class CalendarSplitR24Test {
    static Block block(int mode){
        var b=new Block();
        for(int j=0;j<20;j++){
            b.add(true,true,j<10?1:0,j<6?1:0);
            if((mode&ADD)!=0)b.add(false,true,j<11?1:0,j<10?1:0);
            if((mode&DROP)!=0)b.add(true,false,j<4?1:0,j<3?1:0);
        }
        return b;
    }
    static CalendarSplitR24 sample(int first,int second){
        var m=new CalendarSplitR24();
        m.early.merge(block(first));m.late.merge(block(second));return m;
    }
    static Map<String,Object> arm(CalendarSplitR24 split,String name,Object id){
        Block z=split.total();
        var counts=new LinkedHashMap<String,Object>();
        counts.put("won",z.common.own+z.opened.own);counts.put("lost",z.common.other+z.opened.other);
        counts.put("rankGain",z.rankA());counts.put("timeGain",z.timeB()/10.);
        counts.put("compared",z.common.n()+z.opened.n());
        counts.put("opened",z.opened.n());counts.put("openedHits",z.opened.b());
        counts.put("held",z.held.n());counts.put("heldHits",z.held.b());
        counts.put(KEY,split.record());
        var pair=new LinkedHashMap<String,Object>();
        pair.put("valid",z.n());pair.put("commonActions",z.common.n());
        pair.put("hitDifference",PolicyContrastR24.ratio(z.common.diff(),z.common.n()));
        pair.put("meanUtilityDifference",z.n()==0?null:z.gain()/(10.*z.n()));
        var item=new LinkedHashMap<String,Object>();
        item.put("arm",name);item.put("id",id);item.put("paired",pair);item.put("exchanges",counts);
        return item;
    }
    @Test public void eventByEventDecompositionsConserveBothUtilitiesEvenOnDisagreement(){
        var data=new Random(729);
        for(int pass=0;pass<32;pass++){
            var a=new CalendarSplitR24();long utility=0;int matched=0,trial=0,reference=0;
            for(int t=0;t<500;t++){
                boolean u=data.nextBoolean(),v=data.nextBoolean();
                int x=data.nextInt(2),y=data.nextInt(2);
                (t<250?a.early:a.late).add(u,v,x,y);
                utility+=(u?10*x-3:0)-(v?10*y-3:0);
                if(u)trial+=x-y;if(v)reference+=x-y;if(u&&v)matched+=x-y;
            }
            CalendarSplitR24 b=CalendarSplitR24.read(JsonR27.parse(JsonR27.write(a.record())));
            var total=b.total();
            assertEquals(500,total.n());assertEquals(utility,total.gain());
            assertEquals(matched,total.common.diff());assertEquals(trial,total.rankA());
            assertEquals(reference,total.rankB());
            assertEquals(utility,10*trial+total.timeB());assertEquals(utility,10*reference+total.timeA());
            var rec=arm(a,"LEFT","p");
            b.verify(read(rec,"exchanges"),read(rec,"paired"));
        }
    }
    @Test public void falseTimingLossDependsOnWhichRankingIsHeldFixed(){
        var a=sample(0,0);
        for(Block b:new Block[]{a.early,a.late}){
            for(int t=0;t<20;t++)b.add(true,false,t<11?1:0,t<1?1:0);
            assertTrue(b.rankA()>0&&b.timeB()<0);
            assertTrue(b.timeA()>0);
        }
        assertEquals(0,a.direction());
        assertEquals(0,sample(ADD,DROP).direction());
        assertEquals(ADD,sample(EITHER,ADD).direction());
        assertEquals(DROP,sample(DROP,EITHER).direction());
        assertEquals(EITHER,sample(EITHER,EITHER).direction());
    }
    @Test public void noOverlapOrSharedHitsCannotBecomeAClaimOfRankAdvantage(){
        var empty=new CalendarSplitR24();
        var z=arm(empty,"LEFT",null);empty.verify(read(z,"exchanges"),read(z,"paired"));
        for(int i=0;i<300;i++){
            for(Block b:new Block[]{empty.early,empty.late}){
                b.add(true,false,0,0);b.add(false,true,1,1);b.add(true,true,1,1);
            }
        }
        assertEquals(0,empty.direction());assertEquals(600,empty.total().common.shared);
        StringBuilder out=new StringBuilder();empty.describe(out);
        assertTrue(out.toString().contains("共同出手 600 次"));
    }
    @Test public void onlyMatchedReproducibleDisagreementsOnAblationsCanChangeTheNextRuleQuestion(){
        var data=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var stats=ActionRepairR24Test.rejection(c,false);
            var plan=read(stats,ActionStudyR24.KEY+ActionRepairR24Test.ROLE);
            var v=read(stats,ActionStudyR24.PAIR+ActionRepairR24Test.ROLE);
            var controls=new ArrayList<Object>();
            controls.add(arm(sample(0,0),"LEFT",plan.get("left")));
            controls.add(arm(sample(0,0),"RIGHT",plan.get("right")));
            for(var cut:ActionStudyR24.CONTROLS){
                var m=cut==ActionSetR24.Cut.LINEAR?sample(ADD,ADD):sample(0,0);
                controls.add(arm(m,cut.name(),null));
            }
            v.put("controls",controls);v.put("attribution",KEY);
            RuleStudyR24.nominate(stats,new SuccessiveHalvingR27.Result(),c,1);
            var request=read(stats,RuleStudyR24.NEXT);
            assertNotNull(request);
            var ticket=read(request,ActionRepairR24.FAILURE);
            assertEquals(ADD,CalendarSplitR24.request(ticket));
            assertTrue(CalendarSplitR24.directions(ticket).contains("线性"));
            assertNotNull(RuleStudyR24.carry(reopened(stats),c,2,BUILD));
            var next=new LinkedHashMap<String,Object>();
            next.put(RuleStudyR24.PREVIOUS,RuleStudyR24.carry(reopened(stats),c,2,BUILD));
            var rule=RuleStudyR24.propose(c,2,RetiredQuestionR24Test.budget(),next);
            var learned=read(next,RuleStudyR24.KEY);
            assertEquals(ADD,CalendarSplitR24.request(learned));
            if(rule!=null){
                assertTrue(rule.program.anchored());
                assertEquals(0L,ResearchSignalR24.number(read(learned,MaskRepairR24.KEY).get("closed")));
            }
            Map<?,?> rec=(Map<?,?>)controls.get(2);
            ((Map<?,?>)rec.get("exchanges")).remove(KEY);
            assertThrows(IllegalStateException.class,()->RuleStudyR24.carry(stats,c,2,BUILD));
        }
    }
    @Test public void equalSizedExtendedPanelsCannotSwapTheirLastControl(){
        var m=sample(ADD,ADD);
        var controls=new ArrayList<Object>();
        controls.add(arm(m,"LEFT","a"));controls.add(arm(m,"RIGHT","b"));
        String role=ActionSetR24.RELATION;
        for(var cut:ActionStudyR24.controls(role))controls.add(arm(m,cut.name(),null));
        var rows=nominate(controls,role);
        var request=new HashMap<String,Object>();request.put(REVIEW,rows);request.put(CAUSE,ADD);
        assertThrows(IllegalStateException.class,()->CalendarSplitR24.request(request));
        request.put("role",role);
        assertEquals(ADD,CalendarSplitR24.request(request));
        assertTrue(CalendarSplitR24.directions(request).contains("联合指派基准"));
        request.put("role",ActionSetR24.RESPONSE);
        assertThrows(IllegalStateException.class,()->CalendarSplitR24.request(request));
        assertThrows(IllegalStateException.class,()->nominate(controls,ActionSetR24.RESPONSE));
    }

    @Test public void editedCalendarOrReorderedControlIsRejectedEvenAfterRoundTrip(){
        var m=sample(ADD,ADD);
        var rec=reopened(arm(m,"LEFT","a"));
        read(rec,"exchanges").put("heldHits",0);
        assertThrows(IllegalStateException.class,()->m.verify(read(rec,"exchanges"),read(rec,"paired")));
        var controls=new ArrayList<Object>();
        controls.add(arm(m,"LEFT","a"));controls.add(arm(m,"RIGHT","b"));
        for(var cut:ActionStudyR24.CONTROLS)controls.add(arm(m,cut.name(),null));
        var proof=nominate(controls);
        assertEquals(ADD,CalendarSplitR24.direction(proof));
        Collections.swap(proof,1,2);
        assertThrows(IllegalStateException.class,()->CalendarSplitR24.direction(proof));
        var request=new HashMap<String,Object>();request.put(REVIEW,nominate(controls));request.put(CAUSE,DROP);
        assertThrows(IllegalStateException.class,()->CalendarSplitR24.request(request));
    }
}
