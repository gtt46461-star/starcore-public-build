package com.ethk3.novaonepro.r952;

import java.util.*;
import org.junit.Test;
import com.ethk3.novaonepro.TargetIssueResolver;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.OnlineStateR24.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.OptimizerR24Test.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;

public class OnlineStateR24Test {
    private static String next(String issue){return TargetIssueResolver.next(issue).targetIssue;}
    private static Seed anchor(ModelKind kind){
        if(kind==ModelKind.FIXED_GRAPH){
            Modern m=new Modern(kind,CandidateAstR952.Family.RULE,10,0,0,300,61,"202410010420",H,
                    Modern.normalizerHash(Collections.emptyList(),new double[0],new double[0]),H,H,
                    new double[0],new double[0],new double[0],new int[0],new double[0],new int[0],new int[0],
                    new double[0],Collections.emptyList());
            return seed(Model.fromModern(m),null,"rule",H,H,H,1);
        }
        Dataset data=sample(kind,300,1);State s=finished(data,true);Modern model=selectedModelR24(data,s,H);
        return seed(Model.fromModern(model),selectR24(data,s,model),kind.name(),H,H,H,1);
    }
    static Snapshot start(Seed s){return new Snapshot(s.stream,s.payload,s.model,s.optimizer,s.optimizerHash,s.steps);}
    @Test public void exactPayloadReopenThirtyControls(){
        for(ModelKind k:new ModelKind[]{ModelKind.FIXED_GRAPH,ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.MLP_D32_16_10}){
            Seed a=anchor(k);Snapshot base=start(a),prev=base;
            boolean fixed=k==ModelKind.FIXED_GRAPH;int n=0;
            String target=a.until;
            for(int i=0;i<30;i++){
                target=next(target);
                String x=encode(fixed?new double[]{i+1,2,3,4,5,6,7,8,9,10}:new double[]{i*.01,1});
                Frame f=new Frame(prev,a.stream,target,x,H,H);
                Result r=new Result(prev,a.stream,target,f,H,i%10+1);
                assertEquals(-Math.log(decode(f.probabilities,true)[i%10]),r.predrawLoss,1e-12);
                assertEquals(fixed?0:1,r.updates);n+=r.updates;
                assertEquals(prev.version,r.prior);
                assertEquals(fixed,r.version.equals(prev.version));
                assertEquals(fixed,r.model.equals(prev.modelHash));
                prev=new Snapshot(r.version,r.payload,r.model,r.state,r.optimizerHash,r.steps);
                prev.sameInput(base.m);assertEquals(a.steps+n,r.steps);
            }
            assertEquals(fixed?0:30,n);
            System.out.println("R24_GL2_REOPEN kind="+k+" periods=30 updates="+n+" futureN=0");
        }
    }
    @Test public void delayedLabelKeepsOriginalLossAndUsesLatestGradient(){
        Seed a=anchor(ModelKind.SOFTMAX_LINEAR);Snapshot b=start(a);String t=next(a.until);
        String x=encode(new double[]{.5,1});
        Frame first=new Frame(b,a.stream,t,x,H,H),second=new Frame(b,a.stream,next(t),x,H,H);
        Result one=new Result(b,a.stream,t,first,H,1);
        Snapshot p=new Snapshot(one.version,one.payload,one.model,one.state,one.optimizerHash,one.steps);
        Result two=new Result(p,a.stream,next(t),second,H,1);
        assertEquals(one.predrawLoss,two.predrawLoss,0);assertNotEquals(two.gradientLoss,two.predrawLoss);
        assertThrows(IllegalStateException.class,()->new Result(p,a.stream,t,first,H,1));
        assertThrows(IllegalStateException.class,()->new Result(b,a.stream,t,second,H,2));
        assertThrows(IllegalStateException.class,()->new Frame(b,a.stream,a.until,x,H,H));
        Result missing=new Result(p,a.stream,next(t),null,H,0);
        assertEquals(0,missing.updates);assertNull(missing.predrawLoss);assertNull(missing.gradientLoss);
        assertEquals(one.version,missing.version);assertArrayEquals(one.state,missing.state);
        byte[] mutated=one.state.clone();mutated[41]^=1;
        assertThrows(IllegalStateException.class,()->new Snapshot(one.version,one.payload,one.model,
                mutated,one.optimizerHash,one.steps));
    }
}
