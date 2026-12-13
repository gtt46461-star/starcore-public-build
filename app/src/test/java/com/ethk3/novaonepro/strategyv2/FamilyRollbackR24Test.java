package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

public final class FamilyRollbackR24Test {
    static byte[] bytes(OnlineModelsSU2.Model m)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();m.write(new DataOutputStream(b));return b.toByteArray();
    }
    @Test public void partialEditsRestoreEveryTouchedCoordinateAndOriginalDiagnostics()throws Exception{
        FamilyF12KernelR26 m=new FamilyF12KernelR26();
        FamilyF12KernelR26.UndoR24 undo=m.new UndoR24();
        assertThrows(IllegalStateException.class,undo::restore);
        int[][] rows=ReplayDatasetR27.synthetic(568,89033,null).draws;
        for(int t=0;t<rows.length;t++){
            int[] row=rows[t];boolean reset=t%53==2,skip=t%77==14;
            StatisticalTrainingDiagnosticsR26.Step step=m.lastStatisticalTrainingStep();
            byte[] before=bytes(m);
            undo.before(skip?null:row,reset);
            if(reset)m.resetTemporalContext();
            if(!skip)m.update(row);
            undo.restore();
            assertArrayEquals(before,bytes(m));
            assertSame(step,m.lastStatisticalTrainingStep());
            if(reset)m.resetTemporalContext();
            if(!skip)m.update(row);
        }
    }

    @Test public void interruptedPrivateRowThenResumeMatchesCanonicalReplay()throws Exception{
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(744,9400,new int[]{139,448});
        FeatureCacheR27.FamilyStream stream=new FeatureCacheR27.FamilyStream(12);
        stream.beginUseR31();
        try{
            int[] ticks={0};
            ExecutionBudgetR26.enter(new BudgetTokenSU1(30000,Long.MAX_VALUE/4,()->++ticks[0]>=223));
            try{assertThrows(BudgetTokenSU1.Yield.class,()->stream.advance(d));}
            finally{ExecutionBudgetR26.leave();}
            assertTrue(stream.fed>0&&stream.fed<d.size()-1);
            assertEquals(0,stream.values.length);
            double[] resumed=stream.advance(d);
            FamilyF12KernelR26 reference=new FamilyF12KernelR26();
            float[] state=new float[3];float[][] pred=new float[10][10];
            for(int t=0;t<d.size();t++){
                if(!d.causal.consecutive(t,1))reference.resetTemporalContext();
                reference.predict(pred,state);
                for(int p=0;p<10;p++)for(int k=0;k<10;k++)
                    assertEquals(t==0?Double.NaN:pred[p][k],resumed[100*t+10*p+k],0);
                if(t<d.size()-1&&d.causal.feedsNext(t))reference.update(d.draws[t]);
            }
            assertArrayEquals(bytes(reference),bytes(stream.model));
            assertEquals(d.size()-1,stream.fed);
        }finally{stream.endUseR31();stream.closeForkOwnerR31();}
    }
}
