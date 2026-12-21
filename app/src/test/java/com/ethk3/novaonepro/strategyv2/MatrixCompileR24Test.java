package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContextR24Test.regime;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.formula;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.op;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public class MatrixCompileR24Test {
    @Test public void compiledGeometryIsAnExecutableAndChangingOnlyItsSpanIsNotCreation(){
        var p=formula(DEEP,10);
        Set<String> mechanisms=new HashSet<>();
        for(int i=0;i<MatrixContextR24.FIELDS;i++){
            var expr=MatrixGrowthR24.fromContext(p,i);
            var ast=op(DEEP,expr);
            assertTrue("field "+i+" "+ast,valid(ast));assertEquals(ast,PolicyAstR27.parse(ast.toString()));
            mechanisms.add(topology(ast,true));
        }
        assertTrue(mechanisms.size()>8);
        assertTrue(mechanisms.size()<MatrixContextR24.FIELDS);
        String a=topology(op(DEEP,MatrixGrowthR24.fromContext(p,1)),true);
        assertEquals(a,topology(op(DEEP,MatrixGrowthR24.fromContext(p,17)),true));
        assertNotEquals(a,topology(op(DEEP,MatrixGrowthR24.fromContext(p,9)),true));
        assertNotEquals(a,topology(op(DEEP,MatrixGrowthR24.fromContext(p,5)),true));
        assertThrows(IllegalArgumentException.class,()->MatrixGrowthR24.fromContext(p,-1));
    }
    @Test public void liftedInteractionAgreesWithIndependentDoubleProjection(){
        var d=regime(460,0,460);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size(),true);
        for(int j=0;j<d.size();j++)path.release(j);
        for(String key:Arrays.asList(ANGLE,ENERGY)){
            var tree=new MatrixExpressionR24(combine(key,leaf(SLOPE,0,9),leaf(SLOPE,10,99)));
            for(int t:new int[]{100,101,102,210,400,166}){
                assertTrue(tree.read(path,t-1,-1));
                double[] a=MatrixProgramR24Test.oracle(d,SLOPE,t-10,t-1);
                double[] b=MatrixProgramR24Test.oracle(d,SLOPE,t-100,t-11);
                double u=0.,v=0.;
                for(int k=0;k<N;k++){u+=a[k]*a[k];v+=b[k]*b[k];}
                double[] z=new double[K],expected=new double[N];
                for(int i=0;i<K;i++){
                    double aa=0.,bb=0.,ab=0.;
                    for(int k=i*K;k<(i+1)*K;k++){
                        aa+=a[k]*a[k]/u;bb+=b[k]*b[k]/v;ab+=a[k]*b[k]/Math.sqrt(u*v);
                    }
                    z[i]=ANGLE.equals(key)?aa*bb==0.?0.:ab/Math.sqrt(aa*bb):aa+bb==0.?0.:(aa-bb)/(aa+bb);
                }
                double squared=0.;
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                    double sum=0.;
                    for(int k=0;k<K;k++)sum+=((i==k?1.:0.)-1./K)*z[k]*((j==k?1.:0.)-1./K);
                    squared+=sum*sum;expected[i*K+j]=sum;
                }
                for(int k=0;k<N;k++)expected[k]*=Math.sqrt(K/squared);
                assertArrayEquals(expected,tree.values[tree.root],1.e-10);
            }
        }
    }
    @Test public void aTrainingLessonGeneratesNewCodeWithoutReusingVictories(){
        var d=regime(3040,0,3040);
        var parent=formula(MEMORY,10);
        var result=new Audit();
        int fit=1600;
        var input=new double[K*fit];
        fill(parent.ast,d,10,d.draws,fit,input,Cut.FULL,-1,result);
        var lesson=MatrixContextR24.lesson(result.windows.recall);
        int field=MatrixContextR24.read(JsonR27.parse(JsonR27.write(lesson)),fit);
        assertEquals(1,field);
        var panel=new MatrixPanelR24(d,0,1500);
        var bank=new MatrixGrowthR24(panel,MEMORY,6,3,Collections.emptySet());
        bank.grow(parent,null,-1,field);
        var first=MotionLineageR24.row(bank.diary.get(0));
        assertEquals("COMPILE_CONTEXT",first.get("edit"));
        var program=op(MEMORY,MatrixGrowthR24.fromContext(parent,field));
        assertEquals(program.toString(),first.get("program"));
        assertNotEquals(parent.ast,program);
        var reset=new Audit();double[] other=new double[K*fit];
        fill(program,d,10,d.draws,fit,other,Cut.FULL,-1,reset);
        for(int j=0;j<100*K;j++)assertTrue(Double.isNaN(other[j]));
        assertFalse(Arrays.equals(input,other));assertTrue(reset.trained>0);
        lesson.put("field",0);
        assertThrows(IllegalArgumentException.class,()->MatrixContextR24.read(lesson,fit));
        lesson.put("field",field);lesson.put("scope","EXPOSED_SELECT");
        assertThrows(IllegalArgumentException.class,()->MatrixContextR24.read(lesson,fit));
    }
    @Test public void selectionTraceSeparatesTimingAndNumbersWithTheSameDenominator(){
        var d=regime(4500,0,4500);var p=formula(MEMORY,10);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            int lo=c.split.selectFrom,hi=c.split.selectTo;
            var tr=MatrixStudyR24.cut(c,p,hi,Cut.FULL,-1,null);
            var alternative=MatrixStudyR24.cut(c,p,hi,Cut.NO_RECALL,-1,null);
            var pair=new CircuitControlsR24.Paid(d,tr,alternative,lo,hi);
            int time=0,scored=0,numbers=0,common=0;
            for(int j=lo;j<hi;j++)if(RankRepairR24.known(d,j,hi)){
                scored++;
                if(tr.skipped[j]||alternative.skipped[j])continue;
                if(tr.act[j]!=alternative.act[j])time++;
                if(tr.act[j]&&alternative.act[j])common++;
                if(RemapStudyR24.reordered(tr,alternative,j))numbers++;
            }
            assertEquals(scored,pair.known);assertEquals(time,pair.retimed);assertEquals(numbers,pair.triples);
            assertTrue(numbers>0&&time>0&&common>0);
            System.out.println("PROBE TIMING SYNTHETIC known="+scored+" changeNumber="+numbers+
                    " changeTiming="+time+" both="+common);
        }
    }
}
