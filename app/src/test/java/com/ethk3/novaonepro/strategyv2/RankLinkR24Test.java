package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;

public final class RankLinkR24Test {
    // Direct elimination for the dense, unwhitened normal equations.
    private static double inverse(double[][] q,double[][] out){
        double det=1;
        for(int j=0;j<4;j++)out[j][j]=1;
        for(int j=0;j<4;j++){
            double d=q[j][j];det*=d;
            for(int k=0;k<4;k++){out[j][k]/=d;q[j][k]/=d;}
            for(int k=0;k<4;k++)if(k!=j){
                double r=q[k][j];
                for(int i=0;i<4;i++){out[k][i]-=out[j][i]*r;q[k][i]-=q[j][i]*r;}
            }
        }
        return det;
    }
    @Test public void lagCorrectionMatchesDenseSolutionAndChargesForAllFourTargets(){
        int n=721;
        var r=new Random(10983);
        var info=new Moment();
        double[][] past=new double[n][4],next=new double[n][4];
        double[] before=new double[4],after=new double[4];
        double[][] a=new double[4][4],c=new double[4][4],g=new double[4][4];
        double[][] v=new double[4][10];
        var first=new RankLinkR24();var second=new RankLinkR24();
        for(int i=0;i<n;i++){
            int y=r.nextInt(10);
            for(int j=0;j<4;j++){
                double s=0;
                for(int k=0;k<10;k++){v[j][k]=r.nextDouble()*2.-1.;s+=v[j][k];}
                for(int k=0;k<10;k++)v[j][k]-=s/10;
                if(j==1)for(int k=0;k<10;k++)v[j][k]+=v[0][k]*.1;
                next[i][j]=v[j][y];after[j]+=v[j][y]/n;
            }
            for(int j=0;j<4;j++){
                past[i][j]=.1*j+.6*next[i][(j+1)%4]-.3*next[i][j];
                before[j]+=past[i][j]/n;
                for(int k=0;k<4;k++)for(int u=0;u<10;u++)g[j][k]+=v[j][u]*v[k][u]/(10.*n);
            }
            info.add(v,0,y);
            if(i<312)first.update(past[i],v,y);else second.update(past[i],v,y);
        }
        for(int j=0;j<4;j++)for(int k=0;k<4;k++){
            if(j==k){a[j][k]++;g[j][k]+=1./n;}
            for(int i=0;i<n;i++){
                a[j][k]+=(past[i][j]-before[j])*(past[i][k]-before[k]);
                c[j][k]+=(past[i][j]-before[j])*(next[i][k]-after[k]);
            }
        }
        double[][] inv=new double[4][4],output=new double[4][4];
        double penalty=4.*Math.log(inverse(a,inv));inverse(g,output);
        double gain=0.;double[] correction=new double[4];
        double[] query={-.2,.14,.81,-.06};
        for(int j=0;j<4;j++)for(int k=0;k<4;k++)for(int i=0;i<4;i++)for(int l=0;l<4;l++){
            double weight=inv[j][i]*c[i][l]*output[l][k];
            gain+=c[j][k]*weight;
            correction[k]+=(query[j]-before[j])*weight;
        }
        var reg=new RankLinkR24.Regression();var estimate=new Estimate();
        for(int pass=0;pass<2;pass++){
            estimate.fit(info,0);double[] base=estimate.coefficient.clone();
            reg.reset();
            assertFalse(reg.project(query,estimate));
            reg.observe(first);reg.observe(second);
            assertTrue(reg.project(query,estimate));
            assertEquals(penalty,reg.penalty,1.e-10);assertEquals(gain,reg.gain,1.e-10);
            for(int k=0;k<4;k++)assertEquals(base[k]+(1.-penalty/gain)*correction[k],
                    estimate.coefficient[k],1.e-10);
        }
        first.clear();second.clear();
        for(int i=0;i<80;i++)first.update(new double[4],v,i%10);
        estimate.fit(info,0);double[] original=estimate.coefficient.clone();
        reg.reset();reg.observe(first);reg.observe(second);
        assertFalse(reg.project(query,estimate));assertArrayEquals(original,estimate.coefficient,0.);
    }

    @Test public void neverConnectOverAHoleOrBackfillAnUnavailablePreviousResponse(){
        var dataset=RankSurfaceR24Test.data(480,292,152,14,-1,false);
        var clock=new OrbitSpectrumR24.Clock(dataset);
        double[] a={1,2,3,4,5,6,7,8,9,10},b={1,4,2,9,7,3,5,6,10,8};
        var report=new Audit();
        var predictor=new RankSurfaceR24(Cut.FULL,report);
        for(int t=0;t<dataset.size();t++){
            boolean reset=clock.advance(t);
            predictor.settle(clock,dataset.draws,0,reset);
            int n=report.edges;
            if(t==217)continue;
            predictor.issue(t,false,a,b,0,new double[10],0);
            assertEquals("t="+t,t==0||reset||t==153||t==218?0:1,report.edges-n);
        }
        assertEquals(1,report.late);
    }
}
