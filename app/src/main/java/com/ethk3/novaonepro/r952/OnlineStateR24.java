package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;

/** Numerical part of an individual CP9 continuation. No SQL, clock or live input here.
 * A fixed graph consumes exactly the same calendar but never owns an optimizer. */
final class OnlineStateR24 {
    private OnlineStateR24(){}
    static final String ABI="CP9_DEV_ONE_TARGET_V1";
    static void require(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R24_DEV_"+code);
    }
    static String hash(String tag,Object... fields){
        StringBuilder text=new StringBuilder(ABI).append('|').append(tag);
        for(Object field:fields){
            require(field!=null,"NULL_FIELD");
            String s=String.valueOf(field);
            text.append('|').append(s.length()).append('#').append(s);
        }
        return V51ChecksumEngine.sha256(text.toString());
    }
    static final class Seed {
        final String candidate,stream,ast,protocol,validation,until,payload,model,optimizerHash,mode;
        final int position;
        final long steps;
        final byte[] optimizer;
        Seed(Model source,OptimizerR24 selected,String candidate,String protocol,String ast,String validation,int position){
            Modern m=source.modern();
            require(position>=1&&position<=10&&m.uniqueTrainN>=300,"BASE");
            this.candidate=candidate;this.protocol=protocol;this.ast=ast;this.validation=validation;
            this.position=position;until=m.trainedUntil;payload=source.payload();model=source.hash();
            steps=selected==null?0:selected.steps;
            optimizer=selected==null?new byte[0]:selected.encode(model);
            optimizerHash=OptimizerR24.hash(optimizer);
            mode=m.kind==ModelKind.FIXED_GRAPH?"FIXED_OBSERVATION":
                    selected==null?"WINDOW_ONLY":m.kind.name();
            stream=hash("STREAM",candidate,protocol,ast,validation,position,until,model,optimizerHash,mode);
        }
    }
    static Seed seed(Model model,OptimizerR24 selected,String candidate,String protocol,String ast,String validation,int position){
        if(selected!=null)require(OptimizerR24.supported(model.modern().kind)
                &&selected.steps>0&&selected.first().length==model.parameters().length,"SELECTED_SHAPE");
        return new Seed(model,selected,candidate,protocol,ast,validation,position);
    }
    static final class Snapshot {
        final String version,payload,modelHash,optimizerHash;
        final byte[] state;
        final Model model;
        final Modern m;
        final OptimizerR24 selected;
        Snapshot(String version,String payload,String modelHash,byte[] state,String optimizerHash,long steps){
            this.version=version;this.payload=payload;this.modelHash=modelHash;
            this.state=state.clone();this.optimizerHash=optimizerHash;
            model=Model.parse(payload);m=model.modern();
            require(modelHash.equals(model.hash())&&optimizerHash.equals(OptimizerR24.hash(state)),"STATE_HASH");
            selected=m.kind==ModelKind.FIXED_GRAPH?null:OptimizerR24.restore(state,modelHash,m.weights().length);
            require(selected==null?(steps==0&&state.length==0):
                    (OptimizerR24.supported(m.kind)&&selected.steps==steps&&steps>0),"STEPS");
        }
        void sameInput(Modern base){
            require(m.kind==base.kind&&m.family==base.family&&m.seed==base.seed&&m.inputDimension==base.inputDimension
                    &&m.featureManifestHash.equals(base.featureManifestHash)&&m.normalizerHash.equals(base.normalizerHash)
                    &&m.graphHash.equals(base.graphHash)&&Arrays.equals(m.means(),base.means())
                    &&Arrays.equals(m.standardDeviations(),base.standardDeviations()),"INPUT_SCHEMA");
        }
    }
    static final class Frame {
        final String stream,issue,version,model,features,probabilities,hash;
        final int mask;
        Frame(Snapshot original,String stream,String issue,String features,String input,String prediction){
            require(TargetIssueResolver.isValid(issue)&&original.m.trainedUntil.compareTo(issue)<0,"CAUSALITY");
            this.stream=stream;this.issue=issue;this.features=features;version=original.version;model=original.modelHash;
            double[] scores=original.model.probabilities(decodeInput(features,original.m.inputDimension,false));
            mask=top3(scores);probabilities=encode(scores);
            hash=hash("PREDRAW",stream,issue,version,model,features,input,prediction,probabilities,mask);
        }
    }
    /** The scored version may precede a late settlement. Its loss remains attached
     * to those original probabilities. The gradient always uses the committed head. */
    static final class Result {
        final String prior,event,frame,receipt,version,payload,model,optimizerHash,kind;
        final byte[] state;
        final long steps;
        final int updates;
        final Double predrawLoss,gradientLoss;
        Result(Snapshot before,String stream,String issue,Frame observed,String event,int actual){
            require((observed==null?actual==0:actual>=1&&actual<=10)&&TargetIssueResolver.isValid(issue)
                    &&before.m.trainedUntil.compareTo(issue)<0,"LABEL");
            prior=before.version;this.event=event;
            frame=observed==null?"":observed.hash;
            if(observed!=null){
                require(stream.equals(observed.stream)&&issue.equals(observed.issue),"FRAME_BINDING");
                predrawLoss=-Math.log(Math.max(1e-15,decode(observed.probabilities,true)[actual-1]));
            }else predrawLoss=null;
            if(observed==null||before.selected==null){
                kind=observed==null?"HISTORY_NO_PREDRAW":"FIXED_OBSERVATION";
                updates=0;steps=before.selected==null?0:before.selected.steps;gradientLoss=null;
                model=before.modelHash;state=before.state.clone();optimizerHash=before.optimizerHash;
                payload=before.payload;version=before.version;
                receipt=hash(kind,stream,issue,prior,event,frame,actual,model,optimizerHash,steps);
                return;
            }
            kind="PREQUENTIAL_UPDATE";updates=1;
            Modern m=before.m;
            double[] x=decodeInput(observed.features,m.inputDimension,false);
            OptimizerR24.Step next=DevelopmentTrainerCP9.onlineR24(m,before.selected,x,actual);
            steps=next.optimizer.steps;gradientLoss=next.loss;
            require(steps==before.selected.steps+1&&Double.isFinite(gradientLoss),"NUMERICS");
            receipt=hash(kind,stream,issue,prior,before.modelHash,before.optimizerHash,event,frame,actual,
                    steps,Double.toHexString(predrawLoss),Double.toHexString(gradientLoss),encode(next.weights));
            // uniqueTrainN describes the original bounded development fit. The
            // continuing label count is owned by the stream, not that field.
            Modern continued=new Modern(m.kind,m.family,m.inputDimension,m.featureN,m.expertN,m.uniqueTrainN,
                    m.seed,issue,m.featureManifestHash,m.normalizerHash,m.graphHash,receipt,m.means(),
                    m.standardDeviations(),next.weights,m.treeFeatures(),m.treeCuts(),m.treeLeft(),m.treeRight(),
                    m.treeLeafProbabilities(),m.experts);
            Model output=Model.fromModern(continued);model=output.hash();payload=output.payload();
            state=next.optimizer.encode(model);optimizerHash=OptimizerR24.hash(state);
            version=hash("VERSION",stream,issue,prior,receipt,model,optimizerHash);
        }
    }
}
