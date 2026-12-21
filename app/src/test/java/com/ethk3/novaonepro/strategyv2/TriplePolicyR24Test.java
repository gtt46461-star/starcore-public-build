package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleSwitchR24.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24Test.swap;

public final class TriplePolicyR24Test {
    static int index(int i,int j,int k){
        for(int r=0;r<VERTICES.length;r++)if(Arrays.equals(VERTICES[r],new int[]{i,j,k}))return r;
        throw new AssertionError();
    }
    static long code(){
        return compose(atom(0,index(0,1,2),0,1),atom(0,index(3,4,5),0,1),atom(0,index(6,7,8),0,1));
    }
    static int find(int[] p,int k){int i=0;while(p[i]!=k)i++;return i;}
    // Independent oracle. Inversion counts in the preceding movements
    // are combined with XOR. No production feature or learner is called.
    static int sign(int[] recent,int[] older){
        int count=0;
        for(int j=0;j<9;j+=3)for(int a=j;a<j+3;a++)for(int b=j;b<a;b++)
            if(find(older,recent[b])>find(older,recent[a]))count++;
        return count&1;
    }
    static ReplayDatasetR27 changes(int n,int batch,int flip,int gap,int seed){
        var meta=CausalRowsR24Test.dataset(n,gap,-1,n);
        var rng=new Random(seed);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        int[][] data=new int[n][K];
        for(int i=0;i<n;i++){
            int[] row=data[i];
            for(int j=0;j<K;j++)row[j]=j+1;
            for(int j=K-1;j>0;j--)swap(row,j,rng.nextInt(j+1));
            if(i>=2){
                int offset=(sign(data[i-1],data[i-2])^(i>=flip?1:0))*6;
                int ref=data[i-1][offset+rng.nextInt(3)];
                swap(row,9,find(row,ref));
            }
            long known=meta.openTimeR31[Math.max(batch-1,i)]+500L;
            rows.add(new ReplayDatasetR27.Row(meta.issues[i],meta.ordinals[i],row.clone(),meta.openTimeR31[i],
                    known,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] run(ReplayDatasetR27 d,String op,int end,Cut cut,Audit a){
        double[] out=new double[d.size()*K];
        fill(ast(op,code()),d,10,d.draws,end,out,cut,a);
        return out;
    }
    static int correct(double[] x,ReplayDatasetR27 d,int from,int to){
        int h=0;
        for(int i=from;i<to;i++){
            if(Double.isNaN(x[K*i]))continue;
            int y=d.draws[i][9]-1,p=0;
            for(int j=0;j<K;j++)if(x[K*i+j]>x[K*i+y]||x[K*i+j]==x[K*i+y]&&j<y)p++;
            if(p<3)h++;
        }
        return h;
    }
    @Test public void syntaxTransportAndCoordinateReconstruction(){
        long r=code();
        assertEquals(r,compose(part(r,2),part(r,0),part(r,1)));
        assertFalse(valid(compose(part(r,0),part(r,1),part(r,0))));
        assertFalse(valid(r|(1L<<57)));
        assertEquals(atom(1,74,0,7),atom(1,74,7,0));
        assertFalse(atomValid((1<<17)|(7<<7)|75));
        var d=changes(81,0,100,-1,339);
        var q=new TripleRuleR24(r);var f=new Frame();
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        int diff=0;
        for(int t=0;t<d.size();t++){
            assertFalse(q.ready(path,t));
            path.release(t);
            if(t==0)continue;
            assertTrue(q.ready(path,t));
            f.read(q,path,t,true);
            assertEquals(1-sign(d.draws[t],d.draws[t-1]),Integer.bitCount(f.cell)&1);
            int[] inv=new int[K];
            for(int k=0;k<K;k++)inv[k]=k;
            for(int i=2;i>=0;i--){
                int[] p=new int[3];
                for(int k=0;k<3;k++)p[k]=find(d.draws[t-1],d.draws[t][3*i+k]);
                for(int j=0;j<K;j++)for(int k=0;k<3;k++)if(inv[j]==p[k]){inv[j]=p[(k+2)%3];break;}
            }
            for(int j=0;j<K;j++){
                assertEquals(inv[j],f.digit[d.draws[t][j]-1]);
                assertEquals(j,f.digit[f.slot[j]]);
            }
            diff+=f.moved;
        }
        assertTrue(diff>0);
    }
    @Test public void simultaneousArrivalsCanOnlyAddTrainingAndCanNeverVote(){
        int n=570,batch=200;
        var d=changes(n,batch,n,-1,336);
        var a=new Audit();var p=run(d,SLOT,batch+1,Cut.FULL,a);
        assertEquals(1,a.batches);assertEquals(batch-2,a.largest);
        assertEquals(a.largest,a.backfilled);assertEquals(a.largest,a.eligible);
        assertEquals(1,a.tickets);assertEquals(0,a.closed);assertEquals(1,a.open);
        assertEquals(0,a.switches);assertEquals(0,a.trained);assertEquals(0.,a.codeLoss,0.);
        for(int t=0;t<batch*K;t++)assertTrue(Double.isNaN(p[t]));
        assertFalse(Double.isNaN(p[batch*K]));
        var b=new Audit();var no=run(d,SLOT,batch+1,Cut.NO_BACKFILL,b);
        assertTrue(Double.isNaN(no[batch*K]));
        assertEquals(0,b.updates);assertEquals(a.eligible,b.eligible);
        var all=new Audit();var x=run(d,SLOT,n,Cut.FULL,all);
        assertArrayEquals(Arrays.copyOf(p,(batch+1)*K),Arrays.copyOf(x,(batch+1)*K),0.);
        assertEquals(n-3,all.updates);assertEquals(batch-2,all.backfilled);
        assertEquals(n-batch-1,all.closed);assertEquals(n-batch-1,all.trained);
        assertEquals(1,all.open);assertEquals(n-batch,all.tickets);
    }
    @Test public void anUndisclosedOperandOrOutcomeDoesNotChangeEarlierPredictions(){
        int n=750;
        var d=changes(n,0,n,-1,18);
        var a=LagPolicyR24Test.changed(d,n,318,50);
        var raw=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            int[] row=a.draws[i].clone();
            if(i==318||i>=369)swap(row,6,9);
            raw.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],row,d.openTimeR31[i],a.knownAtR31[i],
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var alternate=ReplayDatasetR27.of(raw);
        for(String op:new String[]{SLOT,TURN}){
            var audit=new Audit();var x=run(a,op,n,Cut.FULL,audit);
            var y=run(alternate,op,n,Cut.FULL,null);
            var shortRun=run(a,op,369,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(x,369*K),Arrays.copyOf(y,369*K),0.);
            assertArrayEquals(Arrays.copyOf(x,369*K),Arrays.copyOf(shortRun,369*K),0.);
            assertFalse(Arrays.equals(x,y));assertEquals(1,audit.late);
            assertEquals(1,audit.queries[1]);assertEquals(1,audit.backfilled);
            assertEquals(n-3,audit.updates);
        }
    }
    @Test public void aPhysicalGapRetiresEveryLiveTicketAndTheOldInteraction(){
        int n=980,gap=503;
        var d=changes(n,0,gap,gap,9);
        var a=new Audit();var x=run(d,SLOT,n,Cut.FULL,a);
        assertEquals(1,a.segments);assertEquals(1,a.voided);
        assertEquals(n-6,a.trained);assertEquals(1,a.open);
        assertEquals(0,a.backfilled);
        assertTrue(Double.isNaN(x[gap*K])&&Double.isNaN(x[(gap+1)*K])&&Double.isNaN(x[(gap+2)*K]));
        var frozen=new Audit();run(d,SLOT,n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.issued);assertEquals(0,frozen.updates);assertEquals(a.closed,frozen.withheld);
    }
    @Test public void lateTicketsCannotReplaceTheNewLocalStateOrChangeItsVote(){
        var b=new TripleSwitchR24(Cut.FULL);var a=new Audit();
        double[] p=new double[WIDTH_P];Arrays.fill(p,.1);
        var keys=new int[HEADS];
        for(int i=0;i<5;i++){
            p[LOCAL*K]=1.e-6;
            double scale=b.seal(p,0,keys,0);
            b.settle(5,p,0,0,b.epoch,b.version,b.selected,a,keys,0,scale);
        }
        assertTrue(a.resets>0);
        int active=b.learner[LOCAL].seen;
        b.settle(3,p,0,0,b.epoch-1,b.version-1,BASE,a,keys,0,1.);
        assertEquals(active,b.learner[LOCAL].seen);assertEquals(1,a.stale);assertEquals(1,a.outdated);
        assertEquals(6,b.learner[BASE].seen);
    }
    @Test public void thirdOrderEvidenceCanWinAndRespondToAReversalWithoutChangingSyntax(){
        int n=2400,s=1200;
        var d=changes(n,0,s,-1,74293);
        // Preserve the pre-structure local restart regression separately.
        var a=new Audit();var x=run(d,SLOT,n,Cut.NO_STATE,a);
        var base=run(d,SLOT,n,Cut.LOWER,null);var longOnly=run(d,SLOT,n,Cut.NO_LOCAL,null);
        int first=correct(x,d,600,s),tail=correct(x,d,s+600,n);
        int firstRef=correct(base,d,600,s),tailRef=correct(longOnly,d,s+600,n);
        System.out.println("PROBE SYNTHETIC_TRIPLE "+first+" "+tail+" "+firstRef+" "+tailRef+
                " votes "+Arrays.toString(a.head)+" changes "+a.switches+" resets "+a.resets);
        assertTrue(a.switches>=2&&a.resets>0&&a.head[LOCAL]>0);
        assertTrue(first>firstRef+180&&tail>tailRef+140&&first>510&&tail>510);
        var v=new Audit();
        var changed=run(d,SLOT,n,Cut.FULL,v);
        System.out.println("PROBE SYNTHETIC_RESPONSE "+Arrays.toString(v.head)+" rules="+v.regimes+
                " grouped="+v.partitioned+" wins="+v.lawSwitches+" inputs="+v.timely);
        assertTrue(v.regimes>0&&v.partitioned>0&&v.lawUpdates>0&&v.lawSwitches>0);
        assertTrue(v.head[LEARNED]+v.head[LEARNED+1]>0);
        assertTrue(correct(changed,d,600,s)>firstRef+180&&correct(changed,d,600,s)>510);
        assertTrue(correct(changed,d,s+600,n)>tailRef+140&&correct(changed,d,s+600,n)>510);
        assertTrue(v.switches>=2&&v.resets>0&&v.support>=v.switches*2);
        assertEquals(0,a.regimes);
        var muted=new Audit();run(d,SLOT,n,Cut.NO_LOCAL,muted);
        assertEquals(0,muted.regimes+muted.head[LOCAL]+muted.lawUpdates);
    }
}
