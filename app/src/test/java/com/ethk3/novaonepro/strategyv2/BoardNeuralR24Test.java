package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardNeuralR24.OP;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

/** Structural controls, never a performance estimate. */
public class BoardNeuralR24Test {
    static final String SOURCE=StatsR27.sha256("neural-test");
    static final PolicyAstR27.Node SEED=PolicyAstR27.leaf(OP,0,0);
    static PolicySpecR27 issue(PolicyAstR27.Node n){
        return policy(n,IdeaFamilyR27.meta("I08","GENERATE",0,17,"fixture"));
    }
    static Surface surface(ReplayDatasetR27 d,int t,int i,String id,int prefer,String history){
        double[] p=new double[K];
        for(int k=0;k<K;k++)p[k]=k==prefer?.55:.05;
        return archived(id,history,p,d.ordinals[t],d.ordinals[0],10000,d.ordinals[t-1],19000,i+1,20000,20000,30000);
    }
    static void add(Map<Long,Surface> out,ReplayDatasetR27 d,int t){
        String past=historyHash(d,t);
        for(int i=0;i<K;i++)out.put(key(t,i+1),surface(d,t,i,SOURCE,
                (i+i*t+t+t/7)%K,past));
    }
    static void load(FeatureCacheR27 f,Map<Long,Surface> rows){
        f.bindModelSurfaces(source(rows,Map.of()));
    }
    @Test public void boundedHistoryEncodingReproducesArchivedV1IncludingOddIdentifiers(){
        var d=ReplayDatasetR27.synthetic(1024,33094,null);
        d.issues[516]="特殊号·\ud83e\udded";
        d.issues[517]="6".repeat(790);
        for(int end:new int[]{0,1,12,479,480,482,517,518,985,1024}){
            for(int width:new int[]{0,7,479,480}){
                int first=Math.max(0,end-width);
                var old=new StringBuilder("R30_MODEL_HISTORY_480_V1");
                for(int i=first;i<end;i++){
                    old.append('|').append(d.issues[i]).append(':').append(d.ordinals[i]);
                    for(int n:d.draws[i])old.append(':').append(n);
                }
                assertEquals(StatsR27.sha256(old.toString()),historyHash(d,first,end));
            }
        }
        assertThrows(IllegalArgumentException.class,()->historyHash(d,0,481));
        assertThrows(IllegalArgumentException.class,()->historyHash(d,5,4));
    }
    @Test public void aCompleteNetworkIsOneDrawAndCannotBeMixedWithAnotherPublication(){
        var d=ReplayDatasetR27.synthetic(64,2025,null);int t=d.size()-1;
        try(var f=new FeatureCacheR27(d)){
            Map<Long,Surface> rows=new HashMap<>();
            var model=new FrozenModelRef(new AtomNetR27(12,7).encode(),d.ordinals[t]-1,10000);
            for(int i=1;i<=K;i++){
                var input=AtomNetR27.positionedInput(new double[]{.2,.8},i);
                rows.put(key(t,i),predict(new Pit(d.ordinals[t],d.ordinals[t-1],i,historyHash(d,t),
                        input,19000,20000+i,20000+i,30000),model));
            }
            var p=issue(SEED);assertEquals(0,p.position);assertEquals(1023,p.ast.modelPositions);
            assertEquals(BoardNeuralR24.ABI,p.inputs().get("jointAtomNet"));load(f,rows);
            var first=new Frame[1];
            var values=ReplayEvaluatorR27.predictNext(p,f,1.,null,null,first);
            assertNotNull(first[0]);BoardOrderR24Test.normalized(first[0].values);
            int at=(int)values[14];assertEquals(first[0].selected,at);
            assertTrue(at>=1&&at<=K);
            for(int i=0;i<K;i++)assertEquals(first[0].values[(at-1)*K+i],values[i],1.e-10);
            int other=at==10?1:10;
            var id=key(t,other);
            var original=rows.remove(id);load(f,rows);
            assertTrue(Double.isNaN(ReplayEvaluatorR27.predictNext(p,f,1.)[0]));
            rows.put(id,surface(d,t,other-1,SOURCE,2,historyHash(d,t)));load(f,rows);
            assertTrue(Double.isNaN(ReplayEvaluatorR27.predictNext(p,f,1.)[0]));
            rows.put(id,original);load(f,rows);
            var second=new Frame[1];
            assertArrayEquals(values,ReplayEvaluatorR27.predictNext(p,f,1.,null,null,second),0.);
            assertArrayEquals(first[0].values,second[0].values,0.);
        }
    }
    @Test public void alternateTenthRowChangesFirstRowAndGapsDoNotTeachTheHead(){
        var d=ReplayDatasetR27.synthetic(96,2026,null);
        Map<Long,Surface> all=new HashMap<>();
        for(int t=30;t<d.size();t++)if(t!=43)add(all,d,t);
        var alt=new HashMap<>(all);int ti=30;
        alt.put(key(ti,10),surface(d,ti,9,SOURCE,0,historyHash(d,ti)));
        try(var a=new FeatureCacheR27(d);var b=new FeatureCacheR27(d)){
            load(a,all);load(b,alt);
            var first=new Stream(SEED,d,a);var second=new Stream(SEED,d,b);
            int observed=0;
            for(int t=0;t<d.size();t++){
                var one=first.advance(d.draws,t,true);
                var two=second.advance(d.draws,t,true);
                assertEquals(one==null,two==null);
                if(t<30||t==43){assertNull(one);assertEquals(-1,first.chosen);continue;}
                assertNotNull(one);
                if(t==ti){
                    assertTrue(Math.abs(first.p[0]-second.p[0])>1.e-8);
                    assertEquals(0,((BoardNeuralR24)first.alignment).updates);
                }
                BoardOrderR24Test.normalized(first.p);
                observed++;
            }
            var learned=(BoardNeuralR24)first.alignment;
            assertEquals(observed-1,learned.updates);assertTrue(learned.learned>4);
            assertEquals(13,learned.weights.length);
            assertTrue(first.current());load(a,alt);assertFalse(first.current());
        }
    }
    @Test public void trainOnlyEvenWhenSelectHasALaterNeuralPublication(){
        var d=ReplayDatasetR27.synthetic(1360,2027,null);var split=SplitR27.of(d,null);
        var rows=new HashMap<Long,Surface>();
        add(rows,d,split.selectTo-1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null)){
            load(f,rows);var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            assertFalse(BoardNeuralR24.available(ctx));
            add(rows,d,split.trainTo-5);load(f,rows);
            assertTrue("A missing tail row must not hide a coherent training cohort",BoardNeuralR24.available(ctx));
            for(int t=1;t<d.size();t++)add(rows,d,t);
            load(f,rows);assertTrue(BoardNeuralR24.available(ctx));
            var rng=new StatsR27.SplitMix(32);var stats=new LinkedHashMap<String,Object>();
            var budget=CouplingGrowthR24Test.budget();
            var g=new BoardGrowthR24(c,budget,0,stats);
            var p=g.create(rng,null,null,OP);assertNotNull(p);
            assertEquals("I08",p.meta.idea);assertTrue(contract(p));assertEquals(1023,p.ast.modelPositions);
            assertTrue(FormulaDescriptionR24.windows(p.ast).contains("十行模型概率"));
            var tr=c.selectTrace(p,1.);
            Set<Integer> sites=new HashSet<>();int submitted=0;
            for(int i=split.selectFrom;i<split.selectTo;i++)if(!tr.skipped[i]){
                int site=tr.at(i);assertTrue(site>=1&&site<=10);sites.add(site);
                int actual=d.draws[i][site-1]-1;boolean hit=false;
                for(int j=0;j<3;j++)hit|=tr.k3[3*i+j]==actual;
                assertEquals(hit?1:0,tr.hit[i]);submitted++;
            }
            assertTrue(submitted>100);assertTrue(sites.size()>1);
            var child=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<String,Object>())
                    .create(rng,p,null);
            assertNotNull(child);assertNotEquals(p.policyHash(),child.policyHash());
            assertEquals(1023,child.ast.modelPositions);
            // No labels or model publications in SELECT can choose the path.
            rows.keySet().removeIf(id->id>=10L*split.trainTo);
            load(f,rows);
            var again=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<String,Object>())
                    .create(new StatsR27.SplitMix(32),null,null,OP);
            assertNotNull(again);assertEquals(p.fullJson(),again.fullJson());
        }
    }
    @Test public void customReadoutAndCrossMechanismFusionMustRetainAllTenModelDependencies(){
        var d=ReplayDatasetR27.synthetic(180,2028,null);
        var rows=new HashMap<Long,Surface>();for(int t=1;t<d.size();t++)add(rows,d,t);
        int gene=BoardPreferenceR24.code(BoardNeuralR24.CODE,2,7,1)|BoardRoutingR24.MARK;
        var readout=PolicyAstR27.leaf(BoardPreferenceR24.OP,0,0,gene);
        var full=BoardBlendR24.contest(readout,PolicyAstR27.leaf(TRANSPORT,0,0));
        assertTrue(valid(full));
        assertFalse(BoardPreferenceR24.registered(OPS.length));
        assertThrows(IllegalArgumentException.class,()->BoardPreferenceR24.code(BoardNeuralR24.CODE+1,2,7,1));
        try(var f=new FeatureCacheR27(d)){
            for(var n:List.of(SEED,readout,full)){
                var v=PolicyAstR27.parse(n.toString());assertTrue(valid(v));
                assertEquals(1023,v.modelPositions);assertTrue(BoardNeuralR24.member(v));
                load(f,rows);var out=new double[K*d.size()];
                var scores=BoardFieldR24.evaluate(n,f,0,d.draws,d.size(),out,false,false);
                assertTrue(scores.scored>10);
                load(f,Map.of());
                var empty=BoardFieldR24.evaluate(n,f,0,d.draws,d.size(),out,false,false);
                assertEquals(0,empty.scored);for(double x:out)assertTrue(Double.isNaN(x));
                assertNull(empty.last);
            }
        }
    }
}
