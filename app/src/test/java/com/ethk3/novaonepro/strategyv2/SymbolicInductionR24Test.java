package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;

/** Planted mechanisms falsify the search. These artificial data never
 * enter the runtime input, monetary accounts or qualification stores. */
public class SymbolicInductionR24Test {
    @Test public void fitGridHasTheExactHistoricalMinimumAndNeverReadsTheVetoRows(){
        java.util.Random rng=new java.util.Random(4726019);
        int cases=0;
        for(int n:new int[]{1,15,16,17,128,255,256,384})for(int kind=0;kind<9;kind++){
            double[] x=new double[(n+2)*10];int[] y=new int[n+2];
            for(int k=0;k<n;k++){
                y[k]=rng.nextInt(10);
                for(int j=0;j<10;j++)x[10*k+j]=kind==0?0:kind==1?1e-15*rng.nextGaussian():
                        rng.nextGaussian()+(j==y[k]?kind*.3-1:0);
            }
            x[n*10]=Double.NaN;y[n]=100;
            double best=Double.POSITIVE_INFINITY,tau=1;
            for(double t:ReplayEvaluatorR27.TEMPERATURES){
                double sum=0;double[] z=new double[10],prob=new double[10];
                for(int row=0;row<n;row++){
                    assertTrue(ReplayEvaluatorR27.standardize(x,row,z));
                    ReplayEvaluatorR27.softmax(z,t,null,prob);
                    sum-=StrictMath.log(Math.max(1e-12,prob[y[row]]));
                }
                if(sum<best){best=sum;tau=t;}
            }
            ScaleFit got=fitGrid(x,y,n);
            assertEquals(Double.doubleToLongBits(best),Double.doubleToLongBits(got.loss));
            assertEquals(tau,got.temperature,0);
            if(kind==0)assertEquals(.25,got.temperature,0);
            assertThrows(IllegalStateException.class,()->fitGrid(x,y,n+1));
            cases++;
        }
        System.out.println("R24_SYMBOLIC_GRID_BIT_PARITY windows="+cases+" temperatures="+ReplayEvaluatorR27.TEMPERATURES.length);
    }
    static ReplayDatasetR27 source(int mode,long seed){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,seed,null);
        if(mode==0)return d;
        StatsR27.SplitMix random=new StatsR27.SplitMix(seed+11);
        int[][] x=new int[d.size()][];
        int[] last=new int[11];
        for(int t=0;t<d.size();t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t>40&&random.chance(.91)){
                int[] previous=x[t-1];
                int which=1+random.nextInt(mode==3?3:2);
                int target=previous[which];
                if(mode==2){
                    int oldest=1;
                    for(int j=2;j<=10;j++)if(last[j]<last[oldest])oldest=j;
                    if(random.chance(.56))target=oldest;
                    else target=previous[1];
                }
                if(mode==4){
                    target=previous[1];
                    for(int k=2;k<6;k++)if(last[previous[k]]<last[target])target=previous[k];
                }
                int j=0;while(a[j]!=target)j++;
                a[j]=a[0];a[0]=target;
            }
            last[a[0]]=t;
        }
        return d.withDraws(x);
    }
    static CreationBudgetR31 budget(){return new CreationBudgetR31(27,1L<<31,1L<<30);}
    static Result run(ReplayDatasetR27 d){
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            return infer(c,1,0,0,4,6,Collections.emptySet(),budget());
        }
    }
    @Test public void changingTheHistoryAloneChangesTheLearnedMechanismAndExecutable(){
        Set<String> structures=new HashSet<>(),policies=new HashSet<>();
        for(int mode=0;mode<=4;mode++){
            Result a=run(source(mode,2352L));
            System.out.println("R24_INDUCTION_TEST mode="+mode+" "+JsonR27.write(a.paper));
            if(mode==0){assertNull(a.proposal);continue;}
            if(a.proposal==null)continue;
            assertEquals("SEND_TO_BIRTH_GATE",a.paper.get("result"));
            assertEquals(Collections.emptyList(),PolicyContractR30.violations(a.proposal));
            assertEquals(a.proposal.policyHash(),PolicySpecR27.parse(a.proposal.fullJson()).policyHash());
            assertTrue(((List<?>)a.paper.get("leaveOneOut")).size()>=2);
            structures.add((String)a.paper.get("idea"));policies.add(a.proposal.policyHash());
        }
        assertTrue(structures.toString(),structures.size()>=2);
        assertTrue(policies.size()>=2);
    }

    static InductionLedgerR24 reopen(InductionLedgerR24 ledger){
        String encoded=JsonR27.write(ledger.snapshot());
        InductionLedgerR24 next=InductionLedgerR24.restore(JsonR27.parse(encoded));
        assertEquals(encoded,JsonR27.write(next.snapshot()));
        return next;
    }
    @SuppressWarnings("unchecked") static Map<String,Object> obj(Object x){return (Map<String,Object>)x;}

    @Test public void selectionAndSealedSuffixCannotChangeTheFitAndVetoCannotChangeTheExpression(){
        ReplayDatasetR27 d=source(2,2352L);
        Result original=run(d);
        assertNotNull(original.proposal);
        ReplayDatasetR27 replacement=source(0,7839L);
        int trainTo=SplitR27.of(d,null).trainTo;
        int[][] rows=d.draws.clone();
        System.arraycopy(replacement.draws,trainTo,rows,trainTo,rows.length-trainTo);
        assertEquals(JsonR27.write(original.paper),JsonR27.write(run(d.withDraws(rows)).paper));
        int veto=Arrays.binarySearch(d.ordinals,((Number)original.paper.get("vetoStart")).longValue());
        assertTrue(veto>=0);
        System.arraycopy(replacement.draws,veto,rows,veto,rows.length-veto);
        Result challenged=run(d.withDraws(rows));
        assertEquals(original.paper.get("expression"),challenged.paper.get("expression"));
        assertEquals(original.paper.get("search"),challenged.paper.get("search"));
        assertNotEquals(original.paper.get("vetoGainNats"),challenged.paper.get("vetoGainNats"));
        assertNull(challenged.proposal);
    }

    @Test public void realSelectReadbackSurvivalAndRefutationWithSameProgram(){
        for(int mode=0;mode<3;mode++){
            ReplayDatasetR27 d=source(2,2352L);
            if(mode==1){
                int[][] x=d.draws.clone();int start=SplitR27.of(d,null).selectFrom;
                System.arraycopy(source(0,965L).draws,start,x,start,x.length-start);d=d.withDraws(x);
            }
            try(FeatureCacheR27 f=new FeatureCacheR27(d);
                EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                InductionLedgerR24 ledger=new InductionLedgerR24();CreationBudgetR31 b=budget();
                assertNull(ledger.reserve(c,1,1,6,b));assertFalse(ledger.active());
                PolicySpecR27 p=ledger.reserve(c,1,10,6,b);
                assertNotNull(p);ledger=reopen(ledger);assertTrue(ledger.tracks(p));
                Map<String,Object> damaged=ledger.snapshot();obj(damaged.get("trial")).put("axis",6);
                assertThrows(IllegalStateException.class,()->InductionLedgerR24.restore(damaged));
                EvolutionLoopR27.Pending trial=new EvolutionLoopR27.Pending();trial.spec=p;
                trial.state="BORN";trial.trace=c.selectTrace(p,c.temperature(p));
                List<EvolutionLoopR27.Pending> all=Collections.singletonList(trial);
                if(mode==2)b=new CreationBudgetR31(27,1,1);
                ledger.measure(c,1,all,b,null);long paid=b.spentThisGeneration();
                ledger=reopen(ledger);ledger.measure(c,1,all,b,null);
                assertEquals(paid,b.spentThisGeneration());
                EvolutionLoopR27.Member m=new EvolutionLoopR27.Member();m.spec=p;
                Map<String,Object> receipt=ledger.finish(all,Collections.singletonList(m));
                System.out.println("R24_INDUCTION_SELECT mode="+mode+" "+JsonR27.write(receipt));
                assertEquals(String.valueOf(receipt.get("result")),mode==0,receipt.get("retained"));
                assertEquals(mode==0,((Number)receipt.get("excludeNext")).intValue()==0);
                if(mode==2)assertEquals("DEFERRED_ABLATIONS",receipt.get("result"));
                assertFalse(ledger.active());assertNull(ledger.finish(all,Collections.singletonList(m)));
                assertEquals(0L,((Number)receipt.get("cursor")).longValue());
                assertEquals(1L,((Number)reopen(ledger).snapshot().get("next")).longValue());
            }
        }
    }

    @Test public void noChangeToActionLimitAndNoSecondAttemptWhenConfidenceSaturates(){
        ReplayDatasetR27 d=source(2,2352L);
        Result r=run(d);PolicySpecR27 p=r.proposal;
        assertTrue(p.threshold>.04);
        assertFalse(p.fitTemperature);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            PolicySpecR27 untrained=executable(p.ast,p.position,0,0,"untrained");
            double tau=c.temperature(untrained);
            ReplayEvaluatorR27.Trace trace=c.selectTrace(untrained,tau);
            SuccessiveHalvingR27.Result prior=SuccessiveHalvingR27.run(Collections.singletonList(
                    new SuccessiveHalvingR27.Candidate(untrained,trace,tau)),c.split);
            assertEquals("ACT_RATE_GT_60PCT",prior.retired.get(0).retiredReason);
            SuccessiveHalvingR27.Result actual=SuccessiveHalvingR27.run(Collections.singletonList(
                    new SuccessiveHalvingR27.Candidate(p,c.selectTrace(p,c.temperature(p)),p.temperature)),c.split);
            assertEquals(1,actual.survivors.size());
            assertEquals(1.0,new PolicyContrastR24(trace,c).actions/(double)c.split.selectSize(),1e-10);
            assertThrows(IllegalArgumentException.class,()->calibrated(untrained,tau,.0399));
        }
    }
    @Test public void tenSeededPositionVisitsConsumeFailuresWithoutReplayingTheSameHypothesis(){
        ReplayDatasetR27 d=source(0,2352L);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null);
            EvalContextR27 shuffled=new EvalContextR27(f,c.split,d.draws.clone())){
            InductionLedgerR24 ledger=new InductionLedgerR24();
            assertEquals("NOT_OBSERVED_TRAINING",infer(shuffled,1,0,0,2,6,Collections.emptySet(),budget()).paper.get("result"));
            CreationBudgetR31 locked=new CreationBudgetR31(3,1,1);
            assertEquals("INSUFFICIENT_BUDGET",infer(c,1,0,0,2,6,Collections.emptySet(),locked).paper.get("result"));
            assertEquals(0,locked.spentThisGeneration());
            Map<String,Object> remember=null;
            for(int g=0;g<=10;g++){
                CreationBudgetR31 b=budget();
                PolicySpecR27 p=ledger.reserve(c,g,6,6,b);
                ledger=reopen(ledger);
                assertNull(p);
                Map<String,Object> receipt=ledger.finish(Collections.emptyList(),Collections.emptyList());
                assertEquals(g%10+1,((Number)receipt.get("axis")).intValue());
                if(g==0)remember=receipt;
                if(g==10){
                    assertEquals(remember.get("feedback"),receipt.get("previous"));
                    assertEquals(((Number)remember.get("excludeNext")).intValue(),((Number)receipt.get("previousLag")).intValue());
                    assertNotEquals(obj(remember.get("fit")).get("primaryLag"),obj(receipt.get("fit")).get("primaryLag"));
                    assertNotEquals(obj(remember.get("fit")).get("atoms"),obj(receipt.get("fit")).get("atoms"));
                }
                ledger=reopen(ledger);
            }
            ledger.invalidate();
            assertEquals(11L,ledger.snapshot().get("next"));assertTrue(((List<?>)ledger.snapshot().get("negative")).isEmpty());
        }
    }

    static ReplayDatasetR27 regime(int width){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,944245L,null);
        StatsR27.SplitMix random=new StatsR27.SplitMix(71022);
        int[][] x=new int[d.size()][];
        for(int t=0;t<d.size();t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t<32||!random.chance(.94))continue;
            int positives=0;
            for(int t0=t-32;t0<t;t0++)if(width==0?x[t0][0]%2==1:x[t0][0]>5)positives++;
            int left=x[t-1][1],right=x[t-1][2];
            boolean high=positives>16;
            boolean l=positives!=16&&high==(width==0?left%2==1:left>5);
            boolean r=positives==16||high!=(width==0?right%2==1:right>5);
            if(!l&&!r)continue;
            int target=l&&(!r||random.chance(.5))?left:right;
            int j=0;while(a[j]!=target)j++;
            a[j]=a[0];a[0]=target;
        }
        return d.withDraws(x);
    }
    @Test public void coarseControlCanBeReconstructedButIsNotOfferedForDiscovery(){
        for(int mode=0;mode<=1;mode++){
            ReplayDatasetR27 d=regime(mode);
            Result discovered=run(d);
            String search=String.valueOf(discovered.paper.get("atoms"));
            for(String c:Arrays.asList("oddeven","bigsmall","freq","sumbucket"))assertFalse(search,search.contains(c));
            // Legacy fixture still tests the original solver, completely
            // outside production generation, against two elementary splits.
            try(FeatureCacheR27 f=new FeatureCacheR27(d);
                EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                int[] rows=sample(c),y=new int[rows.length];
                for(int i=0;i<y.length;i++)y[i]=d.draws[rows[i]][0]-1;
                List<Column> raw=new ArrayList<>();
                for(PolicyAstR27.Node leaf:Arrays.asList(PolicyAstR27.leaf(mode==0?"oddeven":"bigsmall",1,32),
                        PolicyAstR27.leaf("cross",2,1),PolicyAstR27.leaf("cross",3,1))){
                    PolicyAstR27.Node n=PolicyAstR27.op("zscore",leaf);
                    double[] x=new double[10*y.length];
                    try(PolicyAstR27.ScopedScoresR31 scores=c.borrowScoresR24(executable(n,1,0,0,"legacy"),rows[y.length-1]+1)){
                        for(int k=0;k<x.length;k++)x[k]=scores.at(rows[k/10]*10+k%10);
                    }
                    raw.add(new Column(n,x,1L<<raw.size(),false,0));
                }
                ConditionalModelTreeR24.Fit legacy=new ConditionalModelTreeR24(raw,y,y.length*2/3,6,0).grow(new LinkedHashMap<>());
                assertNotNull(legacy);assertTrue(legacy.controls.size()>=4);
                assertTrue(legacy.function.expression.toString().contains(mode==0?"oddeven":"bigsmall"));
            }
        }
    }
    static ReplayDatasetR27 relational(int mode){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,944245L,null);
        StatsR27.SplitMix random=new StatsR27.SplitMix(71022);
        int[][] x=new int[d.size()][];
        double[] prob=new double[10];
        int[][] pair=new int[11][10];int lag=mode+1;
        for(int t=0;t<d.size();t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t>=lag)for(int j=0;j<10;j++)prob[j]=pair[x[t-lag][0]][j];
            if(t>=32&&random.chance(.94)){
                int left=x[t-1][1],right=x[t-1][2];
                // Both arms are indispensable. Routing depends on rank
                // in the exposed prefix, independent of number encoding.
                int rankL=0,rankR=0;
                for(double v:prob){if(v<prob[left-1])rankL++;if(v<prob[right-1])rankR++;}
                boolean l=rankL<5;
                boolean r=rankR>=5;
                if(l||r){
                    int want=l&&(!r||random.chance(.5))?left:right;
                    int j=0;while(a[j]!=want)j++;
                    a[j]=a[0];a[0]=want;
                }
            }
            if(t>=lag)pair[x[t-lag][0]][a[0]-1]++;
        }
        return d.withDraws(x);
    }
    @Test public void aFittedSplitAndItsLeafProgramsRequireAllBranches(){
        for(int mode=0;mode<=1;mode++){
            Result r=run(relational(mode));
            System.out.println("R24_ABLATE_REGIME "+mode+" "+JsonR27.write(r.paper));
            assertEquals("CONDITIONAL_NEWTON",r.paper.get("model"));
            assertNotNull(r.proposal);
            assertTrue(r.proposal.ast.toString().contains(mode==0?"trans1":"trans2"));
            assertEquals(4,((List<?>)r.paper.get("leaveOneOut")).size());
        }
    }
}
