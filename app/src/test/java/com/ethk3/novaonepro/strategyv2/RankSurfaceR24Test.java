package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class RankSurfaceR24Test {
    static Node model(String name){
        return op(name,leaf("crosscond",3),leaf("fdecay",2,128));
    }
    static PolicySpecR27 spec(Node n){
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.3,1,false,0,0,
                IdeaFamilyR27.meta("I13","TEST",0,314,"Clock and intervention test"));
    }
    static ReplayDatasetR27 data(int size,int gap,int slow,int delay,int flip,boolean live){
        var source=CausalRowsR24Test.dataset(size,gap,-1,size+1);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        Random random=new Random(15703);
        for(int i=0;i<size;i++){
            int[] d={1,2,3,4,5,6,7,8,9,10};
            for(int j=9;j>0;j--){int k=random.nextInt(j+1),y=d[j];d[j]=d[k];d[k]=y;}
            if(i==flip){int a=d[0];d[0]=d[2];d[2]=a;}
            long time=source.openTimeR31[i];
            if(live&&i==size-1)rows.add(new ReplayDatasetR27.Row("PLACEHOLDER",source.ordinals[i],d));
            else rows.add(new ReplayDatasetR27.Row(source.issues[i],source.ordinals[i],d,time,
                    time+5000+(i==slow?delay*60000L:0),ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] run(String name,ReplayDatasetR27 d,int size,Cut cut,Audit audit){
        int n=d.size()*10;double[] out=new double[n];
        RankSurfaceR24.run(model(name),d,1,d.draws,size,out,new double[n],new double[n],cut,audit);
        return out;
    }
    @Test public void actualOperatorContractRejectsDescriptorsAndPreservesFamilyIdentity(){
        var a=model(JOINT);var b=model(AREA);
        assertTrue(BirthGateR27.candidateContract(spec(a)).ok);
        assertTrue(CreationBudgetR31.costUnits(spec(a),1)>WORK);
        var rel=new FormulaMechanismR24(spec(a));
        assertTrue(rel.substantive);
        assertNotEquals(rel.idea,new FormulaMechanismR24(spec(b)).idea);
        var c=op(JOINT,leaf("crosscond",6),leaf("fdecay",3,32));
        assertEquals(rel.strategy,new FormulaMechanismR24(spec(c)).strategy);
        for(var bad:Arrays.asList(op(JOINT,leaf("gap",2),leaf("gap",6)),
                op(AREA,leaf("trans1"),leaf("bigsmall",3,8)),op(AREA,a,b),
                op(JOINT,leaf("trans2"),leaf("regime",8)))){
            assertThrows(IllegalArgumentException.class,()->type(bad));
        }
        assertNotNull(rangeAndCausality(op(JOINT,leaf("crosscond",11),leaf("freq",3,8))));
        assertEquals(spec(a).policyHash(),PolicySpecR27.parse(spec(a).fullJson()).policyHash());
        assertSame(a,ArrivalGraphR24.project(a,ArrivalGraphR24.BOTH));
    }
    @Test public void receiptCannotLeakBackwardOrBeAssignedTwice(){
        int n=721,slow=431,delay=17;
        var d=data(n,-1,slow,delay,-1,false);var other=data(n,-1,slow,delay,slow,false);
        for(String law:new String[]{JOINT,AREA}){
            Audit audit=new Audit();double[] a=run(law,d,n,Cut.FULL,audit);
            double[] b=run(law,other,n,Cut.FULL,null);
            assertEquals(audit.contrasts,audit.receipts+audit.pending+audit.expired+audit.cleared);
            assertTrue(audit.receipts>470&&audit.interactions>0&&audit.late==1);
            assertEquals(1,audit.path.late);assertEquals(1,audit.window.late);
            int stop=(slow+delay+1)*10;
            assertArrayEquals(Arrays.copyOf(a,stop),Arrays.copyOf(b,stop),0.);
            assertFalse(Arrays.equals(a,b));
            double[] prefix=run(law,d,slow+delay+1,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(a,stop),Arrays.copyOf(prefix,stop),0.);
            for(int i=stop;i<prefix.length;i++)assertTrue(Double.isNaN(prefix[i]));
            for(int i=0;i<n;i++)if(!Double.isNaN(a[10*i])){
                double sum=0.;
                for(int j=0;j<10;j++){
                    assertTrue(Double.isFinite(a[10*i+j])&&a[10*i+j]>0.);sum+=a[10*i+j];
                }
                assertEquals(1.,sum,1.e-12);
            }
        }
    }
    @Test public void deadlinesAndHardBreaksCloseOnlyTheirOwnTickets(){
        for(int wait:new int[]{WAIT-1,WAIT}){
            var d=data(600,-1,241,wait,-1,false);
            Audit audit=new Audit();run(JOINT,d,600,Cut.FULL,audit);
            assertEquals(wait==WAIT?1:0,audit.expired);
            assertEquals(wait==WAIT?0:1,audit.late);
            assertEquals(audit.contrasts,audit.receipts+audit.pending+audit.expired);
        }
        var d=data(600,252,241,25,-1,false);var changed=data(600,252,241,25,240,false);
        Audit audit=new Audit();var a=run(JOINT,d,600,Cut.FULL,audit);
        var b=run(JOINT,changed,600,Cut.FULL,null);
        assertTrue(audit.cleared>0);
        assertArrayEquals(Arrays.copyOfRange(a,2520,6000),Arrays.copyOfRange(b,2520,6000),0.);
    }
    @Test public void liveAndFreshlyDecodedPolicyAgreeAfterLateTrainingReceipts(){
        int n=881;
        var d=data(n,-1,737,6,-1,false);var forecast=data(n,-1,737,6,n-1,true);
        for(String kind:new String[]{JOINT,AREA}){
            var p=spec(model(kind));
            var old=PolicySpecR27.parse(p.fullJson());
            try(var cache=new FeatureCacheR27(d);var live=new FeatureCacheR27(forecast)){
                var ref=ReplayEvaluatorR27.run(p,cache,d.draws,1,0,n);
                double[] now=ReplayEvaluatorR27.predictNext(old,live,1);
                assertFalse(ref.skipped[n-1]);
                for(int k=0;k<10;k++)assertEquals(ref.lastProbs[k],now[k],0.);
                for(int k=0;k<3;k++)assertEquals(ref.k3[3*(n-1)+k],now[k+10],0.);
                assertEquals(ref.act[n-1]?1:0,now[13],0.);
                var labels=ReplayEvaluatorR27.shuffledLabels(d,0,n,33);
                var stale=ReplayEvaluatorR27.scores(p,cache);
                var fresh=ReplayEvaluatorR27.run(p,cache,labels,1,0,n);
                var control=ReplayEvaluatorR27.run(p,stale,d,labels,1,0,n);
                assertArrayEquals(fresh.pActual,control.pActual,0.);
                assertFalse(Arrays.equals(ref.pActual,fresh.pActual));
            }
        }
    }
    // Strictly controlled mechanism check, no empirical performance claim.
    // A balanced alternation supplies a recoverable lag. A separate
    // experiment draws a fresh corner each time, independently of
    // that lag. In both cases agreement switches to opposition.
    private static int[] interaction(Cut cut,boolean alternating){
        int count=1200;
        var d=data(count,-1,-1,0,-1,false);
        var clock=new OrbitSpectrumR24.Clock(d);
        var a=new Audit();var fit=new RankSurfaceR24(cut,a);
        int[][] labels=new int[count][10];
        int[] hit=new int[2],acts=new int[2],order=new int[10];
        double[] s=new double[10],u=new double[10],p=new double[10];
        Random r=new Random(9919),independent=new Random(1409);
        for(int t=0;t<count;t++){
            boolean reset=clock.advance(t);fit.settle(clock,labels,0,reset);
            int[] v={0,1,2,3,4,5,6,7,8,9};
            for(int k=9;k>0;k--){int j=r.nextInt(k+1),x=v[k];v[k]=v[j];v[j]=x;}
            for(int j=0;j<10;j++){
                s[v[j]]=j>=8?0:j<4?-1:1;
                u[v[j]]=j>=8?0:(j&2)==0?-1:1;
            }
            boolean issued=fit.issue(t,false,s,u,0,p,0);
            int sign=(alternating?t&1:independent.nextInt(2))*6;
            if(t>=600)sign^=2;
            int y=v[sign+r.nextInt(2)];
            for(int j=0;j<10;j++)labels[t][j]=(y+j)%10+1;
            if(issued&&t%600>=300){
                ReplayEvaluatorR27.top3(p,order);
                acts[t/600]++;
                if(y==order[0]||y==order[1]||y==order[2])hit[t/600]++;
            }
        }
        return new int[]{hit[0],hit[1],acts[0],acts[1],a.jointChanges,a.usedEdges};
    }
    @Test public void switchedLawRequiresInteractionAndIndependentChangeBoundary(){
        int[] full=interaction(Cut.DENSE_ONLY,false),simple=interaction(Cut.MAIN_ONLY,false),
                fixed=interaction(Cut.DENSE_UNSPLIT,false);
        System.out.println("R24_CONTROLLED_SURFACE "+Arrays.toString(full)+" main="+Arrays.toString(simple)
                +" fixed="+Arrays.toString(fixed));
        assertEquals(300,full[2]);assertEquals(300,full[3]);assertTrue(full[4]>0);
        for(int k=0;k<2;k++)assertTrue(full[k]>180&&full[k]>simple[k]+45);
        assertTrue(full[1]>fixed[1]+60);
        // The independently learned residual path may itself
        // recover the reversal. Keep both factorial comparisons.
        var active=interaction(Cut.FULL,false);var unsplit=interaction(Cut.UNSPLIT,false);
        System.out.println("R24_CONTROLLED_RESPONSE "+Arrays.toString(active)+" fixed="+Arrays.toString(unsplit));
        assertEquals(300,active[2]);assertEquals(300,active[3]);assertTrue(active[4]>0);
        for(int k=0;k<2;k++)assertTrue(active[k]>180&&active[k]>simple[k]+45);
        assertTrue(active[1]>fixed[1]+60);
        assertTrue(unsplit[1]>fixed[1]+60);assertEquals(0,unsplit[4]);
    }
    @Test public void earlierMarkProvidesDistinctForecastInformationEvenWithoutSplitting(){
        int[] full=interaction(Cut.FULL,true),simple=interaction(Cut.MAIN_ONLY,true),
                fixed=interaction(Cut.UNSPLIT,true),without=interaction(Cut.NO_LINK,true);
        System.out.println("R24_CONTROLLED_LINK "+Arrays.toString(full)+" main="+Arrays.toString(simple)
                +" fixed="+Arrays.toString(fixed)+" unlinked="+Arrays.toString(without));
        assertEquals(300,full[2]);assertEquals(300,full[3]);assertTrue(full[4]>0);
        for(int k=0;k<2;k++){
            assertTrue(full[k]>180&&full[k]>simple[k]+45);
            assertTrue(full[k]>without[k]+60);
            assertTrue(fixed[k]>without[k]+60);
        }
        assertTrue(full[5]>600);assertTrue(fixed[5]>600);assertEquals(0,without[5]);
    }
}
