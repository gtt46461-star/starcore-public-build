package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import java.lang.reflect.*;
import static org.junit.Assert.*;

@SuppressWarnings("unchecked")
public class OperatorBudgetR24Test {
    static final String SPLIT="H_SELECT";
    static final String RUN="pinned-run";
    static final double[] ORIGINAL=MutationOpsR27.defaultWeights();
    static final String DATA="dataset";
    static ResearchContextR30R1 evidence(boolean matrix,long support) throws Exception{
        return evidence(matrix,support,DATA);
    }
    static ResearchContextR30R1 evidence(boolean matrix,long support,String dataset) throws Exception{
        Constructor<ResearchContextR30R1> c=ResearchContextR30R1.class.getDeclaredConstructor(String.class,long.class);
        c.setAccessible(true);
        ResearchContextR30R1 ctx=c.newInstance(dataset,1);
        Map<String,Object> row=new LinkedHashMap<>(),frame=new LinkedHashMap<>();
        row.put("parentHash",StatsR27.sha256("p"));
        row.put("childHash",StatsR27.sha256("c"));
        row.put("parentsR24",Collections.singletonList(row.get("parentHash")));
        row.put("nodeCost",5L);row.put("family","f");
        row.put("lower",.01);row.put("upper",.02);row.put("n",support);row.put("value",.015);
        row.put("operator","M_LEAF");
        String key=matrix?"MATRIX:EVOLUTION_CREDIT":"R10";
        if(matrix)frame.put("details",Collections.singletonMap("pairedChildren",Collections.singletonList(row)));
        else frame.put("points",Collections.singletonList(row));
        Field f=ResearchContextR30R1.class.getDeclaredField("frames");f.setAccessible(true);
        ((Map)f.get(ctx)).put(key,frame);
        f=ResearchContextR30R1.class.getDeclaredField("runs");f.setAccessible(true);
        ((Map)f.get(ctx)).put(key,RUN);
        return ctx;
    }
    static CreationBudgetR31 costs(){return new CreationBudgetR31(121,3000000,50000);}
    static OperatorBudgetR24 build(ResearchContextR30R1 ctx,CreationBudgetR31 local,double[] prior,int noop){
        return new OperatorBudgetR24(2,DATA,SPLIT,local,ctx,prior,
                OperatorBudgetR24.request(1,DATA,SPLIT,100,noop),false);
    }
    static double share(double[] v){return v[0]+v[1];}
    static void check(OperatorBudgetR24 b){
        double sum=0;
        for(double v:b.probabilities){
            assertTrue(Double.isFinite(v)&&v>=.25/11);
            sum+=v;
        }
        assertEquals(1,sum,1e-12);
    }
    @Test public void boundaryAndOneUniformMixture()throws Exception{
        CreationBudgetR31 local=costs();
        for(boolean matrix:new boolean[]{false,true}){
            ResearchContextR30R1 context=evidence(matrix,256);
            OperatorBudgetR24 normal=build(context,local,ORIGINAL,30);
            double[] p=normal.probabilities;
            assertArrayEquals(context.weights(ORIGINAL),p,1e-14);
            assertEquals(.235328,share(p),.00000051);
            for(double[] prior:new double[][]{ORIGINAL,p}){
                OperatorBudgetR24 changed=build(context,local,prior,31);
                check(normal);check(changed);
                assertTrue(share(changed.probabilities)<share(p));
                assertArrayEquals(p,(double[])changed.record.get("control"),0);
                assertArrayEquals(changed.probabilities,build(context,local,changed.probabilities,31).probabilities,0);
                assertArrayEquals(p,build(context,local,changed.probabilities,30).probabilities,0);
                assertEquals(2*.25/11+.75*(1.75/(Arrays.stream(ORIGINAL).sum()+.375-.75)),
                        share(changed.probabilities),1e-14);
                StatsR27.SplitMix randomA=new StatsR27.SplitMix(427);
                StatsR27.SplitMix randomB=new StatsR27.SplitMix(427);
                int n=0,m=0;
                for(int i=0;i<10000;i++){
                    String a=normal.pick(randomA),b=changed.pick(randomB);
                    if(a.equals("M_CONST")||a.equals("M_WINDOW"))n++;
                    if(b.equals("M_CONST")||b.equals("M_WINDOW"))m++;
                }
                assertEquals(randomA.state,randomB.state);
                assertTrue(m<n);
                System.out.println("R24_G02 matrix="+matrix+" before="+share(p)+" after="+
                        share(changed.probabilities)+" sameSeed10000="+n+"/"+m+" development-only");
            }
        }
    }

