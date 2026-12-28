package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Planted development data only. These rows yield neither an authority nor an independent verdict. */
public final class SourceMigration35Test {
    private static PolicySpecR27 base(){
        return BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
    }
    private static PolicySpecR27 child(int source,int destination){
        var parent=base();
        return parent.withProgram(BoardTimingR24.rule(59,source,destination),.30,new PolicySpecR27.Meta(
                "I13",BoardTimingR24.OP,List.of(parent.policyHash()),1,1,"DIRECTIONAL_TRANSFER"));
    }
    private static ReplayDatasetR27 data(int n,int source,int dest,int stop,int seed){
        return data(n,source,dest,stop,seed,.58);
    }
    private static ReplayDatasetR27 data(int n,int source,int dest,int stop,int seed,double probability){
        var d=ReplayDatasetR27.synthetic(n,seed,null);
        var rng=new Random(31L*seed+17);
        int[][] y=new int[n][];
        for(int t=0;t<n;t++){
            int[] row=y[t]=d.draws[t].clone();
            if(t==0||t>=stop||rng.nextDouble()>probability)continue;
            int carry=y[t-1][source],from=0;
            while(row[from]!=carry)from++;
            row[from]=row[dest];row[dest]=carry;
        }
        return d.withDraws(y);
    }
    @Test public void sameForecastDifferentEligibilityOnlyOnEarnedDirections(){
        for(int site:new int[]{1,5,8}){
            int src=(site+4)%10;
            var d=data(1471,src,site,1471,9687+site);
            var p=base();
            var q=child(src,site);
            assertTrue("board contract",BoardProgramR24.contract(q));
            assertTrue("birth contract",BirthGateR27.candidateContract(q).ok);
            assertNotEquals(p.policyHash(),q.policyHash());
            assertEquals(q.fullJson(),PolicySpecR27.parse(q.fullJson()).fullJson());
            try(var f=new FeatureCacheR27(d)){
                var a=ReplayEvaluatorR27.run(p,f,d.draws,1,0,d.size());
                var b=ReplayEvaluatorR27.run(q,f,d.draws,1,0,d.size());
                assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.k3,b.k3);
                assertArrayEquals(a.hit,b.hit);assertArrayEquals(a.physical,b.physical);
                assertArrayEquals(a.pHit,b.pHit,0.);
                int extra=0,original=0;
                for(int t=0;t<d.size();t++){
                    if(a.act[t]){assertTrue(b.act[t]);original++;}
                    else if(b.act[t]){
                        extra++;
                        assertTrue("warmup",t>=ScoreCalendarR24.MIN);
                        assertEquals(site,b.at(t)-1);
                        int want=d.draws[t-1][src]-1;
                        assertTrue("missing digit at "+t,b.k3[3*t]==want||b.k3[3*t+1]==want||b.k3[3*t+2]==want);
                    }
                }
                System.out.println("SYNTHETIC_FLOW src="+src+" dst="+site+" parent="+original+" extra="+extra);
                assertTrue("no eligible addition src="+src+" dest="+site,extra>0);
                assertTrue((original+extra)<=SuccessiveHalvingR27.MAX_ACT*d.size());
            }
        }
    }
    private static Map<String,Object> train(ReplayDatasetR27 d){return train(d,1);}
    private static Map<String,Object> train(ReplayDatasetR27 d,int gen){
        var p=base();
        Map<String,Object> stats=new LinkedHashMap<>();
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var growth=new BoardGrowthR24(ctx,CouplingGrowthR24Test.budget(),gen,stats);
            var proposed=BoardActionStudyR24.train(growth,p);
            assertNull(BoardActionStudyR24.train(growth,p));
            var row=InductionReadbackR24.row(stats.get(BoardTimingR24.KEY));
            var code=JsonR27.write(row.get("code"));
            System.out.println("SYNTHETIC_FLOW_TRAIN n="+d.size()+" cuts="+row.get("cuts")+" screen="+row.get(BoardDeclineR24.SCREEN)
                    +" pool="+row.get(WaitStudyR35.POOL)+" code="+code+" blocks="+row.get("blocks")+" state="+row.get("state"));
            assertEquals(row.get("state").equals("PROPOSED"),proposed!=null);
            if(proposed!=null){
                assertEquals(proposed.policyHash(),row.get("policy"));
                assertTrue(BirthGateR27.candidateContract(proposed).ok);
                assertEquals(List.of(p.policyHash()),proposed.meta.parents);
                assertEquals(proposed.fullJson(),PolicySpecR27.parse(proposed.fullJson()).fullJson());
            }
            var copy=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(stats)));
            StringBuilder text=new StringBuilder();
            BoardActionNoteR24.append(text,copy,gen,d.datasetHash);
            assertFalse((boolean)row.get("formal"));
            assertFalse((boolean)row.get("independent"));
            if(row.containsKey(MigrationStudyR35.KEY))assertTrue(text.toString().contains("上期到本期的十位迁移"));
            return InductionReadbackR24.row(copy.get(BoardTimingR24.KEY));
        }
    }
    @Test public void historicalNominationSealsTheEdgeBeforeBothSubsequentVetoes(){
        var d=data(4000,7,3,4000,12825);
        var m=train(d);
        assertTrue("no training edge",m.containsKey(MigrationStudyR35.KEY));
        assertEquals(JsonR27.write(BoardTimingR24.rule(59,7,3).code()),JsonR27.write(m.get("code")));
        int fit=((Number)((List<?>)m.get("cuts")).get(1)).intValue();
        var after=train(data(4000,7,3,fit,12825));
        assertEquals(JsonR27.write(m.get(MigrationStudyR35.KEY)),JsonR27.write(after.get(MigrationStudyR35.KEY)));
        assertEquals(m.get("question"),after.get("question"));
        assertEquals(m.get("code"),after.get("code"));
        assertEquals("VETO",after.get("state"));
        assertNull(after.get("policy"));
    }
    private static Map<String,Object> report(MigrationStudyR35 s,BoardActionStudyR24.Table q){
        Map<String,Object> r=new LinkedHashMap<>();
        r.put(BoardDeclineR24.SCREEN,List.of(s.split,s.acted[0],0,s.acted[1],0));
        r.put("samples",s.seen[0]+s.seen[1]);r.put(MigrationStudyR35.KEY,s.record());
        if(q!=null)r.put("question",q.record());
        return InductionReadbackR24.row(JsonR27.parse(JsonR27.write(r)));
    }
    private static MigrationStudyR35 controlled(boolean split,boolean duplicate,boolean referenceOnly){
        final int len=650;
        var s=new MigrationStudyR35(len);
        var d=ReplayDatasetR27.synthetic(2*len+1,778812,null);
        for(int i=0;i<2*len;i++){
            int[] prev=d.draws[i],out=d.draws[i+1];
            int which=split&&i>=len?1:2;
            int x=prev[which];
            for(int k=0;k<10;k++)if(x==out[k]){out[k]=out[9];out[9]=x;break;}
            if(duplicate)for(int k=0;k<10;k++)if(out[k]==prev[0]){out[k]=out[8];out[8]=prev[0];break;}
            int mask=(1<<(x-1))|(1<<(x%10))|(1<<((x+1)%10));
            s.observe(i/len,prev,out,9,mask,referenceOnly||i%4==0,1);
        }
        return s;
    }
    @Test public void noSecondChoiceAfterSplitTieOrAbsenceOfRealWaits(){
        assertEquals(0.,MigrationStudyR35.score(50,500),0.);
        assertTrue(Double.isFinite(MigrationStudyR35.score(500,500)));
        assertNull(controlled(true,false,false).choose());
        assertNull(controlled(false,true,false).choose());
        assertNull(controlled(false,false,true).choose());
        var s=controlled(false,false,false);
        var q=s.choose();assertNotNull(q);assertEquals(2,q.a);assertEquals(9,q.b);
        var r=report(s,q);var out=new StringBuilder();
        assertNotNull(MigrationStudyR35.read(out,r,0,1300));
        assertTrue(out.toString().contains("位置 3 → 10"));
        assertThrows(IllegalStateException.class,()->s.observe(0,new int[10],new int[10],9,7,false,0));
        assertThrows(IllegalArgumentException.class,()->BoardTimingR24.rule(59,10,1));
        assertThrows(IllegalArgumentException.class,()->BoardTimingR24.rule(59,0,-1));
    }
    @SuppressWarnings("unchecked")
    @Test public void verifyAllHundredDirectionsTheirPaymentAndTheirQuestion(){
        var s=controlled(false,false,false);var q=s.choose();
        for(int j=0;j<12;j++){
            var r=report(s,q);
            var raw=(List<Object>)r.get(MigrationStudyR35.KEY);
            if(j==0)raw.set(j,"INVALID");
            else if(j==1)raw.set(j,649L);
            else if(j<=4)((List<Object>)raw.get(j)).set(1,0L);
            else if(j<=8)((List<Object>)((List<?>)raw.get(j)).get(0)).set(29,0L);
            else if(j==9)raw.set(j,38L);
            else if(j==10)raw.set(j,"INSUFFICIENT_ALIGNED_WAITS");
            else ((List<Object>)r.get("question")).set(1,5L);
            assertThrows("field "+j,IllegalStateException.class,()->MigrationStudyR35.read(new StringBuilder(),r,0,1300));
        }
    }
    @Test public void perfectParentWithoutNewEligibleActionsIsNotAPromotion(){
        var d=data(4000,7,3,4000,66372,1.);
        var r=train(d);
        assertTrue(r.containsKey(MigrationStudyR35.KEY));
        assertEquals("VETO",r.get("state"));
        assertFalse(r.containsKey("policy"));
        for(Object b:(List<?>)r.get("blocks"))assertEquals(0L,((List<?>)b).get(5));
    }
    // Distinct development fixture, defined on the parent's actual as-of
    // action. Acting samples get one hit in two. When the parent waits and
    // its chosen K3 includes the carrier, payment is always on the carrier.
    // No holdout row is inspected to set either rule.
    private static ReplayDatasetR27 interaction(int seed){
        int n=4000;
        var p=base();
        var d=ReplayDatasetR27.synthetic(n,seed,null);
        var model=new BoardFieldR24.Stream(p.ast,d);
        var tape=new BoardFieldR24.Tape(n);
        var selector=new ReplayEvaluatorR27.SelectorStateR31(p);
        double[] values=new double[10*n];
        int acts=0;
        for(int t=0;t<n;t++){
            model.emit(tape,d.draws,t,values,t+1<n,false);
            selector.beginRow(d,t);
            if(t==0)continue;
            int[] out=d.draws[t];
            int x=d.draws[t-1][7],site=tape.at(t)-1;
            int digit=x;
            if(site>=0){
                int mask=tape.rows.members(t,site);
                double mass=0.;
                for(int j=0;j<10;j++)if((mask&(1<<j))!=0)mass+=values[t*10+j];
                boolean act=selector.step(d.ordinals[t],mass);
                if(act&&site==3){
                    boolean hit=(acts++&1)==1;
                    if(((mask&(1<<(x-1)))!=0)!=hit){
                        int k=0;
                        while(((mask&(1<<(out[k]-1)))!=0)!=hit)k++;
                        digit=out[k];
                    }
                }
            }
            int k=0;
            while(out[k]!=digit)k++;
            out[k]=out[3];out[3]=digit;
        }
        return ReplayDatasetR27.synthetic(n,seed,null).withDraws(d.draws);
    }
    @Test public void pairedGainsDoNotOverrideTheStabilityVeto(){
        var d=interaction(591320);
        var pooled=train(d,1);
        assertEquals("VETO",pooled.get("state"));
        assertFalse(pooled.containsKey(MigrationStudyR35.KEY));
        assertEquals(JsonR27.write(BoardTimingR24.rule(58,0,1).code()),JsonR27.write(pooled.get("code")));
        var r=train(d,2);
        assertEquals("VETO",r.get("state"));
        assertFalse(r.containsKey("policy"));
        assertEquals(JsonR27.write(BoardTimingR24.rule(59,7,3).code()),JsonR27.write(r.get("code")));
        for(Object raw:(List<?>)r.get("blocks"))assertEquals(Boolean.TRUE,((List<?>)raw).get(8));
    }

    // A fixed sweep of development fixtures. Check every decision and
    // reopen every proposal. No seed or candidate is saved for deployment.
    @Test public void eachDecisionMatchesBothBlocksAcrossAllDevelopmentReplicates(){
        int proposed=0,vetoed=0;
        for(int id=591321;id<=591328;id++){
            System.out.println("SYNTHETIC_FLOW_REPLICATE seed="+id);
            var d=interaction(id);var r=train(d,2);
            assertTrue(r.containsKey(MigrationStudyR35.KEY));
            assertEquals(JsonR27.write(BoardTimingR24.rule(59,7,3).code()),JsonR27.write(r.get("code")));
            boolean ok=true;
            double[] rates=new double[2];int j=0;
            for(Object raw:(List<?>)r.get("blocks")){
                var b=(List<?>)raw;
                long a=(long)b.get(1),x=(long)b.get(2),c=(long)b.get(3),y=(long)b.get(4);
                assertEquals(0L,b.get(6));assertEquals(c-a,b.get(5));
                ok &= a>=24&&c>a&&y*a>=x*c&&100*y>=35*c&&100*(y-x)>35*(c-a);
                rates[j++]=100.*y/c;
            }
            ok &= Math.abs(rates[0]-rates[1])<3.;
            assertEquals(ok?"PROPOSED":"VETO",r.get("state"));
            if(!ok){assertNull(r.get("policy"));vetoed++;continue;}
            proposed++;
            var p=child(7,3);assertEquals(p.policyHash(),r.get("policy"));
            try(var cache=new FeatureCacheR27(d)){
                var trial=ReplayEvaluatorR27.run(p,cache,d.draws,1.,0,d.size());
                var resumed=ReplayEvaluatorR27.run(PolicySpecR27.parse(p.fullJson()),cache,d.draws,1.,0,d.size());
                assertArrayEquals(trial.act,resumed.act);
                assertArrayEquals(trial.physical,resumed.physical);
                assertArrayEquals(trial.k3,resumed.k3);
                assertArrayEquals(trial.pHit,resumed.pHit,0.);
            }
        }
        System.out.println("SYNTHETIC_FLOW_SWEEP train-only proposed="+proposed+" veto="+vetoed);
        assertEquals(8,proposed+vetoed);
        assertTrue("no train proposal to exercise the readback",proposed>0);
    }
    private static BoardFieldR24.Tape aligned(ReplayDatasetR27 d){
        var panel=new BoardFieldR24.Tape(d.size());
        for(int t=0;t<d.size();t++){
            int v=t==0?0:d.draws[t-1][4]-1;
            panel.position[t]=3;
            panel.rows.matrix[t*10+2]=(char)((1<<v)|(1<<((v+1)%10))|(1<<((v+2)%10)));
        }
        return panel;
    }

    @Test public void delayedSourceNeverRetrofitsAnEarlierTicketAndAGapCannotEraseLosses(){
        var d=BoardQueueR24Test.rows(320,true,i->i==66?7*60000:i==176?9*60000:900);
        var model=new BoardTimingR24(BoardTimingR24.rule(59,4,2).joint,d,d.draws,aligned(d));
        BoardTimingR24.Record delayed=null;
        int failures=0,settled=0;
        for(int t=0;t<190;t++){
            model.advance(t);
            var m=model.migration;
            if(t==67){
                assertFalse(SourceMigrationR35.visible(d,t));
                assertTrue(model.pending.contains(delayed));
                assertTrue(delayed.waitGroup>10);
            }
            if(t==73)assertTrue(model.pending.contains(delayed));
            if(t==74){assertFalse(model.pending.contains(delayed));assertEquals(-2,delayed.waitGroup);}
            if(t==178){settled=m.transfer.n;failures=settled-m.transfer.hits;assertTrue(failures>0);}
            if(t==179){
                assertEquals(settled,m.transfer.n);assertEquals(failures,m.transfer.n-m.transfer.hits);
                assertFalse(SourceMigrationR35.visible(d,t));assertTrue(model.pending.isEmpty());
            }
            model.utility(t,.4);
            assertFalse(model.accept(true,false));
            if(t==66)delayed=model.pending.stream().filter(r->r.t==66).findFirst().orElseThrow();
            if(t==67)assertEquals(-1,model.pending.stream().filter(r->r.t==67).findFirst().orElseThrow().waitGroup);
        }
        var ticket=delayed;int n=model.migration.transfer.n;
        assertThrows(IllegalStateException.class,()->model.migration.settle(ticket,2,1));
        assertEquals(n,model.migration.transfer.n);
    }
    @Test public void reversalsBrakeAdditionalExposureWithoutRewritingOldDefeats(){
        var d=ReplayDatasetR27.synthetic(640,19884,null);
        var y=new int[d.size()][10];
        for(int t=0;t<d.size();t++){
            int v=t==0?0:d.draws[t-1][4]-1;
            for(int i=0;i<10;i++)y[t][i]=1+(v+(t<290?0:5)+i+8)%10;
        }
        var model=new BoardTimingR24(BoardTimingR24.rule(59,4,2).joint,d,y,aligned(d));
        var m=model.migration;
        int n=0,w=0,all=0,extra=0;double peak=0.;
        for(int t=0;t<d.size();t++){
            model.advance(t);
            assertEquals(n,m.waits.n);assertEquals(w,m.waits.hits);
            assertEquals(w,m.within.n);assertEquals(w,m.within.hits);
            assertEquals(all,m.transfer.n);assertTrue(m.waits.peak>=peak);peak=m.waits.peak;
            boolean visible=SourceMigrationR35.visible(d,t);
            boolean ref=t%4==0,ranked=t%6!=5;
            double score=model.utility(t,.34);assertTrue(Double.isFinite(score));
            boolean act=model.accept(ranked,ref);
            if(ref)assertTrue(act);
            else {
                if(visible){n++;if(t<290)w++;}
                if(act){assertTrue(t<292&&ranked&&visible);extra++;}
            }
            if(visible)all++;
        }
        assertTrue(extra>0);assertTrue(m.waits.n-m.waits.hits>200);
        assertTrue(m.waits.peak-m.waits.logCapital>=StrictMath.log(4.));
        assertThrows(IllegalStateException.class,()->model.accept(true,false));
    }
}
