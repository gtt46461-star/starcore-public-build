package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static org.junit.Assert.*;
import org.junit.Test;

public final class RankFieldR24Test {
    private static final double[] S={0,0,0,1,1,1,2,2,2,2};
    private static final double[] T={7,2,2,5,9,0,4,4,6,3};
    private static double[][] grid(){return new double[DIM][K];}
    private static double[] shift(double[] x,int step){
        double[] y=new double[K];
        for(int j=0;j<K;j++)y[j]=x[(j+step)%K];
        return y;
    }
    @Test public void tiesIntegrateOverEveryCompatibleOrdinalAndNoNumericNames(){
        double[] x=new double[K],y=new double[K];
        assertTrue(ranks(S,0,x,y));
        for(int j=0;j<K;j++){
            int a=0,b=0;
            for(double z:S){if(z<S[j])a++;if(z<=S[j])b++;}
            double linear=0,quad=0;
            for(int i=a;i<b;i++){
                int r=2*i-9;
                linear+=r/9.;quad+=(r*r-33.)/48.;
            }
            assertEquals(linear/(b-a),x[j],1.e-12);
            assertEquals(quad/(b-a),y[j],1.e-12);
        }
        assertFalse(ranks(new double[K],0,x,y));
        assertArrayEquals(new double[K],x,0.);
        assertArrayEquals(new double[K],y,0.);
    }
    @Test public void residualsDoNotRepackageMainEffects(){
        RankFieldR24 field=new RankFieldR24();
        double[][] z=grid(),p=grid();double norm=0.;
        assertTrue(field.read(0,S,T,0,false,z));
        assertTrue(field.read(1,shift(S,6),shift(T,6),0,false,p));
        for(int i=0;i<DIM;i++){
            assertEquals(0.,Arrays.stream(z[i]).sum(),1.e-11);
            assertArrayEquals(shift(z[i],6),p[i],1.e-11);
            if(i<MAIN)continue;
            norm+=dot(z[i],z[i]);
            for(int k=0;k<MAIN;k++)assertEquals(0.,dot(z[i],z[k]),1.e-10);
        }
        assertTrue(norm>.1);
        assertTrue(field.read(2,S,S,0,false,z));
        // Three distinct tied levels span the constant, degree one and
        // degree two subspace. Every product lies in that same space.
        for(int k=MAIN;k<DIM;k++)assertEquals(0.,dot(z[k],z[k]),0.);
    }
    @Test public void orientationUsesThreeUnbrokenInputsAndReversesWithArea(){
        var f=new RankFieldR24();var g=new RankFieldR24();
        double[][] z=grid(),p=grid();
        for(int i=0;i<3;i++){
            // Swap the axes; raw area must reverse even though the column
            // order in the nuisance matrix also changes.
            double[] x=shift(S,i),y=shift(T,i*i);
            assertEquals(i==2,f.read(i,x,y,0,true,z));
            assertEquals(i==2,g.read(i,y,x,0,true,p));
        }
        double n=0;
        for(int i=0;i<2;i++)for(int j=0;j<2;j++){
            int a=MAIN+2*i+j,b=MAIN+2*j+i;
            for(int r=0;r<K;r++)assertEquals(-z[a][r],p[b][r],1.e-10);
            n+=dot(z[a],z[a]);
        }
        assertTrue(n>.001);
        assertFalse(f.read(4,S,T,0,true,z));
        assertFalse(f.read(5,new double[K],T,0,true,z));
        assertFalse(f.read(6,S,T,0,true,z));
        double[] bad=T.clone();bad[4]=Double.NaN;
        assertFalse(f.read(7,S,bad,0,true,z));
        assertFalse(f.read(8,S,T,0,true,z));
        assertFalse(f.read(9,S,T,0,true,z));
        assertTrue(f.read(10,S,T,0,true,z));
        for(int k=MAIN;k<DIM;k++)assertEquals(0.,dot(z[k],z[k]),0.);
    }
    @Test public void ageBucketsCoverExactlyTheIssuesAndPlaceLateResultsAtOriginalAge(){
        var h=new RankHistoryR24();var f=new RankFieldR24();double[][] z=grid();
        assertTrue(f.read(0,S,T,0,false,z));
        for(int t=0;t<10000;t++){
            h.open(t);
            if(t>=127)h.accept(t-127,3,z);
            int next=0,seen=0,last=Integer.MAX_VALUE;
            for(int j=0;j<h.blocks();j++){
                var b=h.at(j);assertEquals(next,b.first);
                assertTrue(b.width()<=last);
                assertEquals(1,Integer.bitCount(b.width()));
                assertEquals(Math.max(0,Math.min(b.last,t-127)+1-b.first),b.main.seen);
                assertEquals(b.main.seen,b.joint.seen);
                seen+=b.main.seen;next=b.last+1;last=b.width();
            }
            assertEquals(t+1,next);assertEquals(Math.max(0,t-126),seen);
            assertEquals(seen,h.totalJoint.seen);
        }
        assertThrows(IllegalArgumentException.class,()->h.accept(9999,2,z));
        h.reset();h.open(501);
        assertThrows(IllegalArgumentException.class,()->h.accept(500,2,z));
        assertEquals(0,h.totalMain.seen);
        assertThrows(IllegalStateException.class,()->h.open(503));
    }
    @Test public void coefficientsSolveTheProjectedInformationEquations(){
        var h=new RankHistoryR24();var f=new RankFieldR24();double[][] z=grid();
        h.open(0);
        for(int t=1;t<=97;t++){
            assertTrue(f.read(t-1,shift(S,t%K),T,0,false,z));
            h.open(t);h.accept(t-1,(t*7+3)%10,z);
        }
        h.fit(true);
        for(int band=0;band<2;band++){
            var m=band==0?h.totalMain:h.totalJoint;
            var fit=band==0?h.main:h.joint;
            for(int j=0;j<MAIN;j++){
                double lhs=fit.coefficient[j];
                for(int k=0;k<MAIN;k++){
                    int idx=Math.max(j,k)*MAIN+Math.min(j,k);
                    lhs+=fit.coefficient[k]*m.gram[idx];
                }
                assertEquals(m.score[j],lhs,1.e-9);
            }
        }
    }
    @Test public void interactionCanTurnWhileBaselineRemainsStationary(){
        var h=new RankHistoryR24();double[][] z=grid();
        z[0][2]=1.;z[0][3]=-1.;z[MAIN][0]=1.;z[MAIN][1]=-1.;
        h.open(0);
        for(int t=1;t<=1024;t++){
            h.open(t);h.accept(t-1,t<=768?0:1,z);
            if(t==768){
                h.fit(false);assertEquals(0,h.joint.start);assertTrue(h.joint.coefficient[0]>0.);
            }
        }
        h.fit(false);
        assertEquals(0,h.main.start);assertTrue(h.joint.start>=700);
        assertTrue(h.joint.coefficient[0]<0.);
        h.fit(true);assertEquals(0,h.joint.start);assertTrue(h.joint.coefficient[0]>0.);
    }
}
