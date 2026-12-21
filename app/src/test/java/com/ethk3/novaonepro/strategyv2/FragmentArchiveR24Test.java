package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.FragmentArchiveR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24Test.changed;

public final class FragmentArchiveR24Test {
    static int index(int[] values,int y){
        for(int i=0;i<values.length;i++)if(values[i]==y)return i;
        throw new AssertionError("not a permutation");
    }
    static boolean visible(ReplayDatasetR27 d,int i,int t){
        return d.legacyIdentityR31||d.recordedDrawKnownByR341(i,d.causal.before(t));
    }
    static void compare(FragmentArchiveR24 stream,ReplayDatasetR27 d,int t,int target){
        boolean expected=t>=MARKS[1]&&d.consecutive(t,10);
        for(int i=t-10;i<t&&expected;i++)expected=visible(d,i,t);
        assertEquals(expected,stream.read(d,t));if(!expected)return;
        int[] current=new int[100];
        for(int i=t-9;i<t;i++)for(int k=0;k<10;k++)
            current[10*k+index(d.draws[i-1],d.draws[i][k])]++;
        assertArrayEquals(current,stream.current);
        for(int j=0;j<BANDS;j++){
            if(t<MARKS[j+1]){assertFalse(stream.supports(j));continue;}
            int good=0,external=0;
            int[] x=new int[100],y=new int[10],joint=new int[1000];
            for(int i=t-MARKS[j+1];i+2<t-MARKS[j];i++){
                if(d.ordinals[i+2]-d.ordinals[i]!=2L||
                        !visible(d,i,t)||!visible(d,i+1,t)||!visible(d,i+2,t))continue;
                int v=index(d.draws[i+1],d.draws[i+2][target]);
                y[v]++;good++;if(d.ordinals[t]-d.ordinals[i+2]!=t-i-2)external++;
                for(int k=0;k<10;k++){
                    int z=10*k+index(d.draws[i],d.draws[i+1][k]);
                    x[z]++;joint[100*v+z]++;
                }
            }
            var table=stream.tables[j];
            assertEquals(good,table.n);assertEquals(external,table.external);
            assertEquals(good*2>=capacity(j),stream.supports(j));
            for(int i=0;i<100;i++)assertEquals(x[i],table.x[i]);
            for(int i=0;i<10;i++)assertEquals(y[i],table.y[i]);
            for(int i=0;i<1000;i++)assertEquals(joint[i],table.joint[i]);
            if(good!=0)for(int i=0;i<100;i++){
                double sum=0.;for(int k=0;k<10;k++)sum+=table.centred(k,i);
                assertEquals(0.,sum,1.e-10);
            }
        }
    }
    @Test public void calendarAndSlidingTablesEqualFreshEnumerationThroughExpiryAndLateBatches(){
        var d=changes(9250,715,4000,1961,3915);
        d=changed(d,d.size(),1518,2200);d=changed(d,d.size(),5412,2600);
        var a=new FragmentArchiveR24(9,9250);
        for(int i=1;i<=9200;i++){
            if(i%101==0||i%1000<=10||Math.abs(i-3719)<3||Math.abs(i-8013)<4)
                compare(a,d,i,9);
            else a.read(d,i);
        }
        for(int i:new int[]{100,100,715,716,1190,1964,1971,2000,737,4341,9100,930,460,8512})
            compare(a,d,i,9);
    }
    @Test public void gapsRemoveExactlyTheirTwoBrokenPathsAndNeverJoinTheQuery(){
        var d=changes(2150,0,1000,730,318);
        var a=new FragmentArchiveR24(0,d.size());
        assertFalse(a.read(d,736));compare(a,d,740,0);
        compare(a,d,2000,0);
        assertEquals(capacity(3)-2,a.tables[3].n);
        assertEquals(728,a.tables[3].external);
        assertTrue(a.supports(3));assertFalse(d.consecutive(2000,2000));
        assertEquals(capacity(2),a.tables[2].n);
        assertEquals(0,a.tables[2].external);
    }
    @Test public void hiddenEndpointsAreNeverUsedAndTheirEffectOnlyBeginsOnDisclosure(){
        var d=changes(2197,0,1200,-1,779);
        d=changed(d,d.size(),1167,820);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<d.size();i++){
            int[] z=d.draws[i].clone();
            if(i==1167||i>=1991){int u=z[1];z[1]=z[9];z[9]=u;}
            rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],z,d.openTimeR31[i],
                    d.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var other=ReplayDatasetR27.of(rows);
        var a=new FragmentArchiveR24(9,d.size());var b=new FragmentArchiveR24(9,d.size());
        compare(a,d,1987,9);compare(b,other,1987,9);
        assertEquals(capacity(2)-3,a.tables[2].n);
        for(int j=0;j<=2;j++)assertArrayEquals(a.tables[j].joint,b.tables[j].joint);
        compare(a,d,1988,9);compare(b,other,1988,9);
        assertEquals(capacity(2),a.tables[2].n);
        assertFalse(Arrays.equals(a.tables[2].joint,b.tables[2].joint));
        compare(a,d,1989,9);compare(a,other,1987,9);
        compare(b,other,1987,9);assertArrayEquals(a.tables[2].joint,b.tables[2].joint);
    }
    @Test public void theExtentOfTheEvaluationCannotAuthorizeAnyEarlierBlock(){
        var d=changes(2150,0,1000,720,318);
        for(int t:MARKS)if(t>=100&&t<d.size()){
            var a=new FragmentArchiveR24(2,t+1);var b=new FragmentArchiveR24(2,d.size());
            compare(a,d,t,2);compare(b,d,t,2);
            for(int j=0;j<BANDS;j++){
                assertEquals(a.supports(j),b.supports(j));
                if(a.supports(j))assertArrayEquals(a.tables[j].joint,b.tables[j].joint);
            }
        }
    }
}