    @Test public void localCostMissingInputAndTamperedStaleRequest()throws Exception{
        double[] fixed=build(null,costs(),ORIGINAL,0).probabilities;
        double sum=Arrays.stream(ORIGINAL).sum();
        for(int i=0;i<fixed.length;i++)assertEquals(ORIGINAL[i]/sum,fixed[i],1e-15);
        check(build(null,costs(),ORIGINAL,0));
        check(build(null,costs(),ORIGINAL,31));
        assertTrue(share(build(null,costs(),ORIGINAL,31).probabilities)<share(fixed));
        for(int seed=0;seed<256;seed++){
            StatsR27.SplitMix a=new StatsR27.SplitMix(seed),b=new StatsR27.SplitMix(seed);
            for(int j=0;j<128;j++)assertEquals(MutationOpsR27.pick(ORIGINAL,a),MutationOpsR27.pick(fixed,b));
            assertEquals(a.state,b.state);
        }
        CreationBudgetR31 local=costs();
        for(int i=0;i<3;i++)assertTrue(local.creditOperator("M_CONST","p","c"+i,"w",.012,.044));
        double[] raw=ORIGINAL.clone();
        raw[0]*=.68;
        for(boolean matrix:new boolean[]{false,true}){
            ResearchContextR30R1 missing=evidence(matrix,199);
            assertArrayEquals(fixed,build(missing,costs(),build(evidence(matrix,256),local,ORIGINAL,31).probabilities,30).probabilities,0);
            OperatorBudgetR24 adjusted=build(missing,local,ORIGINAL,30);
            check(adjusted);
            assertNull(adjusted.record.get("sourceRun"));
            assertEquals(.25/11+.75*raw[0]/Arrays.stream(raw).sum(),adjusted.probabilities[0],1e-14);
            assertTrue(share(build(missing,local,ORIGINAL,31).probabilities)<share(adjusted.probabilities));
            ResearchContextR30R1 valid=evidence(matrix,256);
            OperatorBudgetR24 both=build(valid,local,ORIGINAL,31);
            check(both);
            assertEquals(.25/11+.75*raw[0]*.7/(Arrays.stream(raw).sum()+.375-.3*(raw[0]+raw[1])),
                    both.probabilities[0],1e-14);
        }
        Map<String,Object> req=OperatorBudgetR24.request(1,DATA,SPLIT,100,31);
        assertTrue(OperatorBudgetR24.applies(req,2,DATA,SPLIT));
        assertFalse(OperatorBudgetR24.applies(req,3,DATA,SPLIT));
        assertFalse(OperatorBudgetR24.applies(req,2,DATA,"future"));
        assertFalse(OperatorBudgetR24.applies(req,2,"another",SPLIT));
        req.put("inputHash",StatsR27.sha256("bad"));
        assertFalse(OperatorBudgetR24.applies(req,2,DATA,SPLIT));
        assertNull(OperatorBudgetR24.request(1,DATA,SPLIT,100,101));
    }

    @Test public void exactCountsAreReadBackAndZeroIsNotAnObservation()throws Exception{
        OperatorBudgetR24 b=build(evidence(true,256),costs(),ORIGINAL,31);
        Map<String,Object> stats=new LinkedHashMap<>();
        b.publish(stats);
        String actual=JsonR27.write(b.probabilities);
        assertFalse(OperatorBudgetR24.readback(stats,RUN,2,actual));
        String chosen=b.pick(new StatsR27.SplitMix(11));
        b.proposal(chosen,0,null);b.publish(stats);
        assertTrue(OperatorBudgetR24.readback(stats,RUN,2,actual));
        assertFalse(OperatorBudgetR24.readback(stats,RUN,1,actual));
        assertFalse(OperatorBudgetR24.readback(stats,RUN,2,JsonR27.write(ORIGINAL)));
        assertFalse(OperatorBudgetR24.readback(stats,"foreign",2,actual));
        b.calls.put(chosen,2L);
        assertFalse(OperatorBudgetR24.readback(stats,RUN,2,actual));
    }

