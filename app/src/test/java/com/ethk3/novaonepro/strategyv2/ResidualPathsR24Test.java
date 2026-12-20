package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24Test.*;
import static com.ethk3.novaonepro.strategyv2.ResidualPathsR24.Ticket;

public final class ResidualPathsR24Test {
    private static final int[] SYMBOLS={1,2,3,4,5,6,7,8,9,10};
    private static final int[] PATH={0,1,2,3,4,5,6,7,8,9};
    private static int[] directions(Random random){
        int[] moves=new int[60];
        for(int pair=0;pair<60;pair+=20){
            int[] order=PATH.clone();
            for(int i=9;i>0;i--){
                int j=random.nextInt(i+1),x=order[i];order[i]=order[j];order[j]=x;
            }
            for(int i=0;i<10;i++){moves[pair+i]=order[i];moves[pair+10+order[i]]=i;}
        }
        return moves;
    }
    private static Ticket issue(ResidualPathsR24 tree,int t,int[] motion,double[] q){
        Ticket f=new Ticket();Arrays.fill(q,t*10,t*10+10,.1);
        tree.predict(f,t,SYMBOLS,PATH,motion,6,q);
        return f;
    }
    @Test public void descendantModelsOnlyTheRemainingErrorAndFallBackIsLocal(){
        var stats=new ResidualPathsR24.Audit();
        var tree=new ResidualPathsR24(1,0,25,true,stats);
        int n=1550;
        double[] q=new double[10*n];Random random=new Random(26572L);
        double gain=0;int cutAt=-1;boolean lostParent=false;
        for(int t=0;t<n;t++){
            int[] moves=directions(random);Ticket f=issue(tree,t,moves,q);
            double[] weights=new double[10];double sum=0;
            for(int i=0;i<10;i++){
                assertTrue(q[t*10+i]>0&&q[t*10+i]<1);
                int a=(moves[i]-moves[0]+10)%10,b=(moves[40+moves[i]]-moves[40+moves[0]]+10)%10;
                sum+=weights[i]=(a==3||a==4?32.:1.)*(b==(t<1200?2:7)?15.:1.);
            }
            double u=random.nextDouble()*sum;
            int win=0;while(win<9&&u>weights[win])u-=weights[win++];
            if(t>=800&&t<1200)gain+=StrictMath.log(10*q[10*t+win]);
            int before=stats.cut;
            tree.settle(f,t+1,win);
            if(t>=1200&&stats.cut>before&&cutAt<0)cutAt=t;
            if(t>1200&&f.reach<1)lostParent=true;
        }
        String report=JsonR27.write(stats.summary())+" gain="+gain+" cutAt="+cutAt;
        System.out.println("SYNTHETIC_RECURSIVE "+report);
        assertTrue(report,stats.depth>=2&&stats.layers[2]>100&&gain>90);
        assertTrue(report,cutAt>=1200&&cutAt<1260&&!lostParent);
    }
    @Test public void promotedBranchesIgnoreLateComparisonsFromTheirPredecessors(){
        var stats=new ResidualPathsR24.Audit();
        var tree=new ResidualPathsR24(1,0,25,true,stats);
        double[] q=new double[10*305];Random random=new Random(99643);
        Ticket stale=null;int changed=-1;
        for(int t=0;t<300;t++){
            int[] m=directions(random);var f=issue(tree,t,m,q);
            int y=0;while((m[y]+10-m[0])%10!=3)y++;
            if(t==40){stale=f;continue;}
            tree.settle(f,t+1,y);
            if(stats.grew!=0){changed=t;break;}
        }
        assertTrue(changed>=48&&changed<160);
        assertNotNull(stale);assertEquals(0,stale.reach);
        int seen=stats.compared;
        tree.settle(stale,changed+1,0);
        assertEquals(seen,stats.compared);assertTrue(stats.ignored>0);
        var frozen=issue(tree,changed+1,directions(random),q);
        assertEquals(1,frozen.reach);
        tree.reset();
        var clean=issue(tree,changed+2,directions(random),q);
        assertEquals(0,clean.reach);
        tree.settle(frozen,changed+3,4);
        assertEquals(seen,stats.compared);
        for(int i=(changed+2)*10;i<(changed+3)*10;i++)assertEquals(.1,q[i],0);
    }
    private static ReplayDatasetR27 deeper(int n,int seed){
        var d=ReplayDatasetR27.synthetic(n,seed,null);
        int[][] x=new int[n][];
        for(int t=0;t<n;t++){
            x[t]=d.draws[t].clone();
            if(t<4)continue;
            int origin=0;
            while(x[t-4][origin]!=x[t-1][3])origin++;
            int winner=x[t-4][(origin+3)%10];
            int slot=0;while(x[t][slot]!=winner)slot++;
            x[t][slot]=x[t][0];x[t][0]=winner;
        }
        return d.withDraws(x);
    }
    @Test public void aShortRegisteredTreeCanLearnADeeperPermutationAtTheRealCaller(){
        int n=1800;var rows=deeper(n,759252);
        var root=path(OFFSET);
        var a=new Audit();
        var y=run(rows,root,Cut.FULL,a);
        var b=new Audit();
        var x=run(rows,root,Cut.NO_RECURSION,b);
        int full=BoundaryRankR24Test.matched(y,400,n,rows.draws);
        int fixed=BoundaryRankR24Test.matched(x,400,n,rows.draws);
        var summary=JsonR27.write(a.growth.summary())+" full="+full+" without="+fixed;
        System.out.println("SYNTHETIC_DEEP "+summary);
        assertTrue(summary,full>1300&&full>fixed+600);
        assertEquals(0,b.growth.issue);
        assertTrue(a.growth.grew>0&&a.growth.changed>0);
        try(var cache=new FeatureCacheR27(rows)){
            var prediction=ReplayEvaluatorR27.predictNext(spec(root),cache,1);
            for(int i=0;i<10;i++)assertEquals(y[(n-1)*10+i],prediction[i],1.e-12);
        }
        int[][] perm=new int[n][10];
        for(int t=0;t<n;t++)for(int j=0;j<10;j++)perm[t][j]=11-rows.draws[t][j];
        var z=run(rows.withDraws(perm),root,Cut.FULL,null);
        for(int i=0;i<n;i++)for(int j=0;j<10;j++)assertEquals(y[10*i+j],z[10*i+9-j],0);
    }
    @Test public void noInternalCandidateMayWinByRewritingTheRowsUsedToProposeIt(){
        var a=new ResidualPathsR24.Audit();
        var tree=new ResidualPathsR24(1,0,25,true,a);
        var random=new Random(927);double[] q=new double[7000];
        for(int i=0;i<700;i++){
            int[] m=directions(random);var x=issue(tree,i,m,q);
            int y=0;
            if(i<24){while((m[y]+10-m[0])%10!=6)y++;}
            else y=random.nextInt(10);
            assertEquals(0,x.reach);
            tree.settle(x,i+1,y);
        }
        assertTrue(a.confirmed>=1);assertEquals(0,a.grew);
        assertTrue(a.refused>0&&a.regenerated>0&&a.alternative>0);
        for(double p:q)assertEquals(.1,p,0);
    }
}
