package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankTableR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Operational controls, unrelated to a real or future win-rate sample. */
public final class RankTableR24Test {
    static final class Planted {
        final ReplayDatasetR27 data;
        final double[] x,y;
        final int[][] labels;
        Planted(int rows,boolean change){
            data=ReplayDatasetR27.synthetic(rows,247,null);
            x=new double[rows*10];y=x.clone();labels=new int[rows][];
            Random r=new Random(199);
            var positions=new ArrayList<Integer>();
            for(int j=0;j<10;j++)positions.add(j);
            for(int t=0;t<rows;t++){
                Collections.shuffle(positions,r);
                int[] group=new int[10];
                // Every marginal has five high values. Only agreement (or,
                // following a switch, disagreement) predicts the target.
                for(int j=0;j<5;j++)group[positions.get(j)]=1;
                for(int j=0;j<10;j++)x[t*10+j]=group[j];
                int[] good=new int[10];int n;
                do{
                    n=0;Collections.shuffle(positions,r);
                    for(int j=0;j<10;j++){
                        int k=positions.get(j);y[t*10+k]=j<5?1:0;
                        boolean same=x[t*10+k]==y[t*10+k];
                        if(same!= (change&&(t/360)%2==1))good[n++]=k;
                    }
                }while(n<4||n>6);
                int truth=good[r.nextInt(n)]+1;
                int[] v=labels[t]=data.draws[t].clone();
                for(int j=0;j<10;j++)if(v[j]==truth){v[j]=v[0];v[0]=truth;break;}
            }
        }
    }
    private static double[] series(ReplayDatasetR27 data,double[] a,double[] b,int[][] labels,
                                   int to,Cut cut,Audit audit){
        double[] v=new double[10*data.size()];
        try(var left=ScopedScoresR31.legacy(a);var right=ScopedScoresR31.legacy(b)){
            fill(data,1,left,right,labels,to,v,cut,audit);
        }
        return v;
    }
    private double error(Planted sample,Cut cut,Audit audit){
        int n=sample.data.size();
        double[] prob=series(sample.data,sample.x,sample.y,sample.labels,n,cut,audit);
        double total=0;
        for(int i=0;i<n;i++){
            double sum=0;
            for(int j=0;j<10;j++)sum+=prob[i*10+j];
            assertEquals(1,sum,1e-12);
            total-=StrictMath.log(prob[i*10+sample.labels[i][0]-1]);
        }
        return total;
    }
    @Test public void interactionIdentifiedOnlyWhenJointOutcomesAreEnabled(){
        for(boolean changing:new boolean[]{false,true}){
            var fixture=new Planted(4000,changing);var audit=new Audit();
            double loss=error(fixture,Cut.FULL,audit),untrained=error(fixture,Cut.FROZEN,null);
            double additive=error(fixture,Cut.MARGINALS,null),fixed=error(fixture,Cut.NO_ADAPTATION,null);
            assertEquals(4000*StrictMath.log(10),untrained,1e-7);
            assertTrue(loss+700<additive);assertTrue(loss+700<untrained);
            assertTrue("adaptive choice "+loss+" vs "+fixed,loss+5<fixed);
            assertEquals(3999,audit.settled);assertEquals(1,audit.pending);
            assertTrue(audit.movement>0);
        }
    }
    @Test public void permutationOfNamesTiesAndSwappedInputsDoNotChangeMeaning(){
        var x=new Planted(500,false);
        double[] v=series(x.data,x.x,x.y,x.labels,500,Cut.FULL,null);
        assertArrayEquals(v,series(x.data,x.y,x.x,x.labels,500,Cut.FULL,null),0);
        int[][] shifted=new int[500][10];
        double[] a=x.x.clone(),b=x.y.clone();
        for(int t=0;t<500;t++)for(int i=0;i<10;i++){
            int j=(i+3)%10;
            a[10*t+j]=x.x[10*t+i];b[10*t+j]=x.y[10*t+i];
            shifted[t][i]=1+(x.labels[t][i]+2)%10;
        }
        var y=series(x.data,a,b,shifted,500,Cut.FULL,null);
        for(int i=0;i<500;i++)for(int k=0;k<10;k++)assertEquals(v[i*10+k],y[i*10+(k+3)%10],1e-13);
        double[] tied=new double[5000];
        var z=series(x.data,tied,tied,x.labels,500,Cut.FULL,null);
        for(double p:z)assertEquals(.1,p,1e-14);
    }
    @Test public void noLabelReadUntilItsRecordedTimeNoUpdatesTwiceAndNoStateAcrossGaps(){
        var d=CausalRowsR24Test.dataset(400,250,115,401);
        var x=new Planted(400,false);
        int[][] hidden=x.labels.clone();hidden[115]=null;hidden[116]=null;
        var expected=series(d,x.x,x.y,x.labels,400,Cut.FULL,null);
        var prefix=series(d,x.x,x.y,hidden,117,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(expected,1170),Arrays.copyOf(prefix,1170),0);
        for(int i=1170;i<prefix.length;i++)assertTrue(Double.isNaN(prefix[i]));
        int[][] changed=x.labels.clone();
        for(int t=0;t<250;t++)changed[t]=d.draws[t];
        var audit=new Audit();
        var second=series(d,x.x,x.y,changed,400,Cut.FULL,audit);
        assertArrayEquals(Arrays.copyOfRange(expected,2500,4000),Arrays.copyOfRange(second,2500,4000),0);
        assertEquals(1,audit.cleared);assertEquals(1,audit.delayed);
        assertEquals(1,audit.discarded);
        assertEquals(audit.scored,audit.settled+audit.discarded+audit.pending);
        x.x[400]=Double.NaN;
        var withGap=series(d,x.x,x.y,changed,400,Cut.FULL,new Audit());
        for(int j=0;j<10;j++)assertTrue(Double.isNaN(withGap[400+j]));
    }
    @Test public void missingLabelsExpireWithoutSyntheticTrainingOrBackfill(){
        var d=CausalRowsR24Test.dataset(270,-1,100,300);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        int[][] hidden=d.draws.clone();
        for(int t=0;t<d.size();t++){
            if(t<140)hidden[t]=null;
            rows.add(new ReplayDatasetR27.Row(d.issues[t],d.ordinals[t],d.draws[t],d.openTimeR31[t],
                    t<140?d.openTimeR31[t]+65*60000:d.knownAtR31[t],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var delayed=ReplayDatasetR27.of(rows);
        var p=new Planted(d.size(),true);var audit=new Audit();
        var v=series(delayed,p.x,p.y,hidden,d.size(),Cut.FULL,audit);
        assertEquals(140,audit.discarded);assertEquals(129,audit.settled);assertEquals(1,audit.pending);
        for(int j=0;j<1410;j++)assertEquals(.1,v[j],1e-14);
    }
    @Test public void actualAstExecutesOnTheBoundLabelsAndCanonicalizesTheMirror(){
        var data=ReplayDatasetR27.synthetic(1800,87,null);
        var p=PermutationSearchR24.frequency(2);
        Node a=leaf("trans1"),b=leaf("crosscond",5);
        var q=p.withAst(op(OP,a,b),p.meta);
        var mirror=p.withAst(op(OP,b,a),p.meta);
        assertTrue(BirthGateR27.candidateContract(q).ok);
        assertEquals(q.policyHash(),PolicySpecR27.parse(q.fullJson()).policyHash());
        assertEquals(FormulaIdentityR341.programR24(q),FormulaIdentityR341.programR24(mirror));
        assertEquals(new FormulaMechanismR24(q).strategy,new FormulaMechanismR24(mirror).strategy);
        assertNotEquals(new FormulaMechanismR24(q).idea,new FormulaMechanismR24(q.withAst(a,q.meta)).idea);
        assertTrue(FormulaMechanismR24.hasRelation(q.ast));
        assertFalse(new FormulaMechanismR24(p.withAst(op(OP,leaf("bigsmall",2,32),leaf("oddeven",2,32)),p.meta)).substantive);
        assertFalse(BirthGateR27.candidateContract(p.withAst(op(OP,a,constant(1)),p.meta)).ok);
        try(var f=new FeatureCacheR27(data)){
            var real=ReplayEvaluatorR27.run(q,f,data.draws,1,0,data.size());
            var reverse=ReplayEvaluatorR27.run(mirror,f,data.draws,1,0,data.size());
            assertArrayEquals(real.k3,reverse.k3);assertArrayEquals(real.act,reverse.act);
            int[][] labels=data.draws.clone();
            for(int t=600;t<labels.length;t++)labels[t]=data.draws[0];
            var alt=ReplayEvaluatorR27.run(q,new double[0],data,labels,1,0,1800);
            assertArrayEquals(Arrays.copyOf(real.k3,1803),Arrays.copyOf(alt.k3,1803));
            assertFalse(Arrays.equals(real.k3,alt.k3));
        }
    }
}
