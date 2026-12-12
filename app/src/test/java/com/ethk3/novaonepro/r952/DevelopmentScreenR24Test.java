package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.OptimizerR24Test.*;

public final class DevelopmentScreenR24Test {
    static byte[] tape(int skip,int wrong)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        String issue="202610111402";
        for(int i=0;i<120;i++){
            if(i==skip)issue=TargetIssueResolver.next(issue).targetIssue;
            out.writeUTF(issue);out.writeUTF(H);
            for(int k=0;k<10;k++)out.writeDouble(i==wrong&&k==4?Double.NaN:0.10);
            out.writeByte((i<30||i>=60)?i%10:8);
            issue=TargetIssueResolver.next(issue).targetIssue;
        }
        return bytes.toByteArray();
    }
    static String hash(byte[] bytes){return TrainingCasCP12.hex(TrainingCasCP12.sha().digest(bytes));}
    @Test public void tiesPreserveAscendingRankAndChronology()throws Exception{
        byte[] b=tape(-1,-1);
        Score s=new Score(b,hash(b));
        assertEquals(27,s.hits);assertEquals(27,s.baseline);
        assertArrayEquals(new int[]{9,0,9,9},s.blocks);
        assertEquals(Math.log(10),s.ce,1e-14);assertEquals(.09,s.brier,1e-14);
        assertEquals(-.3,s.worst,0);assertEquals(-.075,s.utility,1e-14);
        assertEquals(7,mask(new double[]{.1,.1,.1,.1,.1,.1,.1,.1,.1,.1}));
        assertThrows(IllegalArgumentException.class,()->new Score(b,H));
        for(byte[] corrupt:new byte[][]{tape(61,-1),tape(-1,17),Arrays.copyOf(b,b.length-1),Arrays.copyOf(b,b.length+1)})
            assertThrows(IllegalArgumentException.class,()->new Score(corrupt,hash(corrupt)));
    }
    @Test public void strictDominanceRequiresFourComparableObservations(){
        double[] reference={2,.01,-.05,100};
        assertFalse(dominates(reference,reference));
        for(int i=0;i<4;i++){
            double[] better=reference.clone();better[i]+=i==0||i==3?-1:.01;
            assertTrue(dominates(better,reference));
            assertFalse(dominates(reference,better));
            better[i]=Double.NaN;assertFalse(dominates(better,reference));
        }
        assertFalse(dominates(new double[]{1,.12,-.08,20},reference));
        assertFalse(dominates(new double[]{1,.12,-.03,0},reference));
        assertEquals(3,median(new long[]{2,10,1,5,3}));
        assertThrows(IllegalArgumentException.class,()->median(new long[]{1,5,2,4}));
        assertThrows(IllegalArgumentException.class,()->median(new long[]{1,5,2,4,0}));
    }
    @Test public void immutableSelectedWeightsReproduceEveryOutputThroughTheServingCodec()throws Exception{
        for(ModelKind kind:new ModelKind[]{ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.MLP_D32_16_10}){
            Dataset d=sample(kind,300,2);State state=finished(d,true);
            Modern m=Model.parse(finish(d,state,H).payload()).modern();
            byte[] tape=state.validationTapeR24();
            Score s=new Score(tape,state.orderedPredictionHash());
            assertEquals(state.validationCE(),s.ce,0);assertEquals(state.validationBrier(),s.brier,0);
            DataInputStream input=new DataInputStream(new ByteArrayInputStream(tape));
            boolean[] present={true,true};
            for(int i=300;i<420;i++){
                Observation expected=new Observation(input);
                double[] v={i%10*.2,(i+1)%10*.2};
                Row r=new Row(expected.issue,H,v,present,2+i%9);
                assertTrue(time(r,m,expected)>0);
                if(i==300)assertThrows(IllegalArgumentException.class,
                        ()->time(new Row(expected.issue,H,v,present,1),m,expected));
            }
            assertEquals(-1,input.read());tape[0]++;
            assertArrayEquals(s.tape,state.validationTapeR24());
        }
    }
}
