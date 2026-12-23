package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardTriplesR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;

public final class BoardTriplesR24Test {
    @Test public void allFortyFiveLowerOrderDirectionsVanish(){
        double[] input=new double[10],x=new double[CELL],s=new double[10];
        for(int i=0;i<10;i++)input[i]=(i+1)/55.;
        fit(input,0,1,100,x,s);
        double[][] pairs=new double[10][10];
        double power=0.,orthogonality=0.;int count=0;
        for(int i=0;i<10;i++)for(int j=i+1;j<10;j++)for(int k=j+1;k<10;k++){
            double v=residual(x,i,j,k);
            pairs[i][j]+=v;pairs[j][k]+=v;pairs[i][k]+=v;power+=v*v;
            // Orthogonality to every sum of arbitrary pair, singleton,
            // and constant offsets is the projection's normal equation.
            orthogonality+=v*(x[11*i]*x[11*j]*x[11*k]-v);
            count++;
        }
        assertEquals(120,count);assertTrue(power>1.e-6);
        assertEquals(0.,orthogonality,1.e-12);
        for(double[] row:pairs)assertArrayEquals(new double[10],row,1.e-12);
        Arrays.fill(input,.1);input[0]=.16;input[9]=.04;
        fit(input,0,1,10,x,s);
        // A change restricted to two symbols contributes no triple.
        for(int i=0;i<10;i++)for(int j=i+1;j<10;j++)for(int k=j+1;k<10;k++)
            assertEquals(0.,residual(x,i,j,k),1.e-15);
    }
    @Test public void rowsAndColumnsHaveIndependentHorizonsAndAllMembersReceiveCredit(){
        var g=new BoardGeometryR24();var other=new BoardGeometryR24();
        Random random=new Random(194714L);
        for(int z=0;z<4*CELL;z++)g.table[z]=.05+.1*random.nextDouble();
        for(int h=0;h<4;h++)for(int i=0;i<10;i++)for(int j=0;j<10;j++)
            other.table[CELL*h+j*10+i]=g.table[CELL*h+i*10+j];
        var signatures=new HashSet<Integer>();
        for(int h=0;h<4;h++){
            shared(g,h);shared(other,h^1);
            assertTrue(signatures.add(Arrays.hashCode(g.out)));
            for(int i=0;i<10;i++)for(int j=0;j<10;j++)
                assertEquals(g.out[i*10+j],other.out[j*10+i],1.e-14);
        }
        shared(g,0);double[] baseline=g.out.clone();
        Arrays.fill(g.table,2*CELL,4*CELL,.1);
        shared(g,0);assertArrayEquals(baseline,g.out,0.);
        shared(g,2);assertArrayEquals(new double[CELL],g.out,0.);
        shared(g,3);assertArrayEquals(new double[CELL],g.out,0.);
    }

    @Test public void coldParentsDeferAndTheDiscoveryReaderShowsMeasuredTraining(){
        var d=BoardFieldR24Test.moving(1210,660,6,3,9);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var rng=new StatsR27.SplitMix(1412);
            for(var parent:List.of(new IdeaI10FailureRepairR27(),new IdeaI11ComplementaryEnsembleR27(),new IdeaI13SelectorOnlyR27()))
                assertNull(parent.propose(rng,ctx));
            assertTrue(g.issued.isEmpty());
            var origin=new SetIntersectionPolicyR30();
            var p=origin.propose(rng,ctx);assertNotNull(p);
            assertEquals(0,p.position);assertEquals("I14",p.meta.idea);
            assertEquals(OP,BoardPreferenceR24.base(p.ast));assertTrue(p.meta.reason.contains(IDEA));
            assertFalse(SetIntersectionPolicyR30.exact(p));
            assertTrue(BoardProgramR24.contract(p));
            var old=origin.propose(rng,new IdeaFamilyR27.Context());
            assertTrue(SetIntersectionPolicyR30.exact(old));
            assertTrue(old.position>=1&&old.position<=10);
            assertNull(origin.mutate(old,rng,ctx));
            var selected=new ArrayList<SuccessiveHalvingR27.Candidate>();
            var q=new StructureGeneratorRegistryR30.NeighborTransition().propose(rng,ctx);
            for(var s:List.of(p,q)){
                assertTrue(((Number)g.issued.get(s.ast).get("assignmentFit")).intValue()>0);
                selected.add(new SuccessiveHalvingR27.Candidate(s,c.selectTrace(s,1.),1.));
            }
            g.bind(List.of(p,q));
            var result=SuccessiveHalvingR27.run(selected,c.split,d);
            BoardProcessNoteR24.record(stats,0,d.datasetHash,result);
            stats.put("generation",0L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String info=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(stats));
            assertTrue(info,info.contains(NAME)&&info.contains(BoardGeometryR24.title(BoardGeometryR24.REGRET)));
            assertTrue(info,info.contains("训练反馈 ")&&info.contains("十位研究暂缓"));
            for(String why:List.of("可修复","两个不同来源","可评估出手时机"))assertTrue(info,info.contains(why));
            ctx.generation=1;ctx.archive=List.of(p,q);
            ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            var fused=new IdeaI11ComplementaryEnsembleR27().propose(rng,ctx);
            assertNotNull(fused);assertEquals(0,fused.position);assertEquals(2,fused.meta.parents.size());
            assertEquals(Set.of(p.policyHash(),q.policyHash()),new HashSet<>(fused.meta.parents));
            var mutated=origin.mutate(p,rng,ctx);assertNotNull(mutated);assertEquals(0,mutated.position);
            assertEquals(List.of(p.policyHash()),mutated.meta.parents);
            assertTrue(BoardProgramR24.contract(mutated));
        }
    }
}
