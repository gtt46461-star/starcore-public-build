package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.find;

public final class MatrixProgramR24Test {
    static Node series(String model,int small,int big){
        return op(model,combine(COMMUTATOR,leaf(SLOPE,0,small-1),leaf(BRIDGE,0,big-1)));
    }
    @Test public void grammarRequiresWindowsAndPreservesMathematicalIdentity(){
        for(var group:Arrays.asList(SOURCES,OPS,LAWS))for(String key:group){
            Node n=MatrixProgramR24.sample(key);
            assertTrue(key,valid(n));assertEquals(n,parse(n.toString()));
            assertEquals(Type.PROB,type(n));assertNull(rangeAndCausality(n));
            assertTrue(describe(n).contains("期"));assertEquals(7,sourceClass(n));
            assertTrue(FormulaMechanismR24.hasRelation(n));
            assertTrue(PermutationLearnerR24.present(n));
            assertFalse(valid(n.kids[0]));
        }
        var a=series(ASSIGN,10,100);var b=series(ASSIGN,20,1000);
        for(boolean coarse:new boolean[]{false,true}){
            assertEquals(topology(a,coarse),topology(b,coarse));
            assertNotEquals(topology(a,coarse),topology(series(MEMORY,10,100),coarse));
        }
        for(Node invalid:Arrays.asList(series(DEEP,3,12),series(DEEP,8,8),series(MEMORY,10,10),
                series(DEEP,10,10001),leaf(BALANCE,0,4),a.kids[0],op(DEEP,leaf(FLOW,0,22)),
                op(DEEP,op(PROJECT,leaf(CURRENT,0,1),leaf(CYCLE,0,2))))){
            assertFalse(valid(invalid));assertNotNull(rangeAndCausality(invalid));
            try{type(invalid);fail(invalid.toString());}catch(IllegalArgumentException expected){}
        }
    }
    // Independent calculation by direct scans and dense products.
    static double[] oracle(ReplayDatasetR27 d,String kind,int start,int end){
        double[] out=new double[N];
        int[][] a=new int[K][K],b=new int[K][K];
        for(int t=start+1;t<=end;t++)for(int i=0;i<K;i++){
            int k=find(d.draws[t-1],d.draws[t][i]);
            if(FLOW.equals(kind))out[i*K+k]++;
            if(SLOPE.equals(kind))out[i*K+k]+=2*t-(start+1+end);
            if(t<=start+1)continue;
            int h=find(d.draws[t-2],d.draws[t-1][i]);
            a[i][k]++;b[i][h]++;
            if(TWIST.equals(kind)){
                out[K*i+find(d.draws[t-2],d.draws[t][i])]++;
                out[K*i+find(d.draws[t-1],d.draws[t][h])]--;
            }
            if(BRIDGE.equals(kind))out[K*i+find(d.draws[t-2],d.draws[t][i])]+=end-start-1;
        }
        if(BRIDGE.equals(kind))for(int z=0;z<N;z++)for(int k=0;k<K;k++)
            out[z]-=a[z/K][k]*b[k][z%K];
        return out;
    }
    @Test public void rollingTenHundredThousandMatchesScratchInBothTimeDirections(){
        var d=changes(1231,0,1100,-1,9);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        for(int i=0;i<d.size();i++)path.release(i);
        for(int length:new int[]{10,100,1000})for(String name:ROLLING){
            var window=new MatrixWindowR24(leaf(name,3,length+2));
            double[] raw=new double[N];
            for(int t:new int[]{1011,1012,1013,1018,1157,1157,1199,1005,1204}){
                window.read(path,t,raw);
                assertArrayEquals(name+" "+t,oracle(d,name,t-length-2,t-3),raw,0.);
            }
        }
        var x=new MatrixExpressionR24(series(MEMORY,10,1000).kids[0]);
        assertFalse(x.read(path,998,-1));assertTrue(x.read(path,999,-1));
        double[] p=x.values[x.root].clone();
        path.disclosed[495]=false;assertFalse(x.read(path,999,-1));
        path.disclosed[495]=true;assertTrue(x.read(path,999,-1));
        assertArrayEquals(p,x.values[x.root],0.);
        for(int i=0;i<K;i++){
            double r=0.,c=0.;
            for(int k=0;k<K;k++){r+=p[i*K+k];c+=p[k*K+i];}
            assertEquals(0.,r,1.e-12);assertEquals(0.,c,1.e-12);
        }
        assertEquals(K,MatrixExpressionR24.dot(p,p),1.e-10);
    }
    @Test public void pairedWalkIncludesFirstEdgeAndEvictsItOnlyOnce(){
        var d=changes(8200,0,7640,-1,93);
        var path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
        for(int i=0;i<d.size();i++)path.release(i);
        for(int len:MatrixScalesR24.MARKS){
            var z=new MatrixWindowR24(leaf(TWIST,0,len-1));
            var e=new MatrixWindowR24(leaf(FLOW,0,len-1));
            var p=new MatrixWindowR24(leaf(TWIST,0,len-1));
            double[] tmp=new double[N];
            for(int t:new int[]{len-1,len,len+2,len+2,8131,8144,8114,8115}){
                z.joint(path,t);p.read(path,t,tmp);e.read(path,t,tmp);
                assertArrayEquals(p.front,z.front);assertArrayEquals(p.back,z.back);
                assertArrayEquals(p.direct,z.direct);assertArrayEquals(p.reverse,z.reverse);
                assertArrayEquals(e.count,z.count);assertArrayEquals(e.time,z.time);
            }
            z.read(path,8115,tmp);
            assertArrayEquals(oracle(d,TWIST,8116-len,8115),tmp,0.);
            z.joint(path,8115);assertArrayEquals(e.time,z.time);
            assertThrows(IllegalArgumentException.class,()->e.joint(path,8115));
            var empty=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,d.size());
            assertThrows(IllegalArgumentException.class,()->z.joint(empty,8116));
        }
    }
    static double score(MatrixModelR24.Network model,double[] x,int y){
        double[] p=new double[K];
        model.predict(x,0,p,0);
        return -StrictMath.log(p[y])+new LagSetLossR24().differentiate(p,0,y);
    }
    @Test public void learningReachesBothHiddenLayersAndMatchesNumericalGradient(){
        var model=new MatrixModelR24.Network(1);
        double[] x=new double[N];
        for(int i=0;i<N;i++)x[i]=StrictMath.cos(i*.39)*.2;
        int[] y={0,4,1,2,3,5,6,7,8,9};
        for(int t=0;t<4;t++)model.train(x,0,y);
        model.differentiate(x,0,y[1]);
        for(int i=0;i<model.weights.length;i++){
            double base=model.weights[i],delta=1.e-5;
            model.weights[i]=base+delta;double up=score(model,x,y[1]);
            model.weights[i]=base-delta;double down=score(model,x,y[1]);
            model.weights[i]=base;
            assertEquals("weight "+i,(up-down)/(2.*delta),model.gradient[i],4.e-9);
        }
        var w=model.weights.clone();model.train(x,0,y);
        for(int z:new int[]{0,1000,1100,1200})assertNotEquals(w[z],model.weights[z],0.);
        model.clear();assertEquals(0,model.count);
        assertArrayEquals(new MatrixModelR24.Network(1).weights,model.weights,0.);
    }
    @Test public void exactKernelMatchesAllExemplarsAndAssignmentMarginalsAgree(){
        var model=new MatrixModelR24.Analogue(0);
        double[][] data=new double[39][N];double[] want=new double[K],have=new double[K];
        var rng=new Random(345);
        var assignment=new MatrixModelR24.Assignment(4);
        for(var x:data)for(int j=0;j<N;j++)x[j]=rng.nextDouble()*.5-.25;
        var query=data[38];
        Arrays.fill(want,.5);
        for(int t=0;t<38;t++){
            int[] y=new int[K];for(int k=0;k<K;k++)y[k]=(k+t)%K;
            model.train(data[t],0,y);assignment.train(data[t],0,y);
            for(int i=0;i<K;i++){
                double a=1.,b=1.,s=1.;
                for(int j=0;j<K;j++){
                    double x=data[t][i*K+j],z=query[i*K+j];
                    s+=x*z;a+=x*x;b+=z*z;
                }
                want[y[0]]+=s*s/(a*b*K);
            }
        }
        model.predict(query,0,have,0);
        double sum=0.;for(double x:want)sum+=x;
        for(int j=0;j<K;j++)assertEquals(want[j]/sum,have[j],1.e-13);
        assignment.predict(query,0,have,0);
        assignment.law.infer(assignment.energy,assignment.margin,false);
        for(int j=0;j<K;j++)assertEquals(assignment.margin[4*K+j],have[j],1.e-13);
    }
}
