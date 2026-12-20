package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.PairedClockR24.*;

public final class PairedClockR24Test {
    static double[] run(ReplayDatasetR27 d,double[] x,double[] y,int[][] label,int end,
                         BoundaryRankR24.Cut mode,BoundaryRankR24.Audit book,Audit credit){
        double[] rows=new double[d.size()*10];
        try(var a=ScopedScoresR31.legacy(x);var b=ScopedScoresR31.legacy(y)){
            BoundaryRankR24.fill(d,1,a,b,label,end,rows,mode,book,true,credit);
        }
        return rows;
    }
    static int outcome(double[] p,int t){
        double[] row=Arrays.copyOfRange(p,t*10,t*10+10);
        int[] idx=new int[10];ReplayEvaluatorR27.top3(row,idx);
        assertEquals(1.,Arrays.stream(row).sum(),1.e-9);
        return (1<<idx[0])|(1<<idx[1])|(1<<idx[2]);
    }
    @Test public void learnsTheBetterArmAndCanReverseItsDecisionWithoutReadingALabelEarly(){
        int n=2100;ReplayDatasetR27 d=ReplayDatasetR27.synthetic(n,893,null);
        double[] p=new double[n*10],scores=new double[20],mix={.7,.3};
        for(int j=0;j<10;j++){
            scores[j]=j<3?.17:.07;scores[j+10]=j>6?.17:.07;
        }
        var a=new Audit();var model=new PairedClockR24(a);
        var ticket=new Stamp();
        int corrected=0,returned=0;
        for(int t=0;t<n;t++){
            if(t>0)model.settle(ticket,t<=720?8:1,t-1,t);
            System.arraycopy(scores,0,p,10*t,10);
            model.decide(ticket,d,t,scores,mix,1,p);
            int mask=outcome(p,t);
            assertEquals(ticket.masks[ticket.selected],mask);
            if(t>119&&t<720&&(mask&256)!=0)corrected++;
            if(t>=1500&&(mask&2)!=0)returned++;
        }
        assertTrue(corrected>570);assertTrue(returned>550);
        assertEquals(n-1,a.observed);assertEquals(n,a.issued);
        assertTrue(a.plus>0&&a.minus>0&&a.changed>0);
        assertThrows(IllegalStateException.class,()->model.settle(ticket,2,n,n));
        model.clear();
        System.arraycopy(scores,0,p,0,10);
        model.decide(ticket,d,0,scores,mix,1,p);
        assertEquals(0,ticket.selected);
    }
    @Test public void coldRebuildMissingPeriodsAndExpiredRowsBehaveLikeTheOriginalPrefix(){
        int n=1463;var d=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var f=new SwitchTreeR24Test.Fixture(n,2);
        var audit=new Audit();var book=new BoundaryRankR24.Audit();
        var mode=BoundaryRankR24.Cut.FULL;
        double[] paid=run(d,f.a,f.b,d.draws,n,mode,book,audit);
        assertTrue(book.late>0&&book.cleared>0&&book.expired>0);
        assertEquals(book.issued,audit.issued);assertEquals(book.settled,audit.observed);
        int end=719;
        double[] before=run(d,f.a,f.b,d.draws,end,mode,null,null);
        assertArrayEquals(Arrays.copyOf(paid,10*end),Arrays.copyOf(before,10*end),0);
        int q=3+13*8;int[][] y=d.draws.clone();y[q]=y[q].clone();
        int k=y[q][0];y[q][0]=y[q][7];y[q][7]=k;
        assertArrayEquals(paid,run(d,f.a,f.b,y,n,mode,null,null),0);
        var z=new Audit();
        var plain=run(d,f.a,f.b,d.draws,n,BoundaryRankR24.Cut.NO_CREDIT,null,z);
        assertEquals(0,z.issued);assertEquals(0,z.observed);
        assertArrayEquals(plain,BoundaryRankR24Test.run(d,f.a,f.b,d.draws,n,mode,null),0);
        assertFalse(Arrays.equals(paid,plain));
    }
    @Test public void differentExecutableSameFamilyAndAnAdditionalControl(){
        var parent=SwitchStudyR24Test.seed(5).spec;
        var a=leaf(ReceiptMatrixR24.TRANSITION,4);var b=leaf(ReceiptMatrixR24.ORBIT,2);
        var x=parent.withAst(op(OP,a,b),parent.meta);
        var old=parent.withAst(op(BoundaryRankR24.OP,a,b),parent.meta);
        assertNotEquals(old.policyHash(),x.policyHash());
        assertEquals(new FormulaMechanismR24(old).idea,new FormulaMechanismR24(x).idea);
        assertEquals(new FormulaMechanismR24(old).strategy,new FormulaMechanismR24(x).strategy);
        assertEquals(WORK*250L,CreationBudgetR31.costUnits(x,250)-CreationBudgetR31.costUnits(old,250));
        assertThrows(IllegalArgumentException.class,()->type(op(OP,a,constant(0))));
    }
}