    @Test public void restartOldScaleAndAttributionAtTheRealBirthGate()throws Exception{
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1400,956,null).planted(.95,482);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=24;cfg.minPerFamily=0;cfg.mutationShare=1;
        cfg.expertShare=cfg.crossoverShare=cfg.fusionShare=0;cfg.nullControl=false;
        R27BirthGateTest.Recorder sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.generation=1;
            EvolutionLoopR27.Member source=new EvolutionLoopR27.Member();
            source.spec=new PolicySpecR27(PolicyAstR27.op("add",PolicyAstR27.leaf("cross",2,1),PolicyAstR27.leaf("repeat")),
                    1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,IdeaFamilyR27.meta("I04","PROBE",1,1,"G02"));
            source.tau=1;source.island="G02_TEST_PARENT";
            loop.population.add(source);
            loop.step();
            Field g=EvolutionLoopR27.class.getDeclaredField("genStats");g.setAccessible(true);
            Map<String,Object> stats=(Map<String,Object>)g.get(loop);
            stats.put("births",100L);stats.put("noOp",30L);
            loop.diagnose();
            assertFalse(((Map)JsonR27.parse(loop.snapshot())).containsKey("nextMutationRequestR24"));
            stats.put("noOp",31L);
            long state=loop.rng.state;
            loop.diagnose();String request=loop.snapshot();loop.diagnose();
            assertEquals(request,loop.snapshot());
            assertEquals(state,loop.rng.state);assertArrayEquals(ORIGINAL,loop.opWeights,0);
            loop.generation=2;loop.step=1;loop.step();
            for(double[] prior:new double[][]{ORIGINAL,build(evidence(false,256),costs(),ORIGINAL,30).probabilities}){
                loop.opWeights=prior.clone();
                String old=loop.snapshot();
                assertFalse(((Map)JsonR27.parse(old)).containsKey("operatorScaleR24"));
                String audit=null;
                for(int i=0;i<2;i++){
                    try(EvolutionLoopR27 retry=EvolutionLoopR27.restore(old,cfg,cache,sink,()->0L)){
                        assertArrayEquals(prior,retry.opWeights,0);assertEquals(state,retry.rng.state);
                        retry.researchContext=evidence(false,256,d.datasetHash);
                        retry.step();
                        Map birth=(Map)JsonR27.parse(retry.snapshot());
                        assertEquals(OperatorBudgetR24.VERSION,birth.get("operatorScaleR24"));
                        Map birthStats=(Map)birth.get("genStats");
                        assertTrue(OperatorBudgetR24.readback(birthStats,RUN,2,JsonR27.write(birth.get("opWeights"))));
                        assertEquals(true,((Map)birthStats.get(OperatorBudgetR24.KEY)).get("responseApplied"));
                        try(EvolutionLoopR27 gate=EvolutionLoopR27.restore(retry.snapshot(),cfg,cache,sink,()->0L)){
                            assertEquals(retry.rng.state,gate.rng.state);
                            gate.step();
                            Map gs=(Map)((Map)JsonR27.parse(gate.snapshot())).get("genStats");
                            Map report=(Map)gs.get(OperatorBudgetR24.KEY);
                            String json=JsonR27.write(report);
                            if(audit!=null)assertEquals(audit,json);
                            audit=json;
                            int accepted=0;List rows=(List)report.get("trials");
                            for(Object trial:rows){
                                Map t=(Map)trial;
                                assertNotEquals("AWAIT_GATE",t.get("result"));
                                if("BORN".equals(t.get("result"))){
                                    accepted++;assertNotNull(t.get("childHash"));
                                }
                            }
                            assertEquals(accepted,((Map<String,Long>)report.get("admitted")).values().stream().mapToLong(Long::longValue).sum());
                            assertTrue(accepted>0&&accepted<rows.size());
                            System.out.println("R24_G02 originalGate draws="+rows.size()+" admitted="+accepted+" stats="+gs.get("operatorCallsR24"));
                        }
                    }
                }
            }
        }
    }
}
