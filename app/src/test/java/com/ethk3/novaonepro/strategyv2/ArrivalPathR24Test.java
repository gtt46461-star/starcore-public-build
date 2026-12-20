package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ArrivalPathR24.*;

public final class ArrivalPathR24Test {
    static double[] compute(ReplayDatasetR27 d,Node atom,int end,Cut cut,int[][] y,Audit a){
        double[] out=new double[10*d.size()];
        fill(op(transform(atom.op),atom),d,1,y,end,out,cut,a);
        return out;
    }
    static boolean visible(ReplayDatasetR27 d,int t,int i){
        return i>=0&&i<t&&d.consecutive(t,t-i)&&d.recordedDrawKnownByR341(i,d.causal.before(t));
    }
    // Independent all-pairs reconstruction at each cutoff, with a different
    // normalization order from the incremental implementation.
    static double[] enumerate(ReplayDatasetR27 d,int t,int src,int lag){
        int p=t-lag;
        while(p>=t-5*lag&&!visible(d,t,p))p-=lag;
        if(p<t-5*lag)return null;
        int[][] a=new int[10][10],b=new int[10][10];
        for(int r=lag;r<t;r++){
            if(!visible(d,t,r)||!visible(d,t,r-lag))continue;
            int k=d.draws[r-lag][src]-1;
            a[k][d.draws[r][src]-1]++;
            b[k][d.draws[r][0]-1]++;
        }
        double[] u=new double[10];u[d.draws[p][src]-1]=1;
        for(int i=p;i<t;i+=lag){
            double[] v=new double[10];
            int[][] m=i+lag==t?b:a;
            for(int j=0;j<10;j++){
                int n=10;
                for(int k=0;k<10;k++)n+=m[j][k];
                for(int k=0;k<10;k++)v[k]+=(1+m[j][k])*u[j]/n;
            }
            u=v;
        }
        double min=1,max=0;
        for(double x:u){min=Math.min(min,x);max=Math.max(max,x);}
        return p!=t-lag&&max-min<1.e-10?null:u;
    }
    @Test public void sumProductMatchesIndependentEnumerationAtEveryDecisionIncludingOutOfOrderEvents(){
        var d=ReceiptMatrixR24Test.mixed(546,278,-1,325);
        for(Node atom:new Node[]{leaf("crosscond",5),leaf("trans1"),leaf("trans2")}){
            var a=new Audit();var rows=compute(d,atom,d.size(),Cut.FULL,d.draws,a);
            int lag=atom.op.equals("trans2")?2:1;
            assertTrue(a.late>0&&a.reopened>0&&a.propagated>0&&a.restarts==1);
            int bridged=0;
            var drop=compute(d,atom,d.size(),Cut.NO_PATH,d.draws,null);
            for(int t=0;t<d.size();t++){
                double[] q=enumerate(d,t,atom.ints.length>0?4:0,lag);
                if(q==null){
                    for(int j=0;j<10;j++)assertTrue(Double.isNaN(rows[10*t+j]));
                    continue;
                }
                assertArrayEquals(q,Arrays.copyOfRange(rows,t*10,t*10+10),1.e-13);
                if(!visible(d,t,t-lag)){assertTrue(Double.isNaN(drop[10*t]));bridged++;}
                else assertEquals(drop[t*10],rows[t*10],0);
            }
            assertEquals(a.propagated,bridged);
        }
    }
    @Test public void delayedWindowsCountEachVisibleEndpointOnlyForItsRemainingLife(){
        var d=ReceiptMatrixR24Test.mixed(733,330,-1,735);
        var win=compute(d,leaf("freq",4,32),d.size(),Cut.FULL,d.draws,null);
        var mean=compute(d,leaf("meangap",4,32),d.size(),Cut.FULL,d.draws,null);
        var both=compute(d,leaf("freqnb",1,32),d.size(),Cut.FULL,d.draws,null);
        var reg=compute(d,leaf("regime",32),d.size(),Cut.FULL,d.draws,null);
        var ema=compute(d,leaf("fdecay",4,32),d.size(),Cut.FULL,d.draws,null);
        var age=compute(d,leaf("gap",4),d.size(),Cut.FULL,d.draws,null);
        for(int t=0;t<d.size();t++){
            int n=0,matches=0,pairs=0,all=0;
            double[] x=new double[10],u=new double[10],v=new double[10],last=new double[10];
            double w=0;
            for(int r=0;r<t;r++)if(visible(d,t,r)){
                int digit=d.draws[r][3]-1;
                double z=Math.pow(.5,(t-1-r)/32.);
                last[digit]=r+1;
                v[digit]+=z;w+=z;all++;
                if(t-r>32)continue;
                x[digit]++;n++;u[d.draws[r][9]-1]+=.5;u[d.draws[r][1]-1]+=.5;
                if(!visible(d,t,r-1))continue;
                pairs++;
                for(int j=0;j<10;j++)if(d.draws[r][j]==d.draws[r-1][j])matches++;
            }
            for(int j=0;j<10;j++){
                int k=t*10+j;
                assertEquals(x[j]/n,win[k],0);
                assertEquals(n==0?Double.NaN:Math.min(1,n/(x[j]+1)/30.),mean[k],1e-14);
                assertEquals(u[j]/n,both[k],0);
                assertEquals(matches/(10.*pairs),reg[k],0);
                assertEquals(v[j]/w,ema[k],1.e-13);
                assertEquals(all==0?Double.NaN:last[j]==0?1:Math.min(1,(t+1-last[j])/100.),age[k],0);
            }
        }
    }
    @Test public void lateLabelsAndSealedSuffixAreInertUntilTheyBecomeVisible(){
        int n=744,late=107,seen=late+172;
        var d=ReceiptMatrixR24Test.mixed(n,-1,-1,815);
        var changed=ReceiptMatrixR24Test.mixed(n,-1,late,815);
        var atom=leaf("crosscond",2);
        double[] a=compute(d,atom,n,Cut.FULL,d.draws,null);
        double[] b=compute(changed,atom,n,Cut.FULL,changed.draws,null);
        assertFalse(visible(d,seen-1,late));assertTrue(visible(d,seen,late));
        assertArrayEquals(Arrays.copyOf(a,seen*10),Arrays.copyOf(b,seen*10),0);
        assertFalse(Arrays.equals(a,b));
        int stop=385;
        var y=d.draws.clone();Arrays.fill(y,stop-1,n,null);
        var prefix=compute(d,atom,stop,Cut.FULL,y,null);
        assertArrayEquals(Arrays.copyOf(a,stop*10),Arrays.copyOf(prefix,stop*10),0);
        for(int i=10*stop;i<prefix.length;i++)assertTrue(Double.isNaN(prefix[i]));
        assertFalse(Arrays.equals(a,compute(d,atom,n,Cut.ON_TIME_ONLY,d.draws,null)));
        assertFalse(Arrays.equals(a,compute(d,atom,n,Cut.FROZEN,d.draws,null)));
        assertFalse(Arrays.equals(a,compute(d,atom,n,Cut.FULL,
                ReplayEvaluatorR27.shuffledLabels(d,0,n,280),null)));
    }
    @Test public void timelyHistoryMatchesLegacyAndTheClockOnlyChangeDoesNotInventAFamily(){
        var d=ReplayDatasetR27.synthetic(1500,360,null);
        try(var c=new FeatureCacheR27(d)){
            for(Node n:new Node[]{leaf("trans1"),leaf("trans2"),leaf("crosscond",4),leaf("freq",3,8),
                    leaf("freqnb",2,32),leaf("gap",5),leaf("gaprank",8),leaf("meangap",6,128),
                    leaf("regime",32),leaf("fdecay",2,32)}){
                var alt=op(transform(n.op),n);
                assertEquals(type(n),type(alt));
                assertArrayEquals(n.toString(),eval(n,c,1),eval(alt,c,1),1e-13);
            }
        }
        var p=RankResponseR24Test.source(.02);
        var old=p.withAst(op("mul",p.ast,leaf("freq",2,8)),p.meta);
        var window=ArrivalGraphR24.project(old.ast,ArrivalGraphR24.WINDOW);
        var both=ArrivalGraphR24.project(old.ast,ArrivalGraphR24.BOTH);
        assertSame(both,ArrivalGraphR24.project(both,ArrivalGraphR24.BOTH));
        assertEquals(new FormulaMechanismR24(old).strategy,new FormulaMechanismR24(old.withAst(window,old.meta)).strategy);
        assertNotEquals(new FormulaMechanismR24(old).strategy,new FormulaMechanismR24(old.withAst(both,old.meta)).strategy);
        assertThrows(IllegalArgumentException.class,()->type(op(PATH,leaf("regime",8))));
        assertThrows(IllegalArgumentException.class,()->type(op(WINDOW,leaf("crosscond",1))));
        assertThrows(IllegalArgumentException.class,()->type(op(PATH,op(PATH,leaf("trans1")))));
        assertNotNull(rangeAndCausality(op(WINDOW,leaf("freq",1,7))));
    }
    @Test public void livePredictionAfterDelayMatchesFreshReplayAndRespectsRandomizedLabels(){
        var d=CausalRowsR24Test.dataset(1201,-1,1199,1301);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<1200;i++)
            rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],d.draws[i],d.openTimeR31[i],d.knownAtR31[i],
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        rows.add(new ReplayDatasetR27.Row("PLACEHOLDER",d.ordinals[1200],d.draws[6].clone()));
        var placeholder=ReplayDatasetR27.of(rows);
        var p=RankResponseR24Test.source(.025);
        var s=p.withAst(op(PATH,p.ast),p.meta);
        assertTrue(BirthGateR27.candidateContract(s).ok);
        assertTrue(CreationBudgetR31.costUnits(s,1)>WORK);
        try(var f=new FeatureCacheR27(d);var live=new FeatureCacheR27(placeholder)){
            var ref=ReplayEvaluatorR27.run(s,f,d.draws,s.temperature,0,1201);
            double[] now=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(s.fullJson()),live,s.temperature);
            assertFalse(ref.skipped[1200]);
            for(int j=0;j<10;j++)assertEquals(ref.lastProbs[j],now[j],0);
            for(int j=0;j<3;j++)assertEquals(ref.k3[3600+j],now[j+10],0);
            assertEquals(ref.act[1200]?1:0,now[13],0);
            var permuted=ReplayEvaluatorR27.shuffledLabels(d,0,1201,323);
            var stale=ReplayEvaluatorR27.scores(s,f);
            var re=ReplayEvaluatorR27.run(s,stale,d,permuted,s.temperature,0,1201);
            var fromScratch=ReplayEvaluatorR27.run(s,f,permuted,s.temperature,0,1201);
            assertArrayEquals(re.pActual,fromScratch.pActual,0);
            assertFalse(Arrays.equals(ref.pActual,fromScratch.pActual));
        }
    }
}
