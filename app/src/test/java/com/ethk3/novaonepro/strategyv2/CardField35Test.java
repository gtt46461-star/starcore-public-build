package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;

public final class CardField35Test {
    static ReplayDatasetR27 fixture(){
        var raw=FoldClock35Test.dataset(700,ReplayDatasetR27.READER_ABI_R35);
        var rng=new StatsR27.SplitMix(285001);
        for(int t=2;t<raw.size();t++){
            if(rng.chance(.6))put(raw.draws[t],0,raw.draws[t-1][1]);
            if(rng.chance(.45))put(raw.draws[t],3,raw.draws[t-2][6]);
        }
        return raw.withDraws(raw.draws);
    }
    static void put(int[] y,int site,int value){
        for(int p=0;p<10;p++)if(y[p]==value){y[p]=y[site];y[site]=value;return;}
        fail();
    }
    static CardRowsR35 at(ReplayDatasetR27 d,int t){return visible(d,t,0,d.size());}
    static void invalid(Runnable r){
        try{r.run();fail("should have rejected");}
        catch(IllegalArgumentException ok){assertTrue(ok.getMessage().startsWith("R35_CARD"));}
    }
    static void simplex(Frame f){
        for(var law:LAWS){
            double[] v=f.get(law);
            for(int p=0;p<10;p++){
                double sum=0,col=0;
                for(int d=0;d<10;d++){
                    double q=v[p*10+d];
                    if(q<0||q>1||!Double.isFinite(q))fail(law+" value="+q);
                    sum+=q;col+=v[d*10+p];
                }
                assertEquals(law.name(),1,sum,1e-8);
                if(law==Law.H02||law==Law.H21||law==Law.H27)assertEquals(law.name(),1,col,1e-8);
            }
        }
    }
    static void same(Frame a,Frame b){
        for(Law law:LAWS)assertArrayEquals(law.name(),a.get(law),b.get(law),0);
    }
    @Test public void prequentialTrainingAndColdStateHaveIdenticalOutputs(){
        var model=new CardFieldR35();
        var d=fixture();
        for(int i=24;i<236;i++){
            var x=at(d,i);
            Frame f=model.predict(x);
            simplex(f);
            same(f,model.train(x,d.draws[i]));
        }
        byte[] bytes=model.checkpoint();
        var copy=CardFieldR35.open(bytes,StatsR27.sha256(bytes));
        assertArrayEquals(bytes,copy.checkpoint());
        for(int i=236;i<384;i++){
            var x=at(d,i);
            Frame f=model.train(x,d.draws[i]);
            simplex(f);
            same(f,copy.train(x,d.draws[i]));
        }
        assertArrayEquals(model.checkpoint(),copy.checkpoint());
        assertEquals(360,copy.steps());assertEquals(d.ordinals[383],copy.through());
        System.out.println("SYNTHETIC_FIELD fits="+copy.steps()+" bytes="+bytes.length+" frozen="+StatsR27.sha256(copy.checkpoint()));
    }
    @Test public void hiddenTargetAndAllFutureLabelsCannotChangeAnyPrediction(){
        var d=fixture();var m=new CardFieldR35();
        for(int t=24;t<160;t++)m.train(at(d,t),d.draws[t]);
        var bytes=m.checkpoint();var before=m.predict(at(d,160));
        for(int t=160;t<d.size();t++)Arrays.fill(d.draws[t],-1);
        same(before,m.predict(at(d,160)));
        invalid(()->m.train(at(d,160),d.draws[160]));
        invalid(()->m.train(at(d,159),d.draws[159]));
        assertArrayEquals(bytes,m.checkpoint());
        byte[] truncated=Arrays.copyOf(bytes,bytes.length-5);
        invalid(()->CardFieldR35.open(truncated,StatsR27.sha256(truncated)));
        String digest=StatsR27.sha256(bytes);bytes[bytes.length-1]^=1;
        invalid(()->CardFieldR35.open(bytes,digest));
    }
    @Test public void strictVisibilityGapTrainingStartAndCutoff(){
        var d=fixture();
        invalid(()->at(d,23));invalid(()->visible(d,24,1,d.size()));
        invalid(()->visible(d,24,0,24));
        d.knownAtR31[23]=d.openTimeR31[23]+3999;at(d,24);
        d.knownAtR31[23]++;invalid(()->at(d,24));
        d.knownAtR31[23]--;d.provenanceRecordedR31[1]=false;
        invalid(()->at(d,24));d.provenanceRecordedR31[1]=true;
        d.openTimeR31[8]++;invalid(()->at(d,24));
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<60;t++)if(t!=12)rows.add(d.rowR31(t));
        var hole=ReplayDatasetR27.of(rows);invalid(()->at(hole,32));at(hole,36);
        invalid(()->at(ReplayDatasetR27.synthetic(64,221,null),24));
    }
    @Test public void relabelTransformPreservesEquivarianceAndAssignmentsRecoverSources(){
        var d=fixture();
        int[][] next=new int[d.size()][10];
        for(int t=0;t<d.size();t++)for(int p=0;p<10;p++)next[t][p]=11-d.draws[t][p];
        var changed=d.withDraws(next);
        var a=new CardFieldR35();var b=new CardFieldR35();
        for(int t=24;t<440;t++){
            var x=a.train(at(d,t),d.draws[t]);
            var y=b.train(at(changed,t),changed.draws[t]);
            for(int p=0;p<10;p++)for(int j=0;j<10;j++)
                assertEquals(x.get(Law.H08)[p*10+j],y.get(Law.H08)[p*10+9-j],1e-10);
        }
        var z=a.predict(at(d,440));
        assertTrue(z.get(Law.H02)[d.draws[439][1]-1]>.3);
        assertTrue(z.get(Law.H26)[30+d.draws[438][6]-1]>.18);
        assertEquals(1,z.partial[0]);
        var cold=new CardFieldR35().predict(at(d,440));
        for(int src:cold.partial)assertEquals(-1,src);
        for(int i=0;i<100;i++)assertEquals(.1,cold.get(Law.H27)[i],1e-12);
    }
}
