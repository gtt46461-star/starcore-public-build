package com.ethk3.novaonepro.r952;
import java.nio.file.*;
import java.util.*;
import com.ethk3.novaonepro.V51ChecksumEngine;
public class CorrectedParentManifestProbe {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        List<AtomSpecCP4> specs=new ArrayList<>();
        for(String line:Files.readAllLines(Paths.get("FREQUENCY.spec"))) specs.add(AtomSpecCP4.fromAssetLine(line));
        CandidateAstR952 original=CandidateAstR952.parse(Files.readString(Paths.get("FREQUENCY.ast")));
        CandidateCompilerR952.compile(original,original.graphSpec.manifest,specs);
        Map<String,Object> root=new TreeMap<>(original.graphSpec.canonicalObject());
        Map<String,Object> manifest=new TreeMap<>((Map<String,Object>)root.get("featureManifest")); root.put("featureManifest",manifest);
        List<String> hashes=new ArrayList<>((List<String>)manifest.get("atomSpecHashes"));
        hashes.set(0,V51ChecksumEngine.sha256("R344 isolated negative parent binding"));
        Collections.sort(hashes);
        manifest.put("atomSpecHashes",hashes);
        CandidateAstR952 bad=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
        try { CandidateCompilerR952.compile(bad,bad.graphSpec.manifest,specs); throw new AssertionError("Invalid control"); }
        catch(IllegalArgumentException expected){ System.out.println("original compiler refused "+expected.getMessage()); }
        String id=V51ChecksumEngine.sha256("R344-032 regression "+bad.structuralHash);
        for(boolean second:new boolean[]{false,true}) {
            try {
                MutationGraphCP12.propose(second?original:bad, second?bad:null,id,second?"CROSSOVER_SAME_TYPE":"SUBTREE_MUTATION",specs,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
                throw new AssertionError("Unverified parent");
            } catch (IllegalArgumentException e) {
                if (!"ATOM_SPEC_HASH_MISMATCH".equals(e.getMessage())) throw e;
                System.out.println((second?"secondary":"primary")+" rejected "+e.getMessage());
            }
        }
        MutationGraphCP12.Proposal result=MutationGraphCP12.propose(original,null,id,"SUBTREE_MUTATION",specs,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
        CandidateAstR952 child=result.ast;
        if(child==null)throw new AssertionError(result.reason);
        Map<String,Object> graph=new TreeMap<>(child.graphSpec.canonicalObject());
        List<Map<String,Object>> nodes=new ArrayList<>((List<Map<String,Object>>)graph.get("nodes"));
        Map<String,Object> clip=new TreeMap<>(nodes.get(nodes.size()-1));
        nodes.set(nodes.size()-1,clip);
        graph.put("nodes",nodes);
        List<String> params=new ArrayList<>((List<String>)clip.get("parameters"));
        double prior=Double.valueOf(params.get(1));
        params.set(1,Double.toHexString(prior==0.5?0.75:0.5));
        clip.put("parameters",params);
        graph.put("featureManifest",new TreeMap<>((Map<String,Object>)graph.get("featureManifest")));
        MutationGraphCP12.rebuildManifest(graph,specs);
        CandidateAstR952 parameter=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        CandidateCompilerR952.compile(parameter,parameter.graphSpec.manifest,specs);
        Map<String,Object> receipt=StrictCanonicalJson.readContextObject(CreationChangeKindR343.receipt(child,parameter,null,id,"THRESHOLD_MUTATION",id,specs));
        if(!"PARAMETER_OR_SOURCE_ITERATION".equals(receipt.get("variation_class"))) throw new AssertionError(receipt);
        System.out.println("valid child="+child.structuralHash+" parameter="+parameter.structuralHash+" "+receipt.get("variation_class"));
    }
}
