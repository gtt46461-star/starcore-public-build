package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.strategyv2.*;
import com.ethk3.novaonepro.research.slowstage.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;

/** Reuse the real historical CP12 stream with the same boards as the R930 consumer.
 * Compare sufficient statistics. R930 Laplace and CP12 priors intentionally differ. */
public final class MatrixParity35Test {
    static class Source implements MatrixHistoricalDrawCP12.Prefix {
        final ReplayDatasetR27 data;final int end;
        Source(ReplayDatasetR27 d,int end){data=d;this.end=end;}
        public int size(){return end;}
        public String target(){return TargetIssueResolver.next(data.issues[end-1]).targetIssue;}
        public String issue(int i){assertTrue(i>=0&&i<end);return data.issues[i];}
        public long time(int i){return data.openTimeR31[i];}
        public int digit(int i,int pos){assertTrue(i>=0&&i<end);return data.draws[i][pos-1]-1;}
        double[] read(Type type,String partition,int width){
            Spec spec=new Spec(type,partition,width,data.datasetHash);
            MatrixStepsR24.Page page=MatrixStepsR24.advance(spec,this,null,17,Long.MAX_VALUE,false);
            try{MatrixStepsR24.advance(spec,new Source(data,end-1),page,5000,Long.MAX_VALUE,false);fail();}
            catch(IllegalArgumentException expected){assertEquals("MATRIX_PREFIX_PAGE_SCOPE",expected.getMessage());}
            page=MatrixStepsR24.advance(spec,this,page,5000,Long.MAX_VALUE,false);
            MatrixSnapshotBusR952.CheckpointCP4 cp=MatrixStepsR24.finish(spec,this,page,Long.MAX_VALUE);
            State restored=decode(spec,cp.payload());
            assertEquals(width,restored.samples());return restored.sufficientStatistics();
        }
    }
    static double[][] read(EvalContextR27 ctx,String kind)throws Exception{
        var o=MatrixResearchR30R1.produceOrdinary(kind,ctx,Collections.emptyList(),5,null,null);
        assertEquals(o.reason,MatrixResearchR30R1.StatusR31.PRODUCED,o.status);
        List<?> table=(List<?>)((Map<?,?>)JsonR27.parse(o.tensor.payload)).get("values");
        double[][] v=new double[table.size()][];
        for(int i=0;i<v.length;i++){
            List<?> row=(List<?>)table.get(i);v[i]=new double[row.size()];
            for(int j=0;j<row.size();j++)v[i][j]=((Number)row.get(j)).doubleValue();
        }
        return v;
    }
    @Test public void sameWindowRawCountsAndTransitionDiagonalWithPriorHalo()throws Exception{
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        long first=TargetIssueResolver.sequenceOrdinalSU1("202609011401");
        StatsR27.SplitMix rng=new StatsR27.SplitMix(87643);
        for(int t=0;t<3000;t++){
            String issue=TargetIssueResolver.fromSequenceOrdinalSU1(first+t);
            long due=StageClock.due(issue);
            rows.add(new ReplayDatasetR27.Row(issue,first+t,ReplayDatasetR27.randomPermutation(rng),
                    due,due+210,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        ReplayDatasetR27 d=ReplayDatasetR27.of(rows);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            int end=ctx.split.selectTo,width=Math.min(256,end-ctx.split.selectFrom);
            Source s=new Source(d,end);
            double[][] pos=read(ctx,"NUMBER_POSITION_COMPATIBILITY"),flow=read(ctx,"CROSS_POSITION_FLOW");
            double[][] reverse=read(ctx,"REVERSE_REASONING");
            WindowMatrixR35 ring=new WindowMatrixR35(width);
            for(int i=end-width;i<end;i++){
                int[] zero=new int[10];for(int j=0;j<10;j++)zero[j]=s.digit(i,j+1);
                ring.append(d.ordinals[i],d.knownAtR31[i],zero);
            }
            WindowMatrixR35.Cut cut=ring.cut(d.ordinals[end-1]+1,d.openTimeR31[end-1]+4000);
            for(int p=0;p<10;p++){
                double[] cp=s.read(Type.FrequencyMatrix,"position:"+(p+1),width);
                for(int k=0;k<10;k++){
                    assertEquals(cp[k],pos[k][p]*(width+10)-1,1e-9);
                    assertEquals(cp[k],cut.count(p*10+k),0);
                }
                for(int q=0;q<10;q++)for(int j=0;j<4;j++){
                    int lag=new int[]{1,2,5,10}[j];
                    cp=s.read(Type.TransitionMatrix,"position:"+(p+1)+"|sourcePosition:"+(q+1)+"|lag:"+lag,width);
                    int diagonal=0,halo=0;
                    for(int k=0;k<10;k++)diagonal+=cp[11*k];
                    for(int t=end-width;t<end-width+lag;t++)if(s.digit(t,p+1)==s.digit(t-lag,q+1))halo++;
                    assertEquals(diagonal,(flow[p][q*4+j]+.1)*width,1e-9);
                    assertEquals(diagonal,cut.count(100+j*100+q*10+p)+halo);
                }
            }
            int span=end-ctx.split.selectFrom;
            double[] transition=s.read(Type.TransitionMatrix,"position:1|sourcePosition:2|lag:1",span);
            for(int src=0;src<10;src++){
                int n=0;for(int k=0;k<10;k++)n+=transition[10*src+k];
                for(int k=0;k<10;k++)assertEquals(transition[10*src+k],reverse[k][src]*(n+10)-1,1e-9);
            }
            System.out.println("SYNTHETIC_CP12_R930 411 recovered checkpoints; 100 positions, 400 directed flows, 100 reverse counts; width="+width+" select="+span);
        }
    }
}
