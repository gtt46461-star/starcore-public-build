package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.ReleaseManifestR926;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

public final class LongRecipeR24Test {
    static final String EPOCH=sha256("test-only-mature-epoch");
    static AtomSpecCP4 atom(int digit){
        Map<String,Object> params=fields("window",50);
        if(digit>=0)params.put("digit",digit);
        String definition=StrictCanonicalJson.writeAtom(fields("context","PIT_DRAW",
                "family",digit<0?"ENTROPY":"FREQUENCY","params",params,
                "position",1,"regime","ALL","transform","IDENTITY","version","CP2"));
        String h=sha256(definition);
        return AtomSpecCP4.fromRegistry("ATOM2-"+h.substring(0,24),h,definition,"SCALAR",50,
                "INSUFFICIENT_HISTORY; NEVER_DEFAULT_ZERO","VALIDATED");
    }
    static CandidateAstR952 graph(List<AtomSpecCP4> registry,int features,int count){
        List<Object> n=new ArrayList<>(),outputs=new ArrayList<>();
        for(int i=0;i<count;i++){
            boolean atom=i<features;
            n.add(fields("id","n"+i,"operator",atom?"ATOM":"LOG1P_ABS","atomId",atom?registry.get(i%registry.size()).atomId:"",
                    "outputType","DOUBLE","stage","FROZEN_PREDRAW","unit","dimensionless","parameters",Collections.emptyList(),
                    "parents",atom?Collections.emptyList():Collections.singletonList("n"+(i-features))));
            if(i>=count-features)outputs.add("n"+i);
        }
        Map<String,Object> root=fields("compilerRevision","AST3_CP4_1","experts",Collections.emptyList(),"family","LINEAR",
                "featureOutputIds",outputs,"game",ReleaseManifestR926.GAME_CODE,"inputDimension",2*outputs.size(),
                "modelKind","SOFTMAX_LINEAR","nodes",n,"normalizerPolicy","TRAIN_ONLY_ZSCORE_V1","outputId","@MODEL",
                "position",1,"version",3);
        root.put("featureManifest",fields("revision","CP4_FEATURE_1","graphHash",sha256("pending"),
                "orderedFeatureIds",Collections.emptyList(),"featureTypes",Collections.emptyList(),"requiredHistory",0,
                "atomSpecHashes",Collections.emptyList(),"bindingHashes",Collections.emptyList(),"matrixSpecRefs",Collections.emptyList(),
                "normalizerPolicy","TRAIN_ONLY_ZSCORE_V1","missingPolicyPerFeature",Collections.emptyList(),
                "inputDimension",2*outputs.size(),"estimatedStateBytes",8*1024*1024));
        MutationGraphCP12.rebuildManifest(root,registry);
        CandidateAstR952 parent=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
        CandidateCompilerR952.compile(parent,parent.graphSpec.manifest,registry);
        return parent;
    }
    @Test public void keepsEveryOriginalOutputAtTheJointBoundary(){
        List<AtomSpecCP4> registry=Arrays.asList(atom(7),atom(3));
        CandidateAstR952 parent=graph(registry,26,122);
        String before=parent.canonical;
        LongRecipeR24 p=new LongRecipeR24(parent,registry,EPOCH,"L R ADD");
        assertEquals(7,p.digit);
        assertEquals(before,parent.canonical);
        assertEquals(26,LongRecipeR24.features(parent));
        assertEquals(32,LongRecipeR24.features(p.child.ast));
        assertEquals(128,p.child.ast.graphSpec.nodes.size());
        assertEquals(6,p.child.ast.graphSpec.manifest.summarySpecRefs.size());
        assertEquals(parent.graphSpec.manifest.orderedFeatureIds,
                p.child.ast.graphSpec.manifest.orderedFeatureIds.subList(0,26));
        assertEquals(registry.get(0).specHash,p.leaf);
        assertNotEquals(parent.structuralHash,p.child.ast.structuralHash);
        assertEquals(p.child.ast.canonical,ModernFamilyFactoryCP12.longSummaryFromDataParentR81(parent,registry,EPOCH,7).ast.canonical);
    }
    @Test public void legalShortModelsDoNotLoseTheirLastFeatureOrNode(){
        List<AtomSpecCP4> registry=Arrays.asList(atom(2),atom(5));
        for(int[] dims:new int[][]{{27,27},{32,32},{26,123}}){
            CandidateAstR952 parent=graph(registry,dims[0],dims[1]);String before=parent.canonical;
            String reason=dims[0]>26?"LONG_FEATURE_DIMENSION_26_PLUS_6":"LONG_NODE_DIMENSION_122_PLUS_6";
            assertEquals(reason,assertThrows(IllegalArgumentException.class,
                    ()->new LongRecipeR24(parent,registry,EPOCH,"L R MULTIPLY")).getMessage());
            assertEquals(reason,assertThrows(IllegalArgumentException.class,
                    ()->ModernFamilyFactoryCP12.longSummaryFromDataParentR81(parent,registry,EPOCH,2)).getMessage());
            assertEquals(before,parent.canonical);
            assertEquals(dims[0],LongRecipeR24.features(parent));
            CandidateCompilerR952.compile(parent,parent.graphSpec.manifest,registry);
        }
    }
    @Test public void readsFirstReachableTargetAndNeverInsertsAFictitiousOne(){
        List<AtomSpecCP4> two=Arrays.asList(atom(5),atom(9));
        CandidateAstR952 parent=graph(two,2,3);
        LongRecipeR24 p=new LongRecipeR24(parent,two,EPOCH,"L R SUBTRACT");
        assertEquals(9,p.digit);
        assertEquals(two.get(1).specHash,p.leaf);
        List<AtomSpecCP4> entropy=Collections.singletonList(atom(-1));
        CandidateAstR952 noTarget=graph(entropy,1,1);
        assertEquals("LONG_OPEN_NO_TARGET_DIGIT",assertThrows(IllegalArgumentException.class,
                ()->new LongRecipeR24(noTarget,entropy,EPOCH,"L R MAXIMUM")).getMessage());
    }
}
