package com.ethk3.novaonepro.strategyv2;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

/** The original rank-one recurrence in issue/cell order, with delayed receipts and expiry. */
public final class BoardMoment35Test {
    static void reference(double[] gram,double[] rhs,double[] x,int first,int stride,double weight,double y) {
        int n=rhs.length;
        for(int i=0;i<n;i++) {
            double a=weight*x[first+stride*i];
            rhs[i]+=a*y;
            for(int j=0;j<=i;j++)gram[i*n+j]+=a*x[first+stride*j];
        }
    }
    static void exact(double[] want,double[] got) {
        assertEquals(want.length,got.length);
        for(int j=0;j<want.length;j++)assertEquals("cell "+j,
                Double.doubleToRawLongBits(want[j]),Double.doubleToRawLongBits(got[j]));
    }
    @Test public void comparePaidPosteriorOnBothCalendarsAndEveryHorizon() {
        Random random=new Random(351029);
        for(boolean path:new boolean[]{false,true})for(int h=0;h<4;h++) {
            int width=BoardJourneyR24.WIDTH[h];
            var model=new BoardJourneyR24.Projection(width,path);
            var record=new BoardJourneyR24.Stamp(path);
            final int n=path?6:4;
            double[] gram=new double[n*n],rhs=new double[n],issued=new double[400];
            int last=-1;
            int[] paid={1,8,5,7,9,2,10,4,6,3};
            for(int t:new int[]{1,2,3,3,15,106,508,1323,6288,12199}) {
                record.issued=Math.max(0,t-1-random.nextInt(31));
                for(int j=0;j<record.basis.length;j++)record.basis[j]=(random.nextDouble()-.5)*(j%17==1?-0.:1.);
                for(int j=0;j<issued.length;j++){
                    issued[j]=random.nextDouble();
                    record.nativeP[j]=random.nextDouble();
                    if(path)record.proposal[j]=random.nextDouble()-.5;
                }
                if(last>=0&&last!=t) {
                    double decay=StrictMath.pow(model.retain,t-last);
                    for(int j=0;j<gram.length;j++)gram[j]*=decay;
                    for(int j=0;j<rhs.length;j++)rhs[j]*=decay;
                }
                last=t;
                double w=StrictMath.pow(model.retain,t-1-record.issued);
                for(int k=h*100;k<(h+1)*100;k++) {
                    double y=(paid[(k/10)%10]==k%10+1?1.:0.)-record.nativeP[k];
                    reference(gram,rhs,record.basis,n*k,1,w,y);
                }
                model.learn(record,h,paid,issued,t);
                exact(gram,model.normal);
                exact(rhs,model.rhs);
                model.fit();
                record.issued=t;
                record.normalized=true;
                double[] before=issued.clone();
                model.apply(record,h,issued);
                for(int j=0;j<100;j++){
                    double z=0.;
                    for(int a=0;a<n;a++)z+=record.basis[(h*100+j)*n+a]*model.beta[a];
                    assertEquals(Double.doubleToRawLongBits(z),Double.doubleToRawLongBits(model.correction[j]));
                }
                for(int k=0;k<400;k++)if(k/100!=h)assertEquals(before[k],issued[k],0.);
                int horizon=h;
                assertThrows(IllegalArgumentException.class,()->model.learn(record,horizon,paid,issued,t));
            }
        }
    }
    @Test public void columnMajorRegressionsMatchUnmodifiedLoopAfterDecay() {
        var model=new BoardAdaptiveR24.Regression();
        var rnd=new Random(351111);
        double[] x=new double[400],g=new double[16],target=new double[4];
        for(int j=0;j<40;j++) {
            for(int k=0;k<400;k++)x[k]=rnd.nextDouble()-.5;
            double w=StrictMath.pow(.9,j);
            for(int i=0;i<100;i++){
                double z=rnd.nextBoolean()?-.9:.1;
                reference(g,target,x,i,100,w,z);
                model.add(x,i,z,w);
            }
            exact(g,model.gram);
            exact(target,model.target);
            model.decay(.995);
            for(int k=0;k<g.length;k++)g[k]*=.995;
            for(int k=0;k<target.length;k++)target[k]*=.995;
        }
    }
}
