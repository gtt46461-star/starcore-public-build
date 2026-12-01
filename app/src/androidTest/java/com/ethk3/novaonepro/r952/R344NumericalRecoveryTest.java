package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import com.ethk3.novaonepro.r952.CandidateAstR952.Family;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.ExpertRef;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Model;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.ModelKind;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Modern;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Dataset;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Phase;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Row;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.State;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344NumericalRecoveryTest {
    private static final int TRAIN = 300;

    @Test public void originalKernelsRecoverIdenticalNumericalStatesAndValidation() {
        Map<ModelKind,Model> results=new EnumMap<>(ModelKind.class);
        for(ModelKind kind:ModelKind.values()){
            if(kind==ModelKind.EXPERT_HEDGE)continue;
            Dataset data=dataset(kind,List.of());
            results.put(kind,finishWithRecovery(data));
        }
        // The two teacher probability streams are computed by the models above. Their fixture
        // identifiers exercise Hedge arithmetic and binding shape, outside the SQL freeze owner.
        List<Model> teachers=List.of(results.get(ModelKind.SOFTMAX_LINEAR),results.get(ModelKind.OVR_LOGISTIC));
        Dataset hedge=dataset(ModelKind.EXPERT_HEDGE,teachers);
        Model learned=finishWithRecovery(hedge);
        assertEquals(2,learned.modern().experts.size());
        assertNotEquals(learned.modern().weights()[0],learned.modern().weights()[1],0.0);
    }

    private static Dataset dataset(ModelKind kind,List<Model> teachers) {
        boolean fixed=kind==ModelKind.FIXED_GRAPH, tree=kind==ModelKind.HISTOGRAM_TREE;
        int features=fixed||!teachers.isEmpty()?0:1;
        int dimension=fixed?10:teachers.isEmpty()?2:10*teachers.size();
        String issue="202611270001";
        String binding=hash("R344 numerical fixtures "+kind);
        List<Row> rows=new ArrayList<>();
        List<ExpertRef> refs=new ArrayList<>();
        for(Model teacher:teachers)
            refs.add(new ExpertRef(hash("fixture binding "+teacher.hash()),teacher.hash(),
                                   teacher.modern().featureManifestHash,1));
        for(int i=0;i<TRAIN+120;i++){
            if(i==TRAIN)issue=TargetIssueResolver.next(issue).targetIssue;
            // The feature uses the previous generated label in the isolated chronological fixture.
            int previous=(i+9)%10, next=(previous+1)%10;
            double[] values=features>0?new double[]{previous}:new double[dimension];
            if(fixed){
                for(int d=0;d<10;d++)values[d]=1+((d+10-previous)%10==1?5:0);
            } else {
                for(int e=0;e<teachers.size();e++){
                    Modern teacher=teachers.get(e).modern();
                    double[] probabilities=teacher.probabilities(new double[]{
                            (previous-teacher.mean(0))/teacher.std(0),1});
                    System.arraycopy(probabilities,0,values,e*10,10);
                }
            }
            boolean[] present=new boolean[values.length];
            Arrays.fill(present,true);
            rows.add(new Row(issue,hash(issue+'|'+previous+'|'+binding),values,present,next+1));
            if(i<TRAIN+119)issue=TargetIssueResolver.next(issue).targetIssue;
        }
        Family family=Arrays.stream(Family.values()).filter(f->f!=Family.HYBRID && CandidateAstR952.familyAccepts(f,kind))
                .findFirst().orElseThrow(AssertionError::new);
        double[] leaf=tree?new double[10]:new double[0];
        if(tree)Arrays.fill(leaf,0.1);
        int[] leafShape=tree?new int[]{-1}:new int[0];
        double[] std=new double[features];
        Arrays.fill(std,1);
        Modern model=new Modern(kind,family,dimension,features,teachers.size(),TRAIN,913L,issue,
                binding,binding,binding,binding,new double[features],std,
                new double[Modern.expectedWeights(kind,dimension,features,teachers.size())],
                leafShape,new double[leafShape.length],leafShape,leafShape,leaf,refs);
        return new Dataset(model,hash(binding+" protocol"),hash(binding+" input"),
                Collections.nCopies(features,"n0"),Collections.nCopies(features,"MASK"),rows,TRAIN);
    }

    private static Model finishWithRecovery(Dataset data) {
        ModelKind kind=data.shape.kind;
        State direct=DevelopmentTrainerCP9.start(data);
        State resumed=DevelopmentTrainerCP9.start(data);
        boolean mainState=false, tapeState=false, normalizerState=false;
        for(int steps=0;!direct.complete();steps++){
            assertTrue("bounded fixture "+kind,steps<500_000);
            DevelopmentTrainerCP9.step(data,direct);
            DevelopmentTrainerCP9.step(data,resumed);
            if(!normalizerState && data.shape.featureN>0 && resumed.phase()==Phase.NORMALIZER && resumed.rowCursor()==39){
                resumed=reload(data,resumed);
                normalizerState=true;
            }
            if(!mainState && (kind==ModelKind.HISTOGRAM_TREE && resumed.phase()==Phase.TREE_SCAN && steps>330
                    || kind!=ModelKind.HISTOGRAM_TREE && resumed.phase()==Phase.TRAIN && resumed.rowCursor()==47)){
                if(kind==ModelKind.SOFTMAX_LINEAR || kind==ModelKind.OVR_LOGISTIC || kind==ModelKind.MLP_D32_16_10)
                    assertTrue(resumed.pendingBatchRows()>0 && resumed.optimizerSteps()>0);
                resumed=reload(data,resumed);
                mainState=true;
            }
            if(!tapeState && resumed.phase()==Phase.VALIDATE){
                for(int n=0;n<23;n++){
                    DevelopmentTrainerCP9.step(data,direct);
                    DevelopmentTrainerCP9.step(data,resumed);
                }
                resumed=reload(data,resumed);
                tapeState=true;
            }
        }
        assertTrue(mainState && tapeState && resumed.complete());
        assertArrayEquals(DevelopmentTrainerCP9.checkpoint(data,direct),DevelopmentTrainerCP9.checkpoint(data,resumed));
        assertEquals(direct.orderedPredictionHash(),resumed.orderedPredictionHash());
        assertTrue(Double.isFinite(resumed.validationCE()) && Double.isFinite(resumed.validationBrier()));
        if(data.shape.featureN>0){
            assertTrue(normalizerState);
            assertEquals(TRAIN,resumed.normalizerCount(0));
            assertEquals(4.5,resumed.normalizerMean(0),1e-12);
        }
        String receipt=hash("fixture receipt "+data.rowsHash);
        Model fitted=DevelopmentTrainerCP9.finish(data,resumed,receipt);
        assertEquals(DevelopmentTrainerCP9.finish(data,direct,receipt).hash(),fitted.hash());
        assertEquals(receipt,fitted.modern().developmentReceiptHash);
        if(kind==ModelKind.FIXED_GRAPH)assertEquals(0,resumed.optimizerSteps());
        else if(kind==ModelKind.HISTOGRAM_TREE)assertTrue(fitted.modern().treeFeatures().length>1);
        else assertTrue(resumed.optimizerSteps()>0);
        System.out.println("R344 hosted numerical fixture " + kind+" weights "+fitted.modern().weights().length
                +" steps "+resumed.optimizerSteps()+" CE "+resumed.validationCE()
                +" tree nodes "+fitted.modern().treeFeatures().length
                +" model "+fitted.hash()+" tape "+resumed.orderedPredictionHash());
        return fitted;
    }

    private static State reload(Dataset data,State live) {
        byte[] binary=DevelopmentTrainerCP9.checkpoint(data,live);
        State resumed=DevelopmentTrainerCP9.restore(data,binary);
        assertArrayEquals(binary,DevelopmentTrainerCP9.checkpoint(data,resumed));
        byte[] damaged=Arrays.copyOf(binary,binary.length-1);
        assertThrows(IllegalArgumentException.class,()->DevelopmentTrainerCP9.restore(data,damaged));
        return resumed;
    }

    private static String hash(String value) { return V51ChecksumEngine.sha256(value); }
}
