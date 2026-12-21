package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapBalanceR24.*;

public final class RemapBalanceR24Test {
    static double[] design(Random r){
        var f=new double[MAX*CELLS];
        var p=new int[K];
        for(int k=0;k<MAX;k++){
            RemapTensorR24Test.shuffle(r,p);
            double strength=.5*r.nextDouble();
            for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                f[k*CELLS+i*K+j]=(1.-strength)/K+(p[i]==j?strength:0.);
        }
        return f;
    }
    static void valid(double[] posterior){
        for(int i=0;i<K;i++){
            double row=0.,col=0.;
            for(int j=0;j<K;j++){
                assertTrue(posterior[i*K+j]>0.);
                row+=posterior[i*K+j];col+=posterior[j*K+i];
            }
            assertEquals(1.,row,1.e-12);assertEquals(1.,col,1.e-12);
        }
    }
    @Test public void implicitTargetProjectionMatchesExplicitFullNormalEquations(){
        var r=new Random(189);
        int s=7;
        var fit=new RemapBalanceR24(s,Cut.FULL);
        double[][] g=new double[DIM][DIM];double[] rhs=new double[DIM];
        for(int k=0;k<DIM;k++)g[k][k]=1.;
        for(int t=0;t<80;t++){
            int read=r.nextInt(1<<MAX)|1;
            var raw=design(r);
            var f=new Receipt();fit.predict(read,raw,0,f);
            valid(f.issued);
            int[] y=new int[K];RemapTensorR24Test.shuffle(r,y);
            double[][] columns=new double[DIM][CELLS];
            for(int k=0;k<MAX;k++)if(((read>>>k)&1)!=0){
                for(int v=0;v<CELLS;v++)columns[k][v]=raw[k*CELLS+v]-(k==0?.1:raw[v]);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                    columns[k+MAX][i*K+j]=columns[k][s*K+j]*(i==s?1.:-1./9.);
            }
            for(int q=0;q<CELLS;q++){
                double residual=(y[q/K]==q%K?1.:0.)-raw[q];
                for(int k=0;k<DIM;k++){
                    rhs[k]+=columns[k][q]*residual;
                    for(int j=0;j<DIM;j++)g[k][j]+=columns[k][q]*columns[j][q];
                }
            }
            fit.learn(read,raw,0,f,y,false);
            double[] b=fit.coefficients();
            for(int k=0;k<DIM;k++){
                double est=0.;
                for(int j=0;j<DIM;j++)est+=g[k][j]*b[j];
                assertEquals(rhs[k],est,1.e-9);
            }
        }
        assertEquals(80,fit.learned);
    }
    @Test public void differentDurationsCanReverseTheirRoleAndOldReceiptsCannotTrainANewEpoch(){
        var r=new Random(433L);int[] y=new int[K];identity(y);
        var fit=new RemapBalanceR24(0,Cut.FULL);
        var late=new Receipt();var one=design(r);fit.predict(7,one,0,late);
        for(int t=0;t<160;t++){
            double[] raw=design(r);
            for(int j=0;j<CELLS;j++)raw[CELLS+j]=j/K==j%K?.55:.05;
            var f=new Receipt();fit.predict(7,raw,0,f);
            valid(f.issued);
            fit.learn(7,raw,0,f,y,true);
        }
        assertTrue(fit.coefficients()[1]>0);
        assertTrue(fit.pairedLoss>0&&fit.targetLoss>0&&fit.changes>0);
        fit.clear();
        fit.learn(7,one,0,late,y,true);
        assertEquals(1,fit.discarded);
        assertArrayEquals(new double[DIM],fit.coefficients(),0.);
        for(int t=0;t<100;t++){
            double[] raw=design(r);
            for(int j=0;j<CELLS;j++)raw[CELLS+j]=j/K==j%K?.55:.05;
            for(int j=0;j<K;j++)y[j]=(j+1+t%9)%K;
            var f=new Receipt();fit.predict(7,raw,0,f);fit.learn(7,raw,0,f,y,false);
        }
        assertTrue(fit.coefficients()[1]<0);
    }
    @Test public void successiveRegimesGiveTheShortLivedFitsARealTest(){
        // Multiple unannounced changes during the same run. The
        // predictor never receives any change dates or law keys.
        for(String op:new String[]{INNER,OUTER}){
            int n=1930;
            var d=RemapPolicyR24Test.generate(OUTER.equals(op),n,-1,8137,0,false,32);
            var full=new Audit();var control=new Audit();
            double[] ranked=RemapPolicyR24Test.run(d,op,n,Cut.FULL,full);
            double[] plain=RemapPolicyR24Test.run(d,op,n,Cut.NO_BALANCE,control);
            String info=op+" "+Arrays.asList(full.applied,full.unproven,full.conserved,full.rankChanges,
                    full.rankWins,full.rankLosses,full.totalCorrection,full.targetCorrection);
            System.out.println("R24_REMAP_RENEWALS "+info);
            assertTrue(info,full.applied>0&&full.rankChanges>0&&full.rankWins>full.rankLosses);
            assertTrue(info,full.totalCorrection>0.&&full.targetCorrection>0.);
            assertFalse(Arrays.equals(plain,ranked));
            assertEquals(full.ready,full.applied+full.conserved+full.unproven);
        }
    }
    @Test public void frozenReceiptsAndAblationsAttributeRealRankChanges(){
        for(String op:new String[]{INNER,OUTER}){
            var d=RemapPolicyR24Test.generate(OUTER.equals(op),920,490,8137,0);
            var full=new Audit();
            var active=RemapPolicyR24Test.run(d,op,920,Cut.FULL,full);
            var disabled=new Audit();
            var control=RemapPolicyR24Test.run(d,op,920,Cut.NO_BALANCE,disabled);
            assertTrue(full.calibrationSteps>0&&full.detailSteps>0&&full.pairSteps>0);
            assertTrue(full.offers[0][0]>0&&full.offers[1][0]>0);
            // No actual seat evidence for the calibrated offer.
            assertEquals(0,full.offers[0][1]);
            assertEquals(full.ready,full.applied+full.conserved+full.unproven);
            assertTrue(full.conserved>=full.relayed&&full.unproven>0);
            if(INNER.equals(op)){
                // On this stationary prefix both paired losses are
                // adverse. No obligation to replace a ranked seat.
                assertTrue(full.targetCorrection<0.&&full.totalCorrection<0.);
                assertTrue(full.massCredit<0.);
                assertEquals(0,full.applied);
                assertArrayEquals(active,control,0.);
            }else{
                assertTrue(full.massCredit>0.&&full.targetCorrection>0.&&full.totalCorrection>0.);
                assertTrue(full.applied>0&&full.applied==full.reshaped);
                assertFalse(Arrays.equals(active,control));
                assertArrayEquals(active,RemapPolicyR24Test.run(d,op,920,Cut.NO_RANK,null),0.);
                assertArrayEquals(control,RemapPolicyR24Test.run(d,op,920,Cut.NO_SHAPE,null),0.);
            }
            assertEquals(0,full.rankChanges);
            assertEquals(0,disabled.calibrationSteps);
            for(Cut cut:new Cut[]{Cut.NO_DETAIL,Cut.GLOBAL}){
                var test=new Audit();var arm=RemapPolicyR24Test.run(d,op,920,cut,test);
                if(cut==Cut.NO_DETAIL)assertEquals(0,test.detailSteps);
                assertFalse(Arrays.equals(active,arm));assertFalse(Arrays.equals(control,arm));
            }
        }
    }
}
