package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Signal controls and corruptions only. The production loop never sees a fixture rule. */
@SuppressWarnings("unchecked")
public class SubtreeFrontierR24Test {
    static double fn(int kind, double x,double y){
        switch(kind){
            case 0:return x+y;
            case 1:return x-y;
            case 2:return x*y;
            case 3:return Math.min(x,y);
            case 4:return Math.max(x,y);
            default:throw new AssertionError();
        }
    }
    static double[] z(int[] row){
        double[] result=new double[10];
        double mu=Arrays.stream(row).average().getAsDouble(),s=0;
        for(int i=0;i<10;i++){result[i]=row[i]-mu;s+=result[i]*result[i];}
        if(s>0)for(int i=0;i<10;i++)result[i]/=StrictMath.sqrt(s/10);
        return result;
    }
    static ReplayDatasetR27 dataset(int first,int second,int link,long seed,int sign){
        ReplayDatasetR27 original=ReplayDatasetR27.synthetic(3000,seed,null);
        int[][] x=new int[original.size()][];
        int[][][] counts=new int[2][10][10];
        StatsR27.SplitMix random=new StatsR27.SplitMix(seed+1);
        for(int t=0;t<x.length;t++){
            int[] a=x[t]=original.draws[t].clone();
            if(t>=40&&random.chance(.91)){
                int[] last=x[t-1];
                double[] one=z(counts[0][last[0]-1]),two=z(counts[1][x[t-2][0]-1]);
                double best=Double.NEGATIVE_INFINITY;int at=0;
                for(int d=1;d<=10;d++){
                    double l=fn(first,d==last[1]?3:-1./3,one[d-1]);
                    double r=fn(second,d==last[2]?3:-1./3,two[d-1]);
                    double y=sign*fn(link,l,r)+1.e-5*random.nextInt(100);
                    if(y>best){best=y;at=d;}
                }
                int j=0;while(a[j]!=at)j++;
                a[j]=a[0];a[0]=at;
            }
            for(int k=0;k<2;k++)if(t>k)counts[k][x[t-1-k][0]-1][a[0]-1]++;
        }
        return original.withDraws(x);
    }

    @Test public void movementOfInputsCannotMintABranchAndRankIsLimitedByItsWeakHalf(){
        var pool=new SubtreeFrontierR24();
        Node a=op("zscore",leaf("trans2")),b=op("zscore",leaf("cross",2,1));
        Node c=op("zscore",leaf("gap",1)),d=op("zscore",leaf("trans1"));
        double[] x=new double[2560];x[0]=7.0;
        var p=new SymbolicInductionR24.Column(op("add",a,b),x,3L,false,1);
        var q=new SymbolicInductionR24.Column(op("mul",c,d),x,12L,false,1);
        pool.consider(0,p,256,200,0,128,128);
        pool.consider(0,p,256,200,-1,128,128);
        pool.consider(2,q,256,4,1,1,128);
        assertTrue(((List<?>)pool.audit().get("branches")).isEmpty());
        pool.consider(0,p,256,12,21,128,128);
        pool.consider(2,new SymbolicInductionR24.Column(op("mul",a,d),x,9L,false,2),256,12,13,128,128);
        pool.expand((one,two,k)->fail("shared signal"));
        pool.consider(2,q,256,18,22,128,128);
        x[0]=-9.0;
        Set<String> ops=new TreeSet<>();
        pool.expand((one,two,k)->{
            assertEquals(7.0,one.values[0],0);assertEquals(7.0,two.values[0],0);
            assertEquals(0L,one.used&two.used);
            ops.add(SymbolicInductionR24.JOIN[k]);
        });
        assertEquals(new TreeSet<>(Arrays.asList("min","max")),ops);
    }

