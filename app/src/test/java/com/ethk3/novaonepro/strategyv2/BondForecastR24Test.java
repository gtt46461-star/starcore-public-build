package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;
import static com.ethk3.novaonepro.strategyv2.BondNetworkR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class BondForecastR24Test {
    static Node branch(String kind){return op(kind,leaf("slot_word",4,25));}
    static double score(Network n,Context x,int y,double[] weights,int at,double value){
        double old=weights[at];var f=new Tape();weights[at]=old+value;
        n.predict(x,f,Cut.FULL,20);weights[at]=old;
        return StrictMath.log(f.p[y]);
    }
    static double derivative(Network n,Context x,int y,double[] weights,int at){
        return (score(n,x,y,weights,at,1.e-5)-score(n,x,y,weights,at,-1.e-5))/2.e-5;
    }
    @Test public void bothHiddenGradientsMatchFiniteDifferencesUsingOnlyTheFrozenJacobian(){
        var d=ReplayDatasetR27.synthetic(40,913,null);
        var raw=new DrawAlgebraR24.Frame();double[] v=new double[END];
        assertTrue(raw.coordinates(d,20,v));
        var x=new Context();x.set(raw,v,3,25);
        for(boolean odd:new boolean[]{false,true}){
            var model=new Network(2,1,odd);
            for(int j=0;j<model.fields.length;j++)model.fields[j]=StrictMath.sin(j*.13+j*j*.001);
            for(int j=0;j<model.fields.length;j+=WIDTH)project(model.fields,j,odd,new double[K]);
            int a=x.edges[4]+STRIDE,b=2;
            var f=new Tape();model.predict(x,f,Cut.FULL,20);
            double grad1=derivative(model,x,8,model.first,a),grad2=derivative(model,x,8,model.next,b);
            assertTrue(Math.abs(grad1)>1.e-6&&Math.abs(grad2)>1.e-6);
            // Delayed label after the live parameters have moved. The
            // receipt must still use the factors of the original issue.
            Arrays.fill(model.fields,0);model.first[a]+=.1;model.next[b]-=.08;
            double before1=model.first[a],before2=model.next[b];
            model.learn(x,f,8,20,26,Cut.FULL);
            double trust=decay(1,5),rate=trust/StrictMath.sqrt(1+trust/K);
            assertEquals(grad1,(model.first[a]-before1)*(1+EDGES+EXTRA)/rate,1.e-8);
            assertEquals(grad2,(model.next[b]-before2)*(1+HIDDEN)/rate,1.e-8);
            for(int at=0;at<model.fields.length;at+=WIDTH){
                double[] copy=model.fields.clone();project(copy,at,odd,new double[K]);
                assertArrayEquals(copy,model.fields,1.e-12);
            }
        }
    }
    static ReplayDatasetR27 planted(int n,int mode){
        var d=ReplayDatasetR27.synthetic(n,3374,null);
        int[][] x=new int[n][];
        for(int i=0;i<n;i++){
            x[i]=d.draws[i].clone();
            if(i<4)continue;
            int m=0;while(x[i-3][m]!=x[i-1][3])m++;
            int other=0;while(x[i-2][other]!=x[i-1][7])other++;
            int endpoint=mode==0?m^1:(m+(mode==2&&other<5?9:1))%10;
            int desired=x[i-3][endpoint],s=0;
            while(x[i][s]!=desired)s++;
            x[i][s]=x[i][0];x[i][0]=desired;
        }
        return d.withDraws(x);
    }
    static double[] run(ReplayDatasetR27 d,String kind,Cut cut,BondForecastR24.Audit a){
        double[] x=new double[d.size()*10];
        BondForecastR24.fill(branch(kind),d,1,d.draws,d.size(),x,cut,a);
        return x;
    }
    static double loss(double[] p,int from,int to,int[][] x){
        double loss=0;
        for(int t=from;t<to;t++){
            double sum=0;
            for(int j=0;j<10;j++)sum+=p[10*t+j];
            assertEquals(1,sum,1.e-11);loss-=StrictMath.log(p[10*t+x[t][0]-1]);
        }
        return loss/(to-from);
    }
    @Test public void removingThePairOrItsOrientationChangesTheActualForecast(){
        for(int mode=0;mode<3;mode++){
            var d=planted(3900,mode);
            String kind=mode==0?EVEN:ODD;
            var audit=new BondForecastR24.Audit();
            var q=run(d,kind,Cut.FULL,audit);
            assertEquals(3896,audit.offered);assertEquals(3895,audit.learned);assertEquals(3894,audit.settled);
            assertNotNull(audit.example);
            double actual=loss(q,2000,d.size(),d.draws);
            double simpler=loss(run(d,kind,Cut.NO_PAIR,null),2000,d.size(),d.draws);
            double reverse=loss(run(d,mode==0?ODD:EVEN,Cut.FULL,null),2000,d.size(),d.draws);
            double matrix=loss(run(d,kind,Cut.NO_CONTEXT,null),2000,d.size(),d.draws);
            double fixed=loss(run(d,kind,Cut.FIXED_EMBEDDING,null),2000,d.size(),d.draws);
            String s=mode+" full="+actual+" single="+simpler+" reverse="+reverse+" matrix="+matrix+" frozen="+fixed;
            System.out.println("R24_SYNTHETIC_BOND "+s);
            assertTrue(s,actual<simpler);
            if(mode<2)assertTrue(s,actual<reverse);
            if(mode==2)assertTrue(s,actual<matrix&&actual<fixed);
        }
    }
    @Test public void lateReopenAndRelabellingHaveExactlyTheSameOutputOnTheirCommonPrefix(){
        var d=ReceiptMatrixR24Test.mixed(1793,934,-1,721113);
        var later=ReceiptMatrixR24Test.mixed(1793,934,1653,721113);
        int[][] digits=new int[d.size()][K];
        for(int i=0;i<digits.length;i++)for(int j=0;j<K;j++)digits[i][j]=11-d.draws[i][j];
        for(String kind:new String[]{EVEN,ODD}){
            var a=new BondForecastR24.Audit();var score=run(d,kind,Cut.FULL,a);
            assertTrue(a.resets>0&&a.delayed>0&&a.expired>0&&a.lags[1]>0&&a.learned>=a.settled);
            var newLabel=run(later,kind,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(score,16540),Arrays.copyOf(newLabel,16540),0);
            var mapping=run(d.withDraws(digits),kind,Cut.FULL,null);
            for(int i=0;i<digits.length;i++)for(int j=0;j<K;j++)
                assertEquals(score[i*K+j],mapping[i*K+9-j],0);
            var b=new BondForecastR24.Audit();run(d,kind,Cut.NO_DELAY,b);
            assertEquals(0,b.delayed);assertEquals(0,b.lags[1]);
            var frozen=run(d,kind,Cut.FROZEN,null);
            for(double q:frozen)if(Double.isFinite(q))assertEquals(.1,q,1.e-12);
        }
    }
}
