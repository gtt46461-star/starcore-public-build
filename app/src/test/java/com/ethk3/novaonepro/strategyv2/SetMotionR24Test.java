package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ChoiceGeometryR24Test.score;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.SetMotionR24.FIRST;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;

public class SetMotionR24Test {
    // Slow independent movement oracle. Follow the same symbol in
    // consecutive permutations, without using the production bit index.
    static int follow(int[][] draws,int t,int slot){
        int j=0;
        while(draws[t-1][j]!=draws[t][slot])j++;
        return j;
    }
    static double[] block(int[][] a,int first,int stop,int set){
        double[] out=new double[9];
        for(int t=first+1;t<stop;t++){
            int r=0,s=0,b=0;
            for(int j=0;j<10;j++)if((set&1<<j)!=0){
                int origin=follow(a,t,j);
                r+=(set>>>origin)&1;
                if(t>first+1){
                    int next=follow(a,t-1,origin);
                    int other=follow(a,t,follow(a,t-1,j));
                    s+=(set>>>next)&1;b+=(set>>>other)&1;
                }
            }
            for(int j=0;j<3;j++){
                out[j]+=ChoiceGeometryR24.axis(j+1,r);
                if(t>first+1){
                    out[j+3]+=ChoiceGeometryR24.axis(j+1,s);
                    out[j+6]+=ChoiceGeometryR24.axis(j+1,s)-ChoiceGeometryR24.axis(j+1,b);
                }
            }
        }
        for(int k=0;k<9;k++)out[k]/=stop-first-(k<3?1:2);
        for(int k=0;k<3;k++)out[k+3]-=out[k]*out[k];
        return out;
    }
    static void exact(ReplayDatasetR27 d,ChoiceGeometryR24 g,int t,int digits){
        var f=new DrawAlgebraR24.Frame();double[] x=new double[N];
        assertTrue(f.coordinates(d,t,x));assertEquals(t-1,f.source);
        g.read(d,f,score(digits),x,N);
        int set=0;
        for(int j=0;j<10;j++)if((digits&1<<(d.draws[t-1][j]-1))!=0)set|=1<<j;
        for(int i=0;i<MARKS.length-1;i++){
            int w=MARKS[i],total=MARKS[i+1];
            if(total>t){
                for(int j=0;j<9;j++)assertTrue(Double.isNaN(x[FIRST+9*i+j]));
                continue;
            }
            double[] a=block(d.draws,t-w,t,set),b=block(d.draws,t-total,t-w,set);
            for(int j=0;j<9;j++){
                double m=w-(j<3?1.:2.),n=total-w-(j<3?1.:2.);
                int dim=j%3==0?9:j%3==1?35:75;
                double z=(a[j]-b[j])*Math.sqrt(dim*m*n/(m+n));
                double expected=(1.+z/Math.hypot(z,1.))/10.;
                assertEquals(expected,x[FIRST+9*i+j],2.e-12);
            }
        }
    }
    @Test public void independentAllSetsAndMasksCrossMachineWordsAndRingReuse(){
        var d=ReplayDatasetR27.synthetic(9340,735491,null);
        var g=new ChoiceGeometryR24();
        int count=0;
        for(int i=0;i<1024;i++)if(Integer.bitCount(i)==3){
            exact(d,g,995+count,i);count++;
        }
        assertEquals(120,count);
        for(int t:new int[]{99,100,101,127,128,129,359,360,361,999,1000,1001,2000,2080,4000,
                7999,8000,8191,8192,8193,8240,9000,9064,9115,130,9100,4000,263,9200})
            exact(d,g,t,265);
        assertEquals(SetMotionR24.bytes(8192),SetMotionR24.bytes(1000000));
    }
    @Test public void chronologyAndLateVisibilityRequireTheFullPhysicalInterval(){
        var d=changes(1490,0,720,-1,61);
        var changed=LagPolicyR24Test.changed(d,d.size(),705,45);
        var stream=new ChoiceGeometryR24();var f=new DrawAlgebraR24.Frame();
        for(int i=680;i<780;i++){
            var x=new double[N];var y=new double[N];
            assertTrue(f.coordinates(changed,i,x));
            stream.read(changed,f,score(261),x,N);
            new ChoiceGeometryR24().read(changed,f,score(261),y,N);
            assertArrayEquals(Arrays.copyOfRange(x,FIRST,N),Arrays.copyOfRange(y,FIRST,N),0.);
            if(i==704||i==755)assertTrue(Double.isFinite(x[FIRST]));
            if(i==733)assertTrue(Double.isNaN(x[FIRST]));
        }
        var gap=changes(1490,0,720,710,61);
        var x=new double[N];assertTrue(f.coordinates(gap,810,x));
        stream.read(gap,f,score(261),x,N);
        assertTrue(Double.isFinite(x[FIRST]));assertTrue(Double.isNaN(x[FIRST+9]));
        var none=new double[10];Arrays.fill(none,.1);
        stream.read(gap,f,none,x,N);
        for(int k=FIRST;k<N;k++)assertTrue(Double.isNaN(x[k]));
    }
    @Test public void everyIdDecodesAndAmbiguousWireRepresentationsAreRejected(){
        var seen=new HashSet<Integer>();
        for(int j=FIRST;j<N;j++)for(int op=TEST;op<=SAME_SIDE;op++){
            int id=compare(op,8,j,op==TEST?0:5);
            assertTrue(seen.add(id));assertEquals(8,a(id));assertEquals(j,b(id));
            assertEquals(op==TEST?0:5,c(id));assertEquals(op,kind(id));
            var rule=new RuleProgramR24(id,TAKE,WAIT);
            assertTrue(rule.usesSetMotion());assertTrue(rule.describe().contains(FEATURE[j]));
            assertEquals(rule.toString(),parse(JsonR27.parse(rule.toString())).toString());
            assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(id|(1<<28),TAKE,WAIT));
        }
        int old=compare(TEST,8,57,0);
        assertEquals((1<<24)+(1<<18)+(8<<12)+(57<<6),old);
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24((1<<26)|(1<<21)|(8<<14)|(57<<7),TAKE,WAIT));
    }
    @Test public void forecastsDoNotChangeWhenTheUnknownTailIsReplacedAndCursorIsRestored(){
        int n=2870,t=1600;
        var d=changes(n,0,n,-1,721);
        var other=LagPolicyR24Test.changed(d,t,-1,0);
        var p=RuleProgramR24Test.policy(new RuleProgramR24(compare(SAME_SIDE,FIRST+2,FIRST+26,8),TAKE,WAIT));
        var left=new ReplayEvaluatorR27.SelectorStateR31(p);
        var right=new ReplayEvaluatorR27.SelectorStateR31(PolicySpecR27.parse(p.fullJson()));
        int moves=0;
        for(int i=0;i<n;i++){
            var value=score(97);left.beginRow(d,i);
            boolean take=left.step(d.ordinals[i],.51,value);
            if(i<1000)assertFalse(take);
            if(take)moves++;
            if(i<=t)right.beginRow(other,i);else right.beginRow(d,i);
            assertEquals(take,right.step(d.ordinals[i],.51,value));
            if(i==t||i==2233){
                right=new ReplayEvaluatorR27.SelectorStateR31(p);
                right.restore((Map<?,?>)JsonR27.parse(JsonR27.write(left.snapshot())));
                right.beforeResume(d,i+1);
            }
        }
        assertTrue(moves>0&&moves<n-1000);
    }
}