    @Test public void trainingChangesTopologySelectionCannotChangeFitAndEachControlIsRequired(){
        ReplayDatasetR27 a=dataset(2,2,0,31242L,1);
        var p=run(a);
        var q=run(dataset(2,4,3,31242L,1));
        assertEquals("TWO_SUBTREES",p.paper.get("model"));
        assertEquals("TWO_SUBTREES",q.paper.get("model"));
        assertNotNull(p.proposal);assertNotNull(q.proposal);
        assertNotEquals(p.paper.get("ideaKey"),q.paper.get("ideaKey"));
        assertNotEquals(p.paper.get("strategyKey"),q.paper.get("strategyKey"));
        assertNotEquals(p.paper.get("structure"),q.paper.get("structure"));
        assertNotEquals(p.paper.get("expression"),q.paper.get("expression"));
        for(var item:Arrays.asList(p,q)){
            assertEquals(6,((List<?>)item.paper.get("leaveOneOut")).size());
            SubtreeFrontierR24.verify(item.proposal.ast,item.paper);
            for(int k=0;k<6;k++){
                var changed=obj(JsonR27.parse(JsonR27.write(item.paper)));
                var controls=(List<Map<String,Object>>)changed.get("leaveOneOut");
                controls.get(k).put("remaining",item.proposal.ast.toString());
                assertThrows(IllegalStateException.class,()->SubtreeFrontierR24.verify(item.proposal.ast,changed));
                controls.remove(k);
                assertThrows(IllegalStateException.class,()->SubtreeFrontierR24.verify(item.proposal.ast,changed));
            }
        }
        var other=source(0,4912L);
        int start=SplitR27.of(a,null).trainTo;
        int[][] x=a.draws.clone();
        System.arraycopy(other.draws,start,x,start,x.length-start);
        assertEquals(JsonR27.write(p.paper),JsonR27.write(run(a.withDraws(x)).paper));
        int veto=Arrays.binarySearch(a.ordinals,((Number)p.paper.get("vetoStart")).longValue());
        assertTrue(veto>=0);
        System.arraycopy(other.draws,veto,x,veto,x.length-veto);
        var bad=run(a.withDraws(x));
        for(String key:Arrays.asList("subtrees","model","expression","fitTemperature","search","margin"))
            assertEquals(key,p.paper.get(key),bad.paper.get(key));
        assertNull(bad.proposal);
        assertNull(run(source(0,121502L)).proposal);
        var redundant=run(dataset(2,3,1,31242L,1));
        assertEquals("TWO_SUBTREES",redundant.paper.get("model"));
        assertEquals("REDUNDANT_TERM",redundant.paper.get("result"));
        assertNull(redundant.proposal);
    }
    @Test public void noSearchWhenShortOfBudgetAndNoTamperedReopenWithRecomputedOuterDigest(){
        ReplayDatasetR27 data=dataset(2,4,3,31242L,1);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            long need=SymbolicInductionR24.units(c,4);
            assertTrue(need>SubtreeFrontierR24.cost(SymbolicInductionR24.MAX_ROWS));
            var refused=new CreationBudgetR31(7,need,need-1);
            var out=SymbolicInductionR24.infer(c,1,0,0,4,6,Collections.emptySet(),refused);
            assertNull(out.proposal);
            assertEquals("INSUFFICIENT_BUDGET",out.paper.get("result"));
            assertEquals(0L,refused.spentThisGeneration());
            var b=new CreationBudgetR31(7,need,need);
            InductionLedgerR24 ledger=new InductionLedgerR24();
            var policy=ledger.reserve(c,0,8,6,b);
            assertNotNull(policy);assertEquals(need,b.spentThisGeneration());
            assertTrue(reopen(ledger).tracks(policy));
            Map<String,Object> clean=obj(JsonR27.parse(JsonR27.write(ledger.snapshot())));
            assertTrue(InductionLedgerR24.restore(seal(clean)).tracks(policy));
            for(int kind=0;kind<12;kind++){
                var snapshot=obj(JsonR27.parse(JsonR27.write(clean)));
                Map<String,Object> trial=obj(snapshot.get("trial")),fit=obj(trial.get("fit"));
                assertEquals("TWO_SUBTREES",fit.get("model"));
                var book=obj(fit.get("subtrees"));
                var recorded=(List<List<Object>>)book.get("branches");
                int probes=((Number)book.get("comparisons")).intValue();
                assertTrue(probes>1);
                switch(kind){
                    case 0: ((List<?>)fit.get("leaveOneOut")).remove(0); break;
                    case 1: book.put("comparisons",probes-1); break;
                    case 2: book.put("comparisons",probes+.5); break;
                    case 3: recorded.get(1).set(0,recorded.get(0).get(0)); break;
                    case 4: recorded.get(0).set(0,"(sub (zscore (trans2)) (zscore (trans2)))"); break;
                    case 5: fit.remove("subtrees"); break;
                    case 6: ((List<?>)fit.get("atoms")).clear(); break;
                    case 7: fit.put("tested",1+((Number)fit.get("tested")).intValue()); break;
                    case 8: fit.put("vetoGainNats",Arrays.asList(5,-1)); break;
                    case 9: fit.put("vetoLogLoss",0.001); break;
                    case 10: fit.put("vetoFullRows",0); break;
                    case 11: book.put("fitOnly",false); break;
                    default: throw new AssertionError();
                }
                var rehashed=seal(snapshot);
                var failure=assertThrows(IllegalStateException.class,()->InductionLedgerR24.restore(rehashed));
                assertEquals("changed field "+kind,"R24_SUBTREE_EVIDENCE",failure.getMessage());
            }
        }
    }

    // Change both checksums in the same canonical payload as a genuine restart.
    private static Map<String,Object> seal(Map<String,Object> snapshot){
        Map<String,Object> trial=obj(snapshot.get("trial"));
        trial.remove("plan");
        trial.put("plan",StatsR27.sha256(JsonR27.write(trial)));
        snapshot.remove("digest");
        snapshot.put("digest",StatsR27.sha256(JsonR27.write(snapshot)));
        return obj(JsonR27.parse(JsonR27.write(snapshot)));
    }

    @Test public void rejectedBranchesMustAlsoAccountForActualTestsBeforeExclusion(){
        var history=dataset(2,3,1,31242L,1);
        try(FeatureCacheR27 cache=new FeatureCacheR27(history);
            EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(history,null),null)){
            long cost=SymbolicInductionR24.units(c,4);
            var ledger=new InductionLedgerR24();
            assertNull(ledger.reserve(c,0,8,6,new CreationBudgetR31(7,cost,cost)));
            assertTrue(reopen(ledger).active());
            var snapshot=obj(JsonR27.parse(JsonR27.write(ledger.snapshot())));
            var fit=obj(obj(snapshot.get("trial")).get("fit"));
            assertEquals("REDUNDANT_TERM",fit.get("result"));
            var pool=obj(fit.get("subtrees"));
            pool.put("comparisons",1+((Number)pool.get("comparisons")).intValue());
            var rehashed=seal(snapshot);
            assertEquals("R24_SUBTREE_EVIDENCE",assertThrows(IllegalStateException.class,
                    ()->InductionLedgerR24.restore(rehashed)).getMessage());
        }
    }
}
