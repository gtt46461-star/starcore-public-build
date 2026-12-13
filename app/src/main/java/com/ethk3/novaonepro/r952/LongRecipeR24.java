package com.ethk3.novaonepro.r952;

import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** A lossless extension only. A pruned short model, if ever proposed, must
 * first earn a separate identity and evidence on exactly its own outputs. */
final class LongRecipeR24 {
    static final String ABI="R24_OPEN_LONG_FIRST_REACHABLE_DIGIT_OR_TRANSITION_TO_1";
    final CandidateAstR952 parent;
    final ModernFamilyFactoryCP12.Proposal child;
    final int digit;
    final String leaf,recipe,definition;
    static int features(CandidateAstR952 ast){return list(ast.graphSpec.canonicalObject().get("featureOutputIds")).size();}
    static void budget(int features,int nodes){
        if(features<1||features>26)throw new IllegalArgumentException("LONG_FEATURE_DIMENSION_26_PLUS_6");
        if(nodes<features||nodes>122)throw new IllegalArgumentException("LONG_NODE_DIMENSION_122_PLUS_6");
    }
    private static void need(boolean ok,String code){if(!ok)throw new IllegalArgumentException(code);}
    LongRecipeR24(CandidateAstR952 parent,List<AtomSpecCP4> registry,String epoch,String program){
        need(parent!=null&&parent.formatVersion==3&&epoch!=null&&epoch.matches("[0-9a-f]{64}")
                &&program!=null&&!program.isEmpty(),"LONG_OPEN_SOURCE");
        budget(features(parent),parent.graphSpec.nodes.size());
        need(LongCandidateLifecycleR81.eligible(parent),"LONG_OPEN_EXTERNAL_BINDING");
        this.parent=parent;
        Map<String,Object> root=parent.graphSpec.canonicalObject();
        Map<String,Map<String,Object>> graph=new HashMap<>();
        for(Object raw:list(root.get("nodes"))){
            Map<String,Object> n=map(raw);graph.put(str(n,"id"),n);
        }
        Map<String,AtomSpecCP4> atoms=new HashMap<>();
        for(AtomSpecCP4 spec:registry)atoms.put(spec.atomId,spec);
        List<Object> outputs=list(root.get("featureOutputIds"));
        // Traverse actual outputs in expression order. Do not choose a target
        // from an unused leaf, registry row, creation slot or generation counter.
        Deque<String> stack=new ArrayDeque<>();Set<String> seen=new HashSet<>();
        for(Object output:outputs)stack.addLast((String)output);
        String source="";int target=-1;
        while(!stack.isEmpty()){
            String id=stack.removeFirst();
            if(!seen.add(id))continue;
            Map<String,Object> node=graph.get(id);need(node!=null,"LONG_OPEN_NODE");
            if("ATOM".equals(node.get("operator"))){
                AtomSpecCP4 spec=atoms.get(str(node,"atomId"));
                need(spec!=null&&spec.position==parent.position&&!spec.requiresBinding&&!spec.requiresSummary
                        &&!"RETIRED".equals(spec.state)&&!"DOWNWEIGHTED".equals(spec.state),"LONG_OPEN_SPEC");
                Map<String,Object> p=map(StrictCanonicalJson.readAtomObject(spec.canonicalSpec).get("params"));
                Object n=p.get("digit");
                if(n==null&&"TRANSITION_P1".equals(spec.family))n=p.get("to");
                if(target<0&&(n instanceof Long||n instanceof Integer)){
                    target=((Number)n).intValue();source=spec.specHash;
                }
            }
            List<Object> refs=list(node.get("parents"));
            for(int j=refs.size()-1;j>=0;j--)stack.addFirst((String)refs.get(j));
        }
        need(target>=0&&target<10,"LONG_OPEN_NO_TARGET_DIGIT");
        leaf=source;digit=target;
        definition=sha256(ABI+'|'+LongScaleSummaryR80.PROTOCOL+'|'+Arrays.toString(LongScaleCountsR80.windows())
                +"|FREQUENCY_ENTROPY|"+parent.position+'|'+target);
        recipe=sha256(ABI+'|'+program+'|'+parent.structuralHash+'|'+leaf+'|'+digit);
        child=ModernFamilyFactoryCP12.longSummaryFromDataParentR81(parent,registry,epoch,digit);
        List<Object> revised=list(child.ast.graphSpec.canonicalObject().get("featureOutputIds"));
        need(revised.size()==outputs.size()+6&&outputs.equals(revised.subList(0,outputs.size()))
                &&child.ast.graphSpec.nodes.size()==parent.graphSpec.nodes.size()+6
                &&child.ast.graphSpec.manifest.summarySpecRefs.size()==6,"LONG_OPEN_OUTPUT_DRIFT");
    }
}
