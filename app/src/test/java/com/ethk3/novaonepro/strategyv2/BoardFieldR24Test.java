package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

public final class BoardFieldR24Test {
    static PolicySpecR27 contract(String op,int a,int b){
        return policy(PolicyAstR27.leaf(op,a,b),IdeaFamilyR27.meta("I04","GENERATE",0,714,"all ten"));
    }
    static ReplayDatasetR27 moving(int n,int cut,int early,int late,int source){
        var d=ReplayDatasetR27.synthetic(n,631515,null);
        var rng=new Random(734521);
        int[][] labels=new int[n][];
        for(int i=0;i<n;i++){
            int[] a=labels[i]=d.draws[i].clone();
            if(i==0||rng.nextDouble()>.72)continue;
            int dest=i<cut?early:late;
            int want=labels[i-1][source],from=0;
            while(a[from]!=want)from++;
            a[from]=a[dest];a[dest]=want;
        }
        return d.withDraws(labels);
    }
    @Test public void followsOutOfSampleTransferWithoutChangingProgramIdentity(){
        var p=contract(TRANSPORT,0,0);
        String id=p.policyHash();
        for(int offset:new int[]{0,3,7}){
            int start=(2+offset)%K,end=(8+offset)%K,source=(5+offset)%K;
            var d=moving(1410,685,start,end,source);
            try(var f=new FeatureCacheR27(d)){
                var tr=ReplayEvaluatorR27.run(p,f,d.draws,1,0,d.size());
                int[] matched={0,0},available={0,0},acted={0,0},correct={0,0};
                for(int t=0;t<d.size();t++){
                    if(tr.skipped[t])continue;
                    int k=t<685?0:1,pos=tr.at(t);
                    int y=d.draws[t][pos-1]-1;
                    boolean hit=false;
                    for(int j=0;j<3;j++)hit|=tr.k3[3*t+j]==y;
                    assertEquals(hit?1:0,tr.hit[t]);
                    if(t<300||k==1&&t<1100)continue;
                    available[k]++;if(pos==1+(k==0?start:end))matched[k]++;
                    if(tr.act[t]){acted[k]++;correct[k]+=tr.hit[t];}
                }
                System.out.println("FIELD_FIXTURE "+Arrays.toString(matched)+" positions for "+Arrays.toString(available)+
                        " selected="+Arrays.toString(acted)+" hits="+Arrays.toString(correct));
                for(int k=0;k<2;k++){
                    assertTrue(available[k]>=300);
                    assertTrue(matched[k]>.80*available[k]);
                    assertTrue(acted[k]>0);assertTrue(correct[k]>.55*acted[k]);
                }
                assertEquals(id,p.policyHash());
            }
        }
    }
    @Test public void traceUsesThePhysicalRowAndMatchesColdLiveRead(){
        var d=moving(1100,600,5,3,2);
        for(String op:OPS){
            var p=contract(op,POOL.equals(op)?2:0,1);
            assertTrue(BoardProgramR24.contract(p));
            assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
            assertTrue(FormulaMechanismR24.applicationInput(p));
            try(var f=new FeatureCacheR27(d);var fresh=new FeatureCacheR27(d)){
                var gate=new BirthGateR27(f,SplitR27.of(d,null).trainTo).checkCandidate(p);
                assertTrue(gate.detail,gate.ok);
                var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
                int t=d.size()-1;
                BoardFieldR24.Frame[] box={null};
                var a=ReplayEvaluatorR27.predictNext(p,fresh,1,null,null,box);
                assertEquals(15,a.length);assertNotNull(box[0]);
                assertEquals(tr.at(t),box[0].selected);assertEquals(tr.at(t),a[14],0.);
                for(int i=0;i<K;i++){
                    double total=0.;
                    for(int j=0;j<K;j++)total+=box[0].values[K*i+j];
                    assertEquals(1.,total,1.e-9);
                    assertEquals(tr.lastProbs[i],a[i],0.);
                }
                for(int i=0;i<3;i++)assertEquals(tr.k3[t*3+i],a[10+i],0.);
                assertEquals(tr.act[t]?1.:0.,a[13],0.);
            }
        }
    }
    @Test public void noFutureDrawMayDetermineWhichPositionWasChosen(){
        var d=moving(401,200,5,3,2);
        for(String op:OPS){
            var p=contract(op,extend(0,3),extend(0,-7));
            int t=222;
            int[][] z=d.draws.clone();
            for(int j=t;j<z.length;j++)z[j]=d.draws[(j+5)%d.size()].clone();
            var other=d.withDraws(z);
            double[] a=new double[10*d.size()],b=a.clone();
            var left=new BoardFieldR24.Stream(p.ast,d).run(d.draws,d.size(),a,false);
            var right=new BoardFieldR24.Stream(p.ast,other).run(other.draws,other.size(),b,false);
            assertTrue(left.at(t)>0);
            assertArrayEquals(Arrays.copyOf(left.position,t+1),Arrays.copyOf(right.position,t+1));
            assertArrayEquals(Arrays.copyOf(a,K*(t+1)),Arrays.copyOf(b,K*(t+1)),0.);
            assertTrue(left.switches>0);
        }
    }
    @Test public void illegalPositionAndNestedProgramsAreNotAdmitted(){
        var p=contract(TRANSPORT,0,0);
        var fixed=new PolicySpecR27(p.ast,8,p.rule,0,.30,1,false,0,0,p.meta);
        assertFalse(BirthGateR27.candidateContract(fixed).ok);
        assertFalse(BirthGateR27.candidateContract(p.withAst(PolicyAstR27.op("neg",p.ast),p.meta)).ok);
        assertFalse(valid(PolicyAstR27.leaf(POOL,1,1)));
        assertFalse(valid(PolicyAstR27.leaf(RELATION,0,0)));
        assertEquals(-1,extend(2,-2));
        assertFalse(word(32));
        assertFalse(word(-1));
        assertEquals(-1,BoardFieldR24.best(new double[10]));
        var t=new ReplayEvaluatorR27.Trace(2,0,2,0,1.);
        assertThrows(IllegalStateException.class,()->t.at(0));
        t.bind(0,1);t.bind(1,3);Arrays.fill(t.act,true);Arrays.fill(t.skipped,false);
        assertNotEquals(t.signature(0),t.signature(1));
    }
}
