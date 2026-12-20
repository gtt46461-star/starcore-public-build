package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.PairDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;

public class PairDesignR24Test {
    @Test public void momentFactorizationMatchesAllPairsOfTriples(){
        int[] rows=new int[WIDTH];
        long[][] m=new long[3][3];
        for(int a=1;a<1024;a++)if(Integer.bitCount(a)==3)
        for(int b=1;b<1024;b++)if(Integer.bitCount(b)==3){
            int k=Integer.bitCount(a&b);rows[k]++;
            for(int i=0;i<K;i++){
                int u=(a>>i)&1,v=(b>>i)&1;
                int[] x={10*u-3,10*v-3,10*u*v-k};
                for(int j=0;j<3;j++)for(int l=0;l<3;l++)m[j][l]+=x[j]*x[l];
            }
        }
        for(long[] r:m)for(int j=0;j<3;j++)r[j]/=10;
        long full=0;
        for(int j=0;j<3;j++){
            int k=(j+1)%3,l=(j+2)%3;
            full+=m[0][j]*(m[1][k]*m[2][l]-m[1][l]*m[2][k]);
        }
        assertEquals(full,joint(rows));assertTrue(full>0);
        assertEquals(0,joint(new int[]{100,0,0,0}));
        assertEquals(0,joint(new int[]{0,0,0,100}));
    }
    private static void put(ReplayEvaluatorR27.Trace f,int t,int mask){
        f.skipped[t]=false;int k=0;
        for(int j=0;j<K;j++)if((mask&(1<<j))!=0)f.k3[t*3+k++]=j;
    }
    @Test public void swappingNamesOrCopyingOneHalfCannotCreateATemporalDegreeOfFreedom(){
        var d=ReplayDatasetR27.synthetic(2500,7001,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            int n=d.size(),start=c.split.selectFrom,end=c.split.selectTo;
            var a=new ReplayEvaluatorR27.Trace(n,0,end,1,1);
            var b=new ReplayEvaluatorR27.Trace(n,0,end,1,1);
            for(int t=start;t<end;t++){
                put(a,t,(t&1)==0?7:11);put(b,t,(t&1)==0?11:7);
            }
            var stationary=PairDesignR24.read(c,a,b);
            assertEquals(0.,stationary.score(INNOVATION),0.);
            assertTrue(stationary.score(EXCHANGE)>0&&stationary.score(PARTITION)>0);
            for(int t=start;t<end;t+=2)put(b,t,19);
            var turning=PairDesignR24.read(c,a,b);
            assertTrue(turning.score(INNOVATION)>0);
            Arrays.fill(a.hit,(byte)1);Arrays.fill(b.act,true);
            assertEquals(turning.score(INNOVATION),PairDesignR24.read(c,a,b).score(INNOVATION),0.);
            Arrays.fill(b.skipped,(start+end)/2,end,true);
            for(String role:ROLES)assertEquals(0.,PairDesignR24.read(c,a,b).score(role),0.);
        }
    }
    @Test public void generationAndMemberProofsCannotMigrateBetweenQuestions(){
        var d=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var initial=ActionStudyR24Test.initial(c,PolicyAstR27.leaf("knn",2,5),1);
            var copy=reopened(initial);assertNotNull(carry(copy,c,1,BUILD));
            ResearchSheetR24.seal(copy);
            String text=ResearchSheetR24.read(copy,0,d.datasetHash);
            assertTrue(text.contains("单号换位")&&text.contains("跨期误差")&&text.contains("共同与分歧"));
            for(int i=0;i<4;i++){
                var altered=reopened(initial);
                var ticket=read(altered,ActionStudyR24.NEXT);
                var selected=read(read(ticket,DESIGNS),PARTITION);
                var field=read(selected,PairDesignR24.KEY);
                if(i==0)field.put("firstJoint",-1L);
                if(i==1)field.put("role",EXCHANGE);
                if(i==2)read(selected,"left").put("id",read(selected,"right").get("id"));
                if(i==3)read(selected,"right").put("index",read(selected,"left").get("index"));
                ticket.remove("seal");ticket.put("seal",ResearchSignalR24.hash(ticket));
                assertThrows(IllegalStateException.class,()->carry(altered,c,1,BUILD));
            }
            var legacy=reopened(initial);var ticket=read(legacy,ActionStudyR24.NEXT);
            ticket.remove(DESIGNS);ticket.remove(PairDesignR24.KEY);
            ticket.remove("seal");ticket.put("seal",ResearchSignalR24.hash(ticket));
            assertNotNull(carry(legacy,c,1,BUILD));
            for(String role:new String[]{COVER,EXCHANGE})
                assertEquals(decode(ticket,c,1)[0].policyHash(),decode(ticket,c,1,role)[0].policyHash());
        }
    }
}
