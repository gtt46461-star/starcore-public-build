package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/** Structural controls only. Synthetic outcomes have no score or eligibility. */
public final class FieldAxesR24Test {
    static int index(int[] a,int wanted){
        for(int i=0;i<K;i++)if(a[i]==wanted)return i;
        throw new AssertionError("NOT_A_PERMUTATION");
    }
    // These two signed relations predict no fixed physical target. Relabel
    // both dimensions and the recovered arguments must remain identical.
    static ReplayDatasetR27 coupled(){
        var d=ReplayDatasetR27.synthetic(3100,4421,null);
        int[][] y=new int[d.size()][];
        for(int t=0;t<y.length;t++){
            if(t<6||t%7==2){y[t]=d.draws[t].clone();continue;}
            int[] latest=y[t-1];
            y[t]=new int[K];
            for(int i=0;i<K;i++){
                int a=index(y[t-3],latest[i]);
                int b=index(y[t-6],latest[(a+1)%K]);
                y[t][i]=latest[b];
            }
            assertTrue(ReplayDatasetR27.legal(y[t]));
        }
        return d.withDraws(y);
    }
    static IdeaFamilyR27.Context setup(EvalContextR27 c,int generation,CreationBudgetR31 paid,Map<String,Object> stats){
        var ic=new IdeaFamilyR27.Context();ic.evaluation=c;ic.generation=generation;
        ic.couplings=new CouplingGrowthR24(c,paid,generation,ic.maxDepth,stats,List.of());
        ic.board=new BoardGrowthR24(c,paid,generation,stats);
        return ic;
    }
    @Test public void learnBothLegsBeforeHoldoutAndBindOneColdExecutable(){
        var d=coupled();int n=d.size();
        int[][] renamed=new int[n][K],changed=d.draws.clone();
        int freeze=SplitR27.of(d,null).trainTo;
        for(int t=0;t<n;t++){
            for(int i=0;i<K;i++)renamed[t][(3*i+1)%K]=(7*d.draws[t][i]+3)%K+1;
            if(t>=freeze)changed[t]=d.draws[0].clone();
        }
        var ids=new HashMap<String,String>();
        for(var data:List.of(d,d.withDraws(changed),d.withDraws(renamed))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                for(IdeaFamilyR27 family:List.of(new IdeaI01FrequencyReversionR27(),new IdeaI02GapCycleR27())){
                    var stats=new LinkedHashMap<String,Object>();
                    var ic=setup(c,0,CouplingGrowthR24Test.budget(),stats);
                    var p=family.propose(new StatsR27.SplitMix(314),ic);
                    assertNotNull(p);assertTrue(contract(p));assertEquals(0,p.position);
                    var other=ic.couplings.additional(family.id());assertNotNull(other);
                    assertNull(ic.couplings.additional(family.id()));
                    ic.couplings.bind(List.of(p,other));ic.board.bind(List.of(p,other));
                    var study=(Map<?,?>)((List<?>)stats.get(CouplingGrowthR24.KEY)).get(0);
                    var trial=(List<?>)stats.get(BoardGrowthR24.KEY);
                    var election=(Map<?,?>)trial.get(1);
                    assertEquals(p.policyHash(),study.get("policy"));assertEquals(p.policyHash(),study.get("first"));
                    var test=(Map<?,?>)study.get(FieldDuelR24.KEY);assertNotNull(test);
                    assertEquals(((Map<?,?>)trial.get(0)).get("policy"),test.get("prior"));
                    assertEquals(election.get("policy"),test.get("proposal"));
                    var early=BoardActionPairR24.Window.read(test.get("early"));
                    var late=BoardActionPairR24.Window.read(test.get("late"));
                    boolean supported=FieldDuelR24.accept(early,late);
                    assertEquals(supported?"JOINT_BOTH_BLOCKS":"KEEP_PRIOR",test.get("state"));
                    var proposed=supported?p:other;
                    assertEquals(proposed.policyHash(),election.get("policy"));
                    assertEquals(0,study.get("target"));assertEquals(1023,study.get("positions"));
                    assertEquals("CROSS_BLOCK_PAIR",study.get("discovery"));
                    assertEquals(List.of(2,-5),study.get("arguments"));
                    assertEquals(study.get("arguments"),election.get("pairedPaths"));
                    assertEquals(3,((List<?>)election.get("laws")).size());
                    assertEquals(supported,study.get("keptPair"));
                    assertEquals((1<<30)|extend(0,2),proposed.ast.ints[0]);
                    assertEquals((1<<30)|extend(0,-5),proposed.ast.ints[1]);
                    var old=ids.putIfAbsent(family.id(),p.fullJson());
                    if(data==d||old==null)assertNull(old);else if(Arrays.deepEquals(changed,data.draws))assertEquals(old,p.fullJson());
                    if(data==d){
                        var next=setup(c,1,CouplingGrowthR24Test.budget(),new HashMap<>());
                        var child=family.mutate(p,new StatsR27.SplitMix(827),next);
                        assertNotNull(child);assertEquals(0,child.position);assertTrue(root(child));
                        assertEquals(List.of(p.policyHash()),child.meta.parents);
                    }
                }
            }
        }
    }
    @Test public void exactCompletePermutationTensorAndOrthogonalProjection(){
        var data=ReplayDatasetR27.synthetic(350,8949,null);
        var left=new FieldAxesR24.Block(4);var right=new FieldAxesR24.Block(4);
        for(int t=12;t<170;t++)(t<74?left:right).add(data,t,data.draws[t]);
        for(int u=0;u<9;u++)for(int v=0;v<9;v++){
            int offset=100*(u*9+v);
            long direct=0,flux=0;
            for(int i=0;i<K;i++){
                int nr=0,nc=0;
                for(int j=0;j<K;j++){
                    int a=offset+i*K+j,b=offset+j*K+i;
                    nr+=left.counts[a];nc+=left.counts[b];
                    direct+=(10L*left.counts[a]-left.n)*(10L*right.counts[a]-right.n);
                    flux+=(long)(left.counts[a]-left.counts[b])*(right.counts[a]-right.counts[b]);
                }
                assertEquals(left.n,nr);assertEquals(left.n,nc);
            }
            assertEquals(direct/(100.*left.n*right.n),left.overlap(right,u,v,false),1e-13);
            assertEquals(flux/(4.*left.n*right.n),left.overlap(right,u,v,true),1e-13);
        }
        var flat=new FieldAxesR24.Block(3);
        for(int n=0;n<25;n++)flat.add(data,100,data.draws[99]);
        assertNull(flat.identify(flat,false));
        assertNull(new FieldAxesR24.Block(4).identify(right,true));
        assertThrows(IllegalArgumentException.class,()->left.add(data,2,data.draws[2]));
    }
    @Test public void graphTrainsWithoutAtomNetAndPartialPublicationCannotMasqueradeAsComplete(){
        var data=ReplayDatasetR27.synthetic(1250,8226,null);var split=SplitR27.of(data,null);
        for(int ready:new int[]{0,1,2}){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,split,null)){
                var surfaces=new HashMap<Long,ModelSurfaceProviderR30.Surface>();
                if(ready>=1)BoardNeuralR24Test.add(surfaces,data,split.trainTo-1);
                if(ready==2)for(int t=1;t<split.trainTo-1;t++)BoardNeuralR24Test.add(surfaces,data,t);
                if(ready!=0)BoardNeuralR24Test.load(f,surfaces);
                var stats=new LinkedHashMap<String,Object>();
                var ic=setup(c,0,CouplingGrowthR24Test.budget(),stats);
                var child=new IdeaI08NeuralRepresentationR27().propose(new StatsR27.SplitMix(9),ic);
                assertNotNull(child);assertTrue(root(child));assertEquals(0,child.position);
                assertEquals(ready==2?1023:0,child.ast.modelPositions);
                assertEquals(ready==2,BoardNeuralR24.member(child.ast));
                assertEquals(ready!=2,BoardContrastR24.member(child.ast));
                var trials=(List<?>)stats.get(BoardGrowthR24.KEY);
                assertEquals(ready==1?2:1,trials.size());
                if(ready==1)assertEquals("NOT_ENOUGH_CONNECTED_EDGES",((Map<?,?>)trials.get(0)).get("state"));
                assertEquals("PROPOSED",((Map<?,?>)trials.get(trials.size()-1)).get("state"));
            }
        }
    }
    private static BoardActionPairR24.Window observed(int hits){
        var w=new BoardActionPairR24.Window();
        for(int i=0;i<100;i++)w.add(true,true,true,i<25?1:0,i>=90-hits&&i<90?1:0);
        return w;
    }
    @Test public void stableGainsMustComeFromPreviouslyIssuedPredictionsInBothBlocks(){
        assertTrue(FieldDuelR24.accept(observed(35),observed(37)));
        assertFalse(FieldDuelR24.accept(observed(35),observed(38)));
        assertFalse(FieldDuelR24.accept(observed(34),observed(35)));
        var dates=observed(33);
        for(int t=0;t<8;t++)dates.add(false,true,false,0,1);
        assertTrue(dates.supports());
        assertFalse(FieldDuelR24.accept(dates,observed(37)));
        var gap=observed(38);gap.unmatched=1;gap.missing=1;
        assertFalse(FieldDuelR24.accept(gap,observed(39)));
        assertFalse(FieldDuelR24.accept(observed(39),observed(25)));
    }
    @Test public void unfundedTrainingAndMissingHistoryNeverSwitchToAFixedTarget(){
        for(int size:new int[]{120,850}){
            var d=ReplayDatasetR27.synthetic(size,5541,null);
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var card=size==120?CouplingGrowthR24Test.budget():new CreationBudgetR31(17,8000,800);
                var ic=setup(c,0,card,new HashMap<>());
                for(IdeaFamilyR27 family:List.of(new IdeaI01FrequencyReversionR27(),new IdeaI02GapCycleR27(),
                        new IdeaI03TransitionChainR27(),new IdeaI04CrossPositionR27(),new IdeaI05PermutationConsistencyR27(),
                        new IdeaI06RegimeSwitchR27(),new IdeaI07FragmentRetrievalR27(),new IdeaI08NeuralRepresentationR27(),
                        new IdeaI09SymbolicFormulaR27(),new IdeaI12LegacyAssetR27()))
                    assertNull(family.id(),family.propose(new StatsR27.SplitMix(31),ic));
                assertEquals(0,card.spentThisGeneration());
            }
        }
    }
}
