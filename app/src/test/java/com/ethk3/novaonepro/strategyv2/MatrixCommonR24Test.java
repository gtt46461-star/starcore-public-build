package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24Test.series;

public final class MatrixCommonR24Test {
    static MemoryBudgetR31 budget(int mb){
        return new MemoryBudgetR31(()->new MemoryBudgetR31.Measurement(1,"host",mb*1048576L,1048576L,
                -1,-1,-1,false,System.nanoTime(),0),new MemoryBudgetR31.Config());
    }

    @Test public void identicalInputsPreserveEveryBitAcrossControlsWithGapsDelaysAndHistory(){
        int n=483;
        var d=LagPolicyR24Test.changed(changes(n,113,365,300,91543),n,194,18);
        var budget=budget(192);
        for(String law:LAWS){
            var root=series(law,10,40);
            double[] cold=new double[n*K],warm=new double[n*K];
            int comparisons=0;
            try(var tape=MatrixCommonR24.open(budget,root,d,10,n)){
                assertNotNull(tape);assertEquals(1,budget.explicitOwnerLeaseCountR31());
                for(Cut cut:Cut.values())if(MatrixCommonR24.eligible(cut)){
                    Audit first=new Audit(),second=new Audit();
                    fill(root,d,10,d.draws,n,cold,cut,-1,first);
                    fill(root,d,10,d.draws,n,warm,cut,-1,second,tape);
                    assertTrue(second.backfill>60&&second.issued>50&&second.segments==1&&second.late>0);
                    assertEquals(MotionLineageR24.digest(MatrixStudyR24.facts(first)),
                            MotionLineageR24.digest(MatrixStudyR24.facts(second)));
                    for(int j=0;j<cold.length;j++)
                        assertEquals(Double.doubleToRawLongBits(cold[j]),Double.doubleToRawLongBits(warm[j]));
                    comparisons++;
                }
                assertEquals(21,comparisons);
                assertTrue(tape.design.computed>0);
                assertEquals((comparisons-1)*tape.design.computed,tape.design.reused);
                System.out.println("SHARED_MATRIX_INPUTS "+law+" full="+tape.design.computed+" reused="+tape.design.reused);
                assertNotNull(tape.fields);assertTrue(tape.fields.writes>0);
                assertTrue(tape.fields.reads>tape.fields.writes);
                assertNotNull(tape.fragments);
                assertTrue(tape.fragments.computed>0);
                assertTrue(tape.fragments.reused>tape.fragments.computed);
            }
            assertEquals(0,budget.explicitOwnerLeaseCountR31());
        }
    }

    @Test public void disjointFieldsCannotBeExchangedAndAChangedContractionIsRejected(){
        int n=175;
        var d=changes(n,0,112,-1,105);
        var word=new LagWordR24(LagWordR24.edge(0,1));
        var path=word.new Coordinates(d,n);
        for(int i=0;i<150;i++)path.release(i);
        var features=new MatrixFieldsR24(d,10,n,new java.util.ArrayList<>());
        var a=new MatrixScalesR24.Scale(10,9);
        var z=new MatrixScalesR24.Scale(90,9);
        double[] e=new double[100];e[91]=1;
        features.measure(true,0,a,a.issue,path,149,e);
        features.measure(true,1,z,z.issue,path,139,e);
        features.measure(false,0,a,a.history,path,149,e);
        features.measure(false,1,z,z.history,path,139,e);
        assertEquals(2,features.reads);assertEquals(2,features.writes);
        assertArrayEquals(a.issue.x,a.history.x,0.);
        assertArrayEquals(z.issue.x,z.history.x,0.);
        assertThrows(IllegalStateException.class,()->features.measure(true,1,z,z.history,path,139,e));
        assertThrows(IllegalStateException.class,()->features.measure(false,1,a,a.history,path,139,e));
        assertThrows(IllegalStateException.class,()->features.measure(false,0,a,a.history,path,150,e));
        e[91]=Math.nextUp(1.);
        assertThrows(IllegalStateException.class,()->features.measure(false,0,a,a.history,path,149,e));
        assertThrows(IllegalStateException.class,()->features.measure(false,1,z,z.history,path,139,e));
        assertEquals(2,features.reads);
    }

    @Test public void optionalAllocationRespectsPressureAndDoesNotChangeMandatoryWork(){
        var d=changes(132,0,55,-1,24);
        var root=series(DEEP,10,40);
        var tiny=budget(10);
        assertNull(MatrixCommonR24.open(tiny,root,d,10,d.size()));
        assertEquals(0,tiny.explicitOwnerLeaseCountR31());
        var a=new Audit();
        fill(root,d,10,d.draws,d.size(),new double[K*d.size()],Cut.FULL,-1,a,null);
        assertTrue(a.issued>10&&a.closed>10);
        var roomy=budget(192);
        assertThrows(IllegalStateException.class,()->MatrixCommonR24.open(roomy,root,d,0,d.size()));
        assertEquals(0,roomy.explicitOwnerLeaseCountR31());
    }

