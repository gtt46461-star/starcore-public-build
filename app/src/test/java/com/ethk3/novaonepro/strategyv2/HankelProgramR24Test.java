package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;

/** Controlled temporal relationships. Each outcome is assigned after
 * issuing the two forecasts. No claims, qualifications or live actions. */
public final class HankelProgramR24Test {
    static void block(int first,int length,int row,double[] z,int[] symbols){
        int j=first+(row-first+1)%length;
        z[N*row+symbols[row]]=1.;z[N*row+symbols[j]]=-1.;
    }
    static int[] input(Random rng,double[] a,double[] b){
        int[] symbols=new int[N];
        for(int i=0;i<N;i++){
            int j=rng.nextInt(i+1);
            symbols[i]=symbols[j];symbols[j]=i;
        }
        for(int i=0;i<6;i++)block(0,6,i,a,symbols);
        for(int i=6;i<N;i++)block(6,4,i,b,symbols);
        return symbols;
    }
    static void result(int[] labels,int[] symbols,int u,int v){
        for(int r=0;r<6;r++)labels[r]=1+symbols[(r+(u>0?0:1))%6];
        for(int r=6;r<N;r++)labels[r]=1+symbols[6+(r-6+(v>0?0:1))%4];
    }
    static int hit(double[] p,int number){
        if(!Double.isFinite(p[0]))return 0;
        int[] ranks=new int[N];
        ReplayEvaluatorR27.top3(p,ranks);
        for(int i=0;i<3;i++)if(number-1==ranks[i])return 1;
        return 0;
    }
    static int sign(Random r){return r.nextBoolean()?1:-1;}
    static HankelProgramR24 trial(boolean path,int span,int seed,boolean guard){
        return trial(path,span,seed,guard,Cut.FULL);
    }
    static HankelProgramR24 trial(boolean path,int span,int seed,boolean guard,Cut arm){
        int n=3*span;var data=ReplayDatasetR27.synthetic(n,18,null);
        var linear=new HankelProgramR24(path,1,n,Cut.RAW_LINEAR);
        var full=new HankelProgramR24(path,1,n,arm);
        int[] u=new int[n],v=new int[n],a=new int[3],b=new int[3],before=new int[3],after=new int[3];
        int[][] labels=new int[n][N];int[] exposed=new int[3],both=new int[3];
        var clock=new OrbitSpectrumR24.Clock(data);
        var rng=new Random(seed);
        for(int t=0;t<n;t++){
            boolean reset=clock.advance(t);linear.receive(clock,labels,reset);full.receive(clock,labels,reset);
            var x=new double[CELLS];var y=x.clone();
            int[] symbols=input(rng,x,y);
            double[] p=new double[N],q=new double[N];
            Arrays.fill(p,Double.NaN);Arrays.fill(q,Double.NaN);
            full.issue(t,x,y,p,0);linear.issue(t,x,y,q,0);
            int phase=t/span;
            int answer=t<2?0:path?v[t-1]*u[t-2]-v[t-2]*u[t-1]:v[t-1]*v[t-2];
            u[t]=answer==0?sign(rng):Integer.signum(answer)*(phase==1?-1:1);
            v[t]=sign(rng);
            result(labels[t],symbols,u[t],v[t]);
            if(t%span>=span/3){
                int win=hit(p,labels[t][0]),control=hit(q,labels[t][0]);
                a[phase]+=win;b[phase]+=control;
                if(Double.isFinite(p[0])){
                    exposed[phase]++;
                    if(Double.isFinite(q[0])){
                        both[phase]++;after[phase]+=win;before[phase]+=control;
                    }
                }
            }
        }
        full.verify();linear.verify();
        String report="path="+path+" hits="+Arrays.toString(a)+" of "+Arrays.toString(exposed)
                +" baseline="+Arrays.toString(b)+" common="+Arrays.toString(both)
                +" "+Arrays.toString(before)+"->"+Arrays.toString(after)
                +" proposed="+full.offered+" accepted="+full.paid+" removed="+full.renewed
                +" reuse="+full.recovered+" refit="+full.redrawn+"/"+full.rebuilt+" depth="+full.maxDepth+" gain="+full.added+" edits="+full.edits+" "+full.won+"/"+full.lost;
        System.out.println("CONTROLLED_TEMPORAL "+report);
        if(guard){
            assertTrue(report,full.paid>0&&full.renewed>0&&full.added>0.);
            if(arm==Cut.NO_RANGE){
                // The isolated stack is required to relearn a reversed
                // term even when all expanding bases are disabled.
                assertTrue(report,full.recovered>0&&full.rebuilt>0);
                assertEquals(0,full.windows.used);
            }else{
                var w=full.windows;
                System.out.println("R24_SYNTHETIC_RANGES "+path+" "+w.snapshot());
                assertTrue(report,w.maxScale>=1120&&w.born>=5&&w.used>0&&w.whole>0&&w.target>0);
                assertTrue(report,w.obsoleted>0&&w.changes>0&&w.localBorn>0&&w.localUsed>0);
                assertTrue(report,w.won>w.lost&&full.inversions>0);
                assertTrue(report,full.recovered>0&&full.rebuilt>0
                        ||full.rejectedReversals+full.unresolvedReversals>0&&w.localUsed>span&&after[2]>before[2]);
            }
            for(int i=0;i<3;i++){
                assertTrue(report,a[i]>b[i]);
                assertTrue(report,both[i]>span/2&&after[i]>before[i]);
            }
        }
        return full;
    }
    @Test public void reversalRequiresFreshAdmissionsAndRetirements(){
        for(boolean path:new boolean[]{false,true}){
            trial(path,480,1075,true,Cut.NO_RANGE);
            trial(path,480,1075,true,Cut.FULL);
        }
    }
}
