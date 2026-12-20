package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;
import static com.ethk3.novaonepro.strategyv2.ContrastPartitionR24.*;

/** Isolated proofs of the partition objective. No simulated observation
 * may enter development, qualification or a settlement. */
public class ContrastPartitionR24Test {
    private static void valid(double[] p){
        double sum=0;
        for(double x:p){assertTrue(x>0&&x<1);sum+=x;}
        assertEquals(1.,sum,1e-10);
    }
    @Test public void dynamicOddsUseActualSeatCountAndLikelihoodAtIssuance(){
        var model=new Tree(Cut.FULL,new Audit(),false);
        Ticket f=new Ticket(),g=new Ticket();
        f.set[0]=7;f.set[1]=28;products(f.set);
        assertEquals(4,f.set[JOINT]);assertEquals(31,f.set[JOINT+1]);
        model.weight[JOINT]=Math.log(3.);model.weight[JOINT+1]=Math.log(2.);
        model.issue(f,f.slow);valid(f.slow.q);
        g.set[0]=7;g.set[1]=13;products(g.set);
        model.issue(g,g.slow);valid(g.slow.q);
        assertEquals(5,g.set[JOINT]);assertEquals(15,g.set[JOINT+1]);
        assertTrue(model.learn(g,g.slow,0));assertTrue(model.learn(f,f.slow,8));
        assertEquals(Math.log(30./14)+Math.log(10./12),model.gain[JOINT],1e-12);
        assertEquals(Math.log(20./14)+Math.log(10./15),model.gain[JOINT+1],1e-12);
        assertEquals(2,model.rows);
        model.reset();assertFalse(model.learn(g,g.slow,2));
        assertEquals(0,model.rows);
    }
    @Test public void descendantsPreserveMassAndNeverLearnFromBeforeTheyExisted(){
        var audit=new Audit();var tree=new Tree(Cut.FULL,audit,false);
        var f=new Ticket();f.set[0]=31;f.set[1]=7;products(f.set);
        tree.weight[0]=Math.log(2.);tree.gain[0]=12.;
        tree.issue(f,f.slow);double[] before=f.slow.q.clone();
        assertTrue(tree.learn(f,f.slow,1));assertEquals(1,audit.partGrown);
        assertEquals(0,tree.branch[0]);assertEquals(0,tree.gain[offset(1)+1],0);
        var b=new Ticket();System.arraycopy(f.set,0,b.set,0,ROOT);
        tree.branch[0]=-1;tree.issue(b,b.slow);
        tree.branch[0]=0;tree.weight[offset(1)+1]=1.5;tree.gain[offset(1)+1]=8.;
        tree.issue(b,b.fast);valid(b.fast.q);
        double s=0.;
        for(int j=0;j<5;j++)s+=b.slow.q[j]-b.fast.q[j];
        assertEquals(0.,s,1.e-12);assertTrue(b.fast.q[0]>b.fast.q[3]);
        assertEquals(10,before.length);assertArrayEquals(before,f.slow.q,0.);
        tree.gain[0]=-10.;tree.learn(b,b.fast,1);
        assertTrue(audit.partPruned>0);assertEquals(0.,tree.gain[offset(1)+1],0.);
    }
    @Test public void integratingBothBoundariesAgreesWithEveryLegalCompletion(){
        // Left: two tied places among four. Right: one among three.
        double[] l={9,8,8,8,8,3,3,2,1,0},r={5,8,5,4,9,8,10,8,0,4},x=new double[K*D];
        var f=new Ticket();f.a=ranks(l,x,0);f.b=ranks(r,x,2);
        f.resolve(x,Cut.FULL);assertTrue(f.ambiguous);
        int[][] sums=new int[4][K];int choices=0;
        for(int u=0;u<16;u++)if(Integer.bitCount(u)==2)for(int j:new int[]{1,5,7}){
            int left=1|(u<<1),right=(1<<4)|(1<<6)|(1<<j);
            for(int i=0;i<K;i++){
                int g=((left>>>i)&1)+2*((right>>>i)&1);
                sums[g][i]++;
            }
            choices++;
        }
        assertEquals(18,choices);
        for(int g=0;g<4;g++){
            double total=0;
            for(int i=0;i<K;i++){
                double p=(double)sums[g][i]/choices;
                assertEquals(p,f.cells[g*K+i],1e-14);total+=p;
            }
            assertEquals(total,f.first[g],1e-14);
        }
        var tree=new Tree(Cut.FULL,null,false);
        int index=HARD+3;tree.weight[index]=Math.log(4.);
        tree.issue(f,f.slow);valid(f.slow.q);
        int y=1;double prior=f.cells[3*K+y],m=f.first[3];
        double odds=4.,z=K-m+m*odds;
        assertTrue(tree.learn(f,f.slow,y));
        assertEquals(Math.log(K*(1.+3.*prior)/z),tree.gain[index],1.e-13);
        double q=4.*m/z,g=4.*prior/(1.+3.*prior)-q;
        assertEquals(Math.log(4.)+g/(1.+q*(1.-q)),tree.weight[index],1.e-13);
        f.a=7;f.b=28;f.resolve(x,Cut.FULL);assertFalse(f.ambiguous);
        tree.reset();assertEquals(0.,tree.weight[index],0.);
    }
    @Test public void eachSettledDrawBelongsToExactlyOneBoundaryClass(){
        int n=800;var d=ReplayDatasetR27.synthetic(n,94019,null);
        var raw=new SwitchTreeR24Test.Fixture(n,171);
        for(int i=0;i<n;i++)if((i&1)==0)for(int j=0;j<K;j++)raw.a[i*K+j]=j<5?1:0;
        var full=new Audit();
        run(PARTITION,d,raw.a,raw.b,d.draws,n,Cut.FULL,full);
        assertEquals(full.learned,full.partPaired+full.partTied);
        assertTrue(full.partTied>200&&full.partPaired>200&&full.partResolved>200);
        Arrays.fill(raw.a,0.);Arrays.fill(raw.b,0.);var flat=new Audit();
        run(PARTITION,d,raw.a,raw.b,d.draws,n,Cut.FULL,flat);
        assertEquals(0,flat.partResolved);assertEquals(flat.learned,flat.partTied);
        assertEquals(0,flat.issued);
    }
    static final class Change {
        final ReplayDatasetR27 data;
        final double[] left,right;
        final int n;
        Change(int n){
            this.n=n;
            var source=ReplayDatasetR27.synthetic(n,60676,null);
            var rows=new ArrayList<ReplayDatasetR27.Row>();
            var rng=new Random(17413);
            left=new double[K*n];right=new double[K*n];
            List<Integer> all=new ArrayList<>();
            for(int j=0;j<K;j++)all.add(j);
            // Exactly 30% marginal hit rate for BOTH parents in every
            // 100 rows. Only the joint law reverses. No fixed digit or
            // simple ranking has the signal. Each slot draws a permutation.
            List<Integer> strata=new ArrayList<>();
            int a=0,b=0;
            for(int t=0;t<n;t++){
                if(t%100==0){
                    strata.clear();for(int j=0;j<100;j++)strata.add(j);
                    Collections.shuffle(strata,rng);
                }
                Collections.shuffle(all,rng);
                int common=t<n/2?28:1;
                int u=strata.get(t%100);
                int j=u<common?0:u<30?1+rng.nextInt(2):u<60-common?3+rng.nextInt(2):5+rng.nextInt(5);
                if(j<3)a++;
                if(j==0||j==3||j==4)b++;
                int winner=1+all.get(j);
                int[] draw=source.draws[t].clone();
                int k=0;while(draw[k]!=winner)k++;
                draw[k]=draw[0];draw[0]=winner;
                for(int h=0;h<K;h++){
                    int dst=t*K+all.get(h);
                    left[dst]=rng.nextDouble()+(h<3?2:0);
                    right[dst]=rng.nextDouble()+(h==0||h==3||h==4?2:0);
                }
                rows.add(new ReplayDatasetR27.Row(source.issues[t],source.ordinals[t],draw));
            }
            assertEquals(3*n/10,a);assertEquals(3*n/10,b);
            data=ReplayDatasetR27.of(rows);
        }
        double[] project(Cut cut,Audit audit){
            return run(PARTITION,data,left,right,data.draws,n,cut,audit);
        }
    }
    @Test public void pureJointContrastReversesWithBothParentHitRatesHeldFixed(){
        var change=new Change(3600);var audit=new Audit();
        double[] full=change.project(Cut.FULL,audit);
        double[] base=change.project(Cut.LINEAR,null);
        double[] slow=change.project(Cut.LONG_ONLY,null);
        int[][] score=new int[4][3];
        for(int t=0;t<change.n;t++)for(int j=0;j<3;j++){
            double[] q=Arrays.copyOfRange(j==0?full:j==1?base:slow,t*K,t*K+K);
            if(Double.isNaN(q[0]))continue;
            valid(q);
            if((top(q)&1<<(change.data.draws[t][0]-1))!=0)score[t/900][j]++;
        }
        String report="SYNTHETIC_ONLY held-marginals "+Arrays.deepToString(score)+
                " splits="+audit.partGrown+" joint="+audit.partJoint+
                " nested="+audit.partNested+" replaced="+audit.partRebuild+" local="+audit.shortLead;
        System.out.println(report);
        assertTrue(report,audit.partGrown>0&&audit.partJoint>0&&audit.partRebuild>0&&audit.shortLead>0);
        assertTrue(report,score[1][0]>score[1][1]&&score[3][0]>score[3][1]);
        assertTrue(report,score[2][0]>score[2][2]);
        assertEquals(audit.learned,audit.partPaired);assertEquals(audit.partPaired,audit.partOverlap[1]);
        assertEquals(audit.partWinners[3],audit.partCommonHits[1]);
        for(var cut:ActionStudyR24.CONTROLS){
            var ref=change.project(cut,null);
            assertFalse(cut.name(),Arrays.equals(full,ref));
        }
    }
    @Test public void failedClocksAndHiddenRowsAreNeverRecoveredByPeekingAhead(){
        int n=960;
        var d=ReceiptMatrixR24Test.mixed(n,433,-1,84);
        var raw=new SwitchTreeR24Test.Fixture(n,314);
        Arrays.fill(raw.a,1430,1470,Double.NaN);
        var meter=new Audit();
        double[] all=run(PARTITION,d,raw.a,raw.b,d.draws,n,Cut.FULL,meter);
        assertTrue(meter.resets>0&&meter.late>0&&meter.expired>0&&meter.issued>300);
        for(int end:new int[]{197,300,562,900}){
            int[][] masked=d.draws.clone();
            for(int i=0;i<n;i++)if(i>=end-1||!d.recordedDrawKnownByR341(i,d.causal.before(end-1)))masked[i]=null;
            double[] prefix=run(PARTITION,d,raw.a,raw.b,masked,end,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(all,end*K),Arrays.copyOf(prefix,end*K),0.);
            for(int i=end*K;i<all.length;i++)assertTrue(Double.isNaN(prefix[i]));
        }
        assertArrayEquals(all,run(PARTITION,d,raw.a,raw.b,d.draws,n,Cut.FULL,null),0.);
        var frozen=new Audit();
        run(PARTITION,d,raw.a,raw.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertEquals(0,frozen.issued);
        var empty=new double[n*K];
        for(double x:run(PARTITION,d,empty,empty,d.draws,n,Cut.FULL,null))assertTrue(Double.isNaN(x));
    }
    @Test public void scopedEvaluationAndDigitRelabellingAgree(){
        var d=ReplayDatasetR27.synthetic(404,297,null);
        try(var cache=new FeatureCacheR27(d)){
            var node=ActionSetR24Test.model(PARTITION);
            double[] a=PolicyAstR27.eval(node.kids[0],cache,1),b=PolicyAstR27.eval(node.kids[1],cache,1);
            double[] full=PolicyAstR27.eval(node,cache,1);
            assertArrayEquals(full,run(PARTITION,d,a,b,d.draws,d.size(),Cut.FULL,null),0.);
            var rows=new ArrayList<ReplayDatasetR27.Row>();
            double[] l=new double[a.length],r=new double[b.length];
            for(int i=0;i<d.size();i++){
                int[] draw=new int[K];
                for(int j=0;j<K;j++){
                    draw[j]=K+1-d.draws[i][j];
                    l[i*K+j]=a[i*K+K-1-j];r[i*K+j]=b[i*K+K-1-j];
                }
                rows.add(new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],draw));
            }
            var e=ReplayDatasetR27.of(rows);
            double[] renamed=run(PARTITION,e,l,r,e.draws,e.size(),Cut.FULL,null);
            for(int i=0;i<d.size();i++)for(int j=0;j<K;j++)
                assertEquals("index "+i,full[i*K+j],renamed[i*K+K-1-j],1e-10);
        }
    }
}
