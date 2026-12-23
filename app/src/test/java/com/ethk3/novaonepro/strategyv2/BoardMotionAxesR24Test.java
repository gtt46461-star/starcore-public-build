package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24Test.path;

public final class BoardMotionAxesR24Test {
    static int agree(int[] a,int[] b){
        int equal=0;for(int i=0;i<10;i++)if(a[i]==b[i])equal++;
        return equal;
    }
    // Direct enumeration of triples. No rolling arrays, no tensor
    // contraction, no inclusion of the current pair. Count dates, not edges.
    static void compare(ReplayDatasetR27 d,History h,int t,int[] column){
        int[][] v=d.draws;
        if(!d.consecutive(t,3))return;
        for(int j=t-3;j<t;j++)if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(j,d.causal.before(t)))return;
        var q=path(v[t-2],v[t-1]);
        var m=path(v[t-1],column);
        for(int k=0;k<H;k++){
            var expected=new double[4];int n=0;
            for(int end=Math.max(2,t-WIDTH[k]);end<t-1;end++){
                if(d.ordinals[t]-d.ordinals[end]>WIDTH[k]||!d.consecutive(end,2))continue;
                boolean known=true;
                for(int j=end-2;j<=end;j++)known&=d.legacyIdentityR31||d.recordedDrawKnownByR341(j,d.causal.before(t));
                if(!known)continue;
                var a=path(v[end-2],v[end-1]);var b=path(v[end-1],v[end]);
                expected[0]+=agree(b,q);
                for(int i=0;i<10;i++)expected[1]+=(b[a[i]]==m[i]?1:0)-(a[b[i]]==m[i]?1:0);
                expected[2]+=(agree(a,q)-1)*(agree(b,m)-1);
                expected[3]+=(agree(a,q)-1)*(agree(a,m)-1);
                n++;
            }
            assertEquals(n+1,h.windows[k].count);
            for(int i=0;i<4;i++)expected[i]/=n;
            double[] actual=new double[4];
            moments(actual,0,h.windows[k],movement(v[t-3],v[t-2]),movement(v[t-2],v[t-1]),movement(v[t-1],column));
            assertArrayEquals(expected,actual,1.e-12);
        }
    }
    @Test public void contractionMatchesDisclosedTriplesAndDoesNotScoreTheQueryAgainstItself(){
        for(var d:List.of(ReplayDatasetR27.synthetic(4227,1537,null),
                BoardQueueR24Test.rows(1367,true,i->i==123?1270000:i%137==5?580000:700))){
            History h=new History(true);int checked=0;
            for(int i=0;i<d.size();i++){
                if(i>0&&!d.consecutive(i,1))h=new History(true);
                h.advance(d,i);
                if(i<3||i%151!=0&&Arrays.binarySearch(new int[]{3,4,12,13,102,103,123,130,143,179,182,183,190,237,1002,1003,4098,4099},i)<0)continue;
                compare(d,h,i,d.draws[0]);compare(d,h,i,d.draws[i-2]);checked++;
            }
            assertTrue(checked>12);
        }
    }
    @Test public void rowAndColumnMappingsMatchTheExecutableAstForAllSignedLags(){
        var d=ReplayDatasetR27.synthetic(195,7001,null);
        int t=43;
        var s=new BoardMotionAxesR24.Segment();
        s.add(d.draws,d.draws[t],t);
        for(int a=0;a<BoardMotionAxesR24.ARMS;a++){
            boolean row=a<BoardMotionAxesR24.WORDS;
            int w=BoardProgramR24.extend(0,BoardMotionAxesR24.signed(a%BoardMotionAxesR24.WORDS));
            var n=PolicyAstR27.leaf(OP,TAG|(row?w:0),TAG|(row?0:w));
            var engine=new BoardFieldR24.Stream(n,d);
            var ticket=new BoardFieldR24.Ticket();engine.coordinate(ticket,t);
            int[] expected=new int[100];
            for(int i=0;i<10;i++)expected[ticket.row[i]*10+ticket.column[d.draws[t][i]-1]]=1;
            int index=a*(BoardMotionAxesR24.CUES+1)*100;
            assertArrayEquals(expected,Arrays.copyOfRange(s.matrix,index,index+100));
        }
    }
    @Test public void labelsOutsideTheDiscoveryPrefixDoNotSelectItsAxes(){
        var d=BoardMotionTreeR24Test.changing(2549);
        var split=SplitR27.of(d,null);int fit=split.trainFrom+split.trainSize()/4;
        int[][] fake=d.draws.clone();
        for(int t=fit;t<d.size();t++)fake[t]=d.draws[t-123].clone();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);
            var z=new EvalContextR27(f,split,fake)){
            var a=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var b=new BoardGrowthR24(z,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var x=new BoardMotionAxesR24(a,split.trainFrom,fit,3,9);
            var y=new BoardMotionAxesR24(b,split.trainFrom,fit,3,9);
            assertEquals(x.evidence(),y.evidence());
            assertTrue(x.earlier.n>=10&&x.later.n>=10&&x.colFit>0.);
            assertThrows(IllegalArgumentException.class,()->new BoardMotionAxesR24(a,0,split.trainTo+1,1,2));
        }
    }
}