    @Test public void noFragmentBorrowingFromAnotherClockPositionOperandOrHistoryMode(){
        int n=243,t=231;
        var d=changes(n,0,169,-1,197);
        var root=series(DEEP,10,40);
        var b=budget(192);
        try(var tape=MatrixCommonR24.open(b,root,d,10,n)){
            var audit=new Audit();audit.rows=t+1;
            var full=new FragmentArchiveR24(9,n);
            var wrong=new FragmentArchiveR24(0,n);
            var local=new FragmentArchiveR24(9,n,false);
            assertTrue(full.read(d,t)&&wrong.read(d,t)&&local.read(d,t)&&full.supports(0));
            var head=new FragmentFitR24.Head(new FragmentFitR24.Statistics());
            double[] x=new double[N],p=new double[K];
            for(int j=0;j<N;j++)x[j]=StrictMath.sin(j);
            tape.begin(root,d,10,d.draws,n,Cut.FULL,-1);
            assertThrows(IllegalStateException.class,()->tape.project(t,0,full,x,head));
            tape.bind(0,audit).predict(x,0,p,0);
            tape.project(t,0,full,x,head);
            var before=head.design.clone();
            assertThrows(IllegalStateException.class,()->tape.project(t,0,full,x,head));
            tape.end();
            tape.begin(root,d,10,d.draws,n,Cut.NO_PAST_SEGMENTS,-1);
            tape.bind(0,audit).predict(x,0,p,0);
            assertFalse(tape.sharesFragments());
            assertThrows(IllegalStateException.class,()->tape.project(t,0,full,x,head));
            tape.end();
            tape.begin(root,d,10,d.draws,n,Cut.NO_CHANGE,-1);
            tape.bind(0,audit).predict(x,0,p,0);
            assertThrows(IllegalStateException.class,()->tape.project(t,0,wrong,x,head));
            assertThrows(IllegalStateException.class,()->tape.project(t-1,0,full,x,head));
            assertThrows(IllegalStateException.class,()->tape.project(t,0,local,x,head));
            x[0]=-0.;
            assertThrows(IllegalStateException.class,()->tape.project(t,0,full,x,head));
            x[0]=0.;
            java.util.Arrays.fill(head.design,Double.NaN);
            tape.project(t,0,full,x,head);
            assertArrayEquals(before,head.design,0.);
            assertEquals(1,tape.fragments.reused);
            tape.end();
            assertThrows(IllegalStateException.class,()->tape.project(t,0,full,x,head));
        }
        assertEquals(0,b.explicitOwnerLeaseCountR31());
    }

    @Test public void noCrossScopeOrDivergentTrainingMayReuseARecord(){
        int n=140;
        var d=changes(n,0,120,-1,6);
        var root=series(MEMORY,10,40);
        var b=budget(128);
        try(var tape=MatrixCommonR24.open(b,root,d,10,n)){
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,10,d.draws,n,Cut.NO_SHORT,-1));
            fill(root,d,10,d.draws,n,new double[K*n],Cut.FULL,-1,null,tape);
            for(Cut cut:new Cut[]{Cut.FULL,Cut.FROZEN,Cut.NO_WINDOWS,Cut.NO_CATCHUP,Cut.ONLY_ONE})
                assertThrows(IllegalStateException.class,()->tape.begin(root,d,10,d.draws,n,cut,-1));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,9,d.draws,n,Cut.NO_SHORT,-1));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,10,d.draws,n-1,Cut.NO_SHORT,-1));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,10,d.draws.clone(),n,Cut.NO_SHORT,-1));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,10,d.draws,n,Cut.NO_SHORT,0));
            assertThrows(IllegalStateException.class,()->tape.begin(series(DEEP,10,40),d,10,d.draws,n,Cut.NO_SHORT,-1));
            tape.begin(root,d,10,d.draws,n,Cut.NO_SHORT,-1);
            assertThrows(IllegalStateException.class,tape::end);
        }
        for(int kind=0;kind<5;kind++){
            try(var tape=MatrixCommonR24.open(b,root,d,10,n)){
                var audit=new Audit();audit.rows=14;
                tape.begin(root,d,10,d.draws,n,Cut.FULL,-1);
                var writer=tape.bind(0,audit);
                double[] x=new double[N];
                int[] y={0,1,2,3,4,5,6,7,8,9};
                writer.train(x,0,y);
                tape.end();
                tape.begin(root,d,10,d.draws,n,Cut.NO_CHANGE,-1);
                var reader=tape.bind(kind==0?1:0,audit);
                if(kind==1)x[N-1]=-0.;
                if(kind==2)y[1]=3;
                if(kind==3)audit.rows++;
                if(kind==4)assertThrows(IllegalStateException.class,reader::clear);
                else assertThrows(IllegalStateException.class,()->reader.train(x,0,y));
            }
        }
        assertEquals(0,b.explicitOwnerLeaseCountR31());
    }
}
