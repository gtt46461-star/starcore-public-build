package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static org.junit.Assert.*;

public final class OptimizerR24Test {
    static final String H=V51ChecksumEngine.sha256("R24_ADAM_TEST_INPUT");
    static Dataset sample(ModelKind kind,int count,int features){
        List<Row> rows=new ArrayList<>();String issue="202410010001";
        List<String> ids=new ArrayList<>();for(int i=0;i<features;i++)ids.add("n"+i);
        for(int i=0;i<count+120;i++){
            if(i==count)issue=TargetIssueResolver.next(issue).targetIssue;
            double[] x=new double[features];boolean[] visible=new boolean[features];
            for(int j=0;j<x.length;j++){x[j]=((i+j)%10)*.2;visible[j]=true;}
            rows.add(new Row(issue,H,x,visible,i<count?1:2+i%9));
            if(i<count+119)issue=TargetIssueResolver.next(issue).targetIssue;
        }
        CandidateAstR952.Family family=kind==ModelKind.MLP_D32_16_10?CandidateAstR952.Family.NEURAL:
                kind==ModelKind.OVR_LOGISTIC?CandidateAstR952.Family.LOGISTIC:CandidateAstR952.Family.LINEAR;
        int d=features*2;
        double[] std=new double[features];Arrays.fill(std,1);
        Modern shape=new Modern(kind,family,d,features,0,count,61,issue,H,H,H,H,new double[features],std,
                new double[Modern.expectedWeights(kind,d,features,0)],new int[0],new double[0],new int[0],new int[0],
                new double[0],Collections.emptyList());
        return new Dataset(shape,H,H,ids,Collections.nCopies(features,"MASK"),rows,count);
    }
    static State finished(Dataset data,boolean restart){
        State s=start(data);int operations=0;
        while(!s.complete()){
            step(data,s);operations++;
            if(restart&&operations%113==0)s=restore(data,checkpoint(data,s));
        }
        return restore(data,checkpoint(data,s));
    }
    @Test public void windowBoundaryPreservesWholeSelectionAndNextSteps(){
        for(ModelKind kind:new ModelKind[]{ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.MLP_D32_16_10}){
            Dataset data=sample(kind,300,1);
            State direct=finished(data,false),resumed=finished(data,true);
            assertArrayEquals(checkpoint(data,direct),checkpoint(data,resumed));
            Modern first=selectedModelR24(data,direct,H);
            assertEquals(0,direct.selectedEpoch());assertEquals(4,direct.executedEpochs());
            OptimizerR24 best=selectR24(data,direct,first);assertNotNull(best);
            assertEquals(10,best.steps);assertEquals(40,direct.optimizerSteps());
            assertArrayEquals(best.encode(H),selectR24(data,resumed,first).encode(H));
            double[] x={.22,1};
            for(int target=1;target<=30;target++){
                int actual=(target%10)+1;
                double[] gradient=first.lossGradient(x,actual),w=first.weights(),m=best.first(),v=best.second();
                double norm=0;
                for(int i=0;i<w.length;i++){
                    boolean penalized=kind!=ModelKind.MLP_D32_16_10?i<20:i<64||(i>=96&&i<608)||(i>=624&&i<784);
                    if(penalized)gradient[i]+=1e-4*w[i];norm=Math.hypot(norm,gradient[i]);
                }
                for(int i=0;i<w.length;i++){
                    double g=gradient[i]/Math.max(1,norm);
                    if(kind==ModelKind.MLP_D32_16_10){
                        m[i]=.9*m[i]+.1*g;v[i]=.999*v[i]+.001*g*g;
                        double corrected1=m[i]/(1-Math.pow(.9,best.steps+1)),corrected2=v[i]/(1-Math.pow(.999,best.steps+1));
                        w[i]-=.001*corrected1/(Math.sqrt(corrected2)+1e-8);
                    }else w[i]-=.01*g;
                }
                OptimizerR24.Step changed=onlineR24(first,OptimizerR24.restore(best.encode(H),H,w.length),x,actual);
                assertArrayEquals(first.probabilities(x),changed.probability,0);
                assertArrayEquals(w,changed.weights,1e-13);
                assertArrayEquals(m,changed.optimizer.first(),1e-13);assertArrayEquals(v,changed.optimizer.second(),1e-13);
                assertEquals(best.steps+1,changed.optimizer.steps);assertEquals(best.random,changed.optimizer.random);
                best=changed.optimizer;first=first.withWeights(changed.weights);
            }
            assertEquals(40,best.steps);
            System.out.println("GL2_CONTROL "+kind+" selectedSteps=10 executed=40 subsequent=30 noFuture=true");
        }
    }
    @Test public void wrongModelTamperAndLegacyHaveNoContinuation(){
        Dataset data=sample(ModelKind.MLP_D32_16_10,300,1);
        State s=finished(data,false);Modern m=selectedModelR24(data,s,H);
        byte[] saved=selectR24(data,s,m).encode(H);
        int size=m.weights().length;
        assertThrows(IllegalArgumentException.class,()->OptimizerR24.restore(saved,V51ChecksumEngine.sha256("other"),size));
        assertThrows(IllegalArgumentException.class,()->OptimizerR24.restore(saved,H,size-1));
        saved[101]^=1;
        assertThrows(IllegalArgumentException.class,()->OptimizerR24.restore(saved,H,size));
        byte[] now=checkpoint(data,s);
        // SCCK v2 is the original body through the two tapes plus its original body checksum.
        int oldBody=now.length-32-24-16*size;
        byte[] old=Arrays.copyOf(now,oldBody+32);old[5]=2;
        System.arraycopy(OptimizerR24.sha(Arrays.copyOf(old,oldBody)),0,old,oldBody,32);
        State legacy=restore(data,old);
        assertArrayEquals(old,checkpoint(data,legacy));assertNull(selectR24(data,legacy,m));
        assertArrayEquals(m.weights(),selectedModelR24(data,legacy,H).weights(),0);
        assertFalse(OptimizerR24.supported(ModelKind.FIXED_GRAPH));
    }
    @Test public void widestNeuralCheckpointFitsOriginalBytes(){
        Dataset d=sample(ModelKind.MLP_D32_16_10,300,32);State s=finished(d,false);
        assertTrue(checkpoint(d,s).length<=MAX_CHECKPOINT);
    }
}
