package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.TimingResponseR24.V;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.MatrixContextR24Test.regime;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;

@SuppressWarnings("unchecked")
public final class WindowTimingR24Test {
    @Test public void jointLikelihoodGradientIncludesBothFactorsAndTheDirectTerm(){
        var m=new TimingResponseR24();
        var rng=new Random(399851);
        for(int j=0;j<V;j++)m.x[j]=rng.nextDouble()-.5;
        for(int k=0;k<m.w.length;k++)m.w[k]=.4*(rng.nextDouble()-.5);
        for(int hit=0;hit<=1;hit++){
            m.predict(.39);m.differentiate(hit);
            for(int k=0;k<m.w.length;k++){
                double old=m.w[k],eps=1.e-5;
                m.w[k]=old+eps;double a=m.predict(.39);
                m.w[k]=old-eps;double b=m.predict(.39);
                m.w[k]=old;
                double g=StrictMath.log(hit==1?b/a:(1.-b)/(1.-a))/(2.*eps);
                assertEquals(g,m.gradient[k],1.e-8);
            }
        }
    }
    @Test public void twoPricesHandleSavingAnErrorAndLosingAHitDifferently(){
        var c=new TimingCreditR24.Counts();
        c.compare(true,false,0);assertEquals(30,c.net());assertEquals(35,c.excess());
        c.compare(true,false,1);assertEquals(-39,c.net());assertEquals(-30,c.excess());
        c.compare(false,true,1);c.compare(false,true,0);
        assertEquals(0,c.net());assertEquals(0,c.excess());
        c.compare(true,true,1);c.compare(false,false,0);
        c.verify();assertEquals(4,c.changes());assertEquals(3,c.acts());assertEquals(2,c.correct());
        var v=new TimingCreditR24();
        for(int j=0;j<10;j++)v.observe(true,true,1,.3);
        assertEquals(0.,v.floor(),0.);
        // Positive economic balance without a 35% hit-rate contribution.
        for(int j=0;j<9;j++)v.observe(false,true,j%3==0?1:0,.01);
        assertEquals(0.,v.floor(),0.);
        v.clear();for(int j=0;j<512;j++)v.observe(false,true,j%2,.002);
        assertTrue(v.floor()>0.);
        for(int j=0;j<8;j++)v.observe(false,true,0,-.01);
        assertTrue(v.utility[3]>0&&v.margin[3]>0);
        assertEquals(0.,v.floor(),0.);
        for(int j=0;j<512;j++)v.observe(false,true,1,.01);
        assertTrue(v.floor()>0.);
        for(int j=0;j<TimingCreditR24.WIDTH.length;j++){
            assertEquals(69*TimingCreditR24.WIDTH[j],v.utility[j]);
            assertEquals(65*TimingCreditR24.WIDTH[j],v.margin[j]);
        }
    }
    // A planted interaction controls reliability, independent of the
    // reference mass. No weights, evidence, clock or decision is injected.
    static int fixture(MatrixScalesR24 s,int t,boolean flip){
        int a=(t%2)*2-1,b=(t/2%2)*2-1;
        double q=.45+.08*((t*13)%31)/31.;
        var p=s.scales[0].issue;p.ready=true;
        s.pending=t;s.predictedMask=7;s.newMass=q;
        for(int j=0;j<K;j++){
            int sign=j<3?1:-1;
            p.x[j*MatrixScalesR24.D]=.75*a*sign;
            p.x[j*MatrixScalesR24.D+1]=.75*b*sign;
            p.p[j]=s.prior[j]=s.updated[j]=j<3?q/3.:(1.-q)/7.;
        }
        return (a*b>0)^flip?0:6;
    }
    @Test public void aLearnedInteractionChangesTheScheduleAndCanLoseItAgain(){
        var audit=new MatrixScalesR24.Log();
        var s=new MatrixScalesR24(0,1250,Cut.FULL,audit);
        var m=s.timing;
        int first=-1,after=0,revoked=-1;
        for(int t=1;t<=1200;t++){
            var h=m.heads[0];
            int answer=fixture(s,t,t>700);
            double rho=m.propose(t,12000+t,s,.5);
            if(rho!=.5){
                if(first<0)first=t;
                assertTrue(h.score()>0.&&h.preview!=m.preview);
                if(t>950)after++;
            }
            assertEquals(t-1,h.model.steps);
            m.settle(t,answer);m.settle(t,(answer+6)%K);
            assertEquals(t,h.model.steps);
            if(t==700){
                assertTrue(first>50&&first<700);assertTrue(h.score()>0.);
                assertTrue(m.log.live.own.net()>0&&m.log.live.common.net()>0);
                assertTrue(m.log.live.own.correct()*m.log.live.own.reference>
                        m.log.live.own.hits*m.log.live.own.acts());
            }
            if(t>700&&h.score()==0.&&revoked<0)revoked=t;
        }
        System.out.println("PROBE SYNTHETIC TIMING first="+first+" flip=700 revoked="+revoked+
                " later="+after+" comparison="+m.log.live.own.values());
        assertTrue(revoked>700&&revoked<750);
        m.clear();assertEquals(0,m.heads[0].model.steps);assertEquals(0.,m.heads[0].score(),0.);
        fixture(s,1201,false);
        assertEquals(.5,m.propose(1201,13201,s,.5),0.);
        assertEquals(1,m.actual.filled);
    }
    @Test public void theTwoActualCalendarsReconcileExactlyAgainstBothFullRuns(){
        var d=regime(1640,0,900);
        var audit=new Audit();var raw=new Audit();
        double[] yes=run(DEEP,d,d.size(),Cut.FULL,audit);
        double[] no=run(DEEP,d,d.size(),Cut.NO_TIMING_CREDIT,raw);
        assertEquals(audit.shocks,raw.shocks);assertEquals(audit.changes,raw.changes);
        assertEquals(audit.ranked,raw.ranked);assertEquals(audit.hits,raw.hits);
        var before=new CircuitTimingR24.History();var mixed=new CircuitTimingR24.History();
        var ref=new TimingCreditR24.Counts();var local=new TimingCreditR24.Counts();
        int[] order=new int[K];double[] buf=new double[K];
        int changed=0;
        for(int t=0;t<d.size();t++){
            int at=t*K;
            assertEquals(Double.isNaN(no[at]),Double.isNaN(yes[at]));
            if(Double.isNaN(no[at]))continue;
            System.arraycopy(yes,at,buf,0,K);
            double p=CircuitTimingR24.mass(buf,order);
            int mask=(1<<order[0])|(1<<order[1])|(1<<order[2]);
            System.arraycopy(no,at,buf,0,K);
            double rawMass=CircuitTimingR24.mass(buf,order);
            assertEquals(mask,(1<<order[0])|(1<<order[1])|(1<<order[2]));
            long ordinal=d.ordinals[t];
            boolean a=before.add(ordinal,rawMass),b=mixed.preview(ordinal,rawMass),c=mixed.add(ordinal,p);
            if(p!=rawMass)changed++;
            if(t+1<d.size()){
                int x=(mask>>>(d.draws[t][9]-1))&1;
                ref.compare(a,c,x);local.compare(b,c,x);
            }
        }
        var log=audit.windows.schedules;
        assertEquals(changed,log.adaptive);
        assertEquals(ref.values(),log.live.own.values());
        assertEquals(local.values(),log.live.common.values());
        assertEquals(0,raw.windows.schedules.opened);
        System.out.println("PROBE SYNTHETIC TIMING full="+changed+" events="+ref.values());
        var prefix=run(DEEP,d,837,Cut.FULL,new Audit());
        assertArrayEquals(prefix,Arrays.copyOf(yes,prefix.length),0.);
        assertTrue(log.bands[3].own.paid>400);
        assertEquals(0,log.bands[4].own.paid);
    }
    @Test public void noCreditForImportedRowsStaleTicketsOrAnUnsettledTail(){
        var d=changes(412,310,412,-1,119);
        var a=new Audit();
        run(DEEP,d,311,Cut.FULL,a);
        assertTrue(a.backfill>100);
        assertEquals(0,a.windows.schedules.live.own.paid);
        var b=new Audit();run(DEEP,d,412,Cut.FULL,b);
        assertEquals(b.windows.settled,b.windows.schedules.live.own.paid);
        assertTrue(b.windows.settled>0&&b.windows.settled<=101);
        var h=new MatrixScalesR24(0,300,Cut.FULL,new MatrixScalesR24.Log());
        fixture(h,113,false);h.timing.propose(113,454,h,.4);
        fixture(h,114,true);h.timing.propose(114,455,h,.4);
        h.timing.settle(113,1);assertEquals(0,h.timing.heads[0].model.steps);
        h.timing.settle(114,3);assertEquals(1,h.timing.heads[0].model.steps);
    }
    @Test public void readbackRejectsAChangedDecisionCountAndAChangedPrice(){
        var a=new Audit();var d=regime(640,0,404);
        run(DEEP,d,640,Cut.FULL,a);
        String source=JsonR27.write(a.windows.record());
        for(int key:new int[]{0,7,9,10}){
            var row=(Map<String,Object>)JsonR27.parse(source);
            var text=new StringBuilder();
            TimingReceiptR24.show(text,row);
            assertTrue(text.toString().contains("未计入正式结算"));
            var log=(Map<?,?>)row.get("schedules");
            var bands=(List<?>)log.get("bands");assertEquals(MARKS.length,bands.size());
            var result=(List<Object>)((List<?>)bands.get(0)).get(1);
            result.set(key,((Number)result.get(key)).longValue()+1);
            assertThrows(IllegalStateException.class,()->TimingReceiptR24.show(text,row));
        }
    }
}
