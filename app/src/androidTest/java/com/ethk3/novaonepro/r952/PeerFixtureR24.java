package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static org.junit.Assert.*;

/** Two original registry records and the production V3 compiler and trainer.
 * Ages, calendar and outcomes below are strictly engineering controls. */
public final class PeerFixtureR24 {
    public final AtomSpecCP4 spec;
    public static MutationGraphCP12.Proposal propose(android.database.sqlite.SQLiteDatabase db,
            ResearchTaskQueueR967.Lease lease,PeerFixtureR24 a,PeerFixtureR24 b){
        EvolutionControllerR952.Action row=EvolutionControllerR952.readAction(db,lease);
        assertEquals(a.learner,row.parent);assertEquals(b.learner,row.secondary);
        assertEquals(2,row.experts.size());
        assertEquals(a.structure,row.experts.get(0).freezeHash);assertEquals(b.structure,row.experts.get(1).freezeHash);
        return MutationGraphCP12.propose(a.ast,b.ast,row.id,row.operator,List.of(a.spec,b.spec),
                Set.of(a.ast.structuralHash,b.ast.structuralHash),row.experts,null,Long.MAX_VALUE,row.trainStd,row.preferredNodes);
    }
    public final CandidateAstR952 ast;
    public final CandidateCompilerR952.Model model;
    public final String id,key,learner,structure;
    static CandidateCompilerR952.Program linear(AtomSpecCP4 a){
        String norm="TRAIN_ONLY_ZSCORE_V1";
        Map<String,Object> node=fields("id","n0","operator","ATOM","outputType","DOUBLE","atomId",a.atomId,
                "stage","FROZEN_PREDRAW","unit","dimensionless","parents",new ArrayList<>(),"parameters",new ArrayList<>());
        Map<String,Object> graph=fields("version",3,"compilerRevision","AST3_CP4_1","game",ReleaseManifestR926.GAME_CODE,
                "position",1,"family","LINEAR","modelKind","SOFTMAX_LINEAR","normalizerPolicy",norm,"nodes",List.of(node),
                "featureOutputIds",List.of("n0"),"outputId","@MODEL","inputDimension",2,"experts",new ArrayList<>());
        graph.put("featureManifest",fields("revision","CP4_FEATURE_1","graphHash",CandidateAstR952.hashGraphKernelWithoutManifest(graph),
                "orderedFeatureIds",List.of("n0"),"featureTypes",List.of("DOUBLE"),"requiredHistory",20,
                "atomSpecHashes",List.of(a.specHash),"bindingHashes",new ArrayList<>(),"matrixSpecRefs",new ArrayList<>(),
                "normalizerPolicy",norm,"missingPolicyPerFeature",List.of("MASK"),"inputDimension",2,"estimatedStateBytes",8*1024*1024));
        FeatureMetadataR82.decorate(graph,List.of(a));
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        return CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,List.of(a));
    }
    public PeerFixtureR24(boolean entropy){
        learner=entropy?"entropy":"frequency";
        AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(entropy?
                "{\"atomId\":\"ATOM2-64390fcb8ba8f546b5a7000a\",\"minimumHistory\":20,\"missingPolicy\":\"INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO\",\"outputType\":\"SCALAR\",\"spec\":{\"context\":\"PIT_DRAW\",\"family\":\"ENTROPY\",\"params\":{\"window\":20},\"position\":1,\"regime\":\"ALL\",\"transform\":\"IDENTITY\",\"version\":\"CP2\"},\"specHash\":\"64390fcb8ba8f546b5a7000a111bb5c09b326bdfcd60b4ec5853f26ceb521c61\",\"state\":\"DISCOVERED\"}":
                "{\"atomId\":\"ATOM2-369a14f5b25923bda2393374\",\"minimumHistory\":20,\"missingPolicy\":\"INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO\",\"outputType\":\"SCALAR\",\"spec\":{\"context\":\"PIT_DRAW\",\"family\":\"FREQUENCY\",\"params\":{\"digit\":1,\"window\":20},\"position\":1,\"regime\":\"ALL\",\"transform\":\"IDENTITY\",\"version\":\"CP2\"},\"specHash\":\"369a14f5b25923bda2393374b566a544ad54c58d44b7a3e61e051b41a03d08fb\",\"state\":\"DISCOVERED\"}");
        spec=a;ast=linear(a).ast;
        List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
        int[] digits=new int[441];Random rng=new Random(9481);
        for(int i=0;i<digits.length;i++)digits[i]=1+rng.nextInt(10);
        long start=TargetIssueResolver.sequenceOrdinalSU1("202607170001");
        for(int n=0;n<421;n++){
            if(n==300)continue;
            int[] counts=new int[11];
            for(int j=0;j<20;j++)counts[digits[n+j]]++;
            double value=entropy?0:counts[1]/20.0;
            if(entropy)for(int count:counts)if(count>0){double p=count/20.0;value-=p*Math.log(p);}
            String issue=TargetIssueResolver.fromSequenceOrdinalSU1(start+n);
            rows.add(new DevelopmentTrainerCP9.Row(issue,V51ChecksumEngine.sha256("peer-test|"+learner+"|"+issue+"|"+Double.toHexString(value)),
                    new double[]{value},new boolean[]{true},digits[n+20]));
        }
        CandidateCompilerR952.Modern shape=DevelopmentProductionCP12.initialShapeR24(ast,300,817L,rows.get(419).issue);
        DevelopmentTrainerCP9.Dataset d=new DevelopmentTrainerCP9.Dataset(shape,V51ChecksumEngine.sha256("control-protocol|"+learner),
                V51ChecksumEngine.sha256("control-input|"+learner),List.of("n0"),List.of("MASK"),rows,300);
        DevelopmentTrainerCP9.State state=DevelopmentTrainerCP9.start(d);
        int steps=0;
        while(!state.complete()){DevelopmentTrainerCP9.step(d,state);assertTrue(++steps<200000);}
        assertTrue(state.optimizerSteps()>0);
        model=DevelopmentTrainerCP9.finish(d,state,V51ChecksumEngine.sha256("control-training|"+learner+"|"+steps));
        structure=FrozenCandidateAdapterR958.structure(ast,model);
        id=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);key="algorithm:"+id;
    }
}
