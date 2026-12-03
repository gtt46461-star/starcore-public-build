package com.ethk3.novaonepro.r952;
import java.nio.file.*;
import java.util.*;
import com.ethk3.novaonepro.V51ChecksumEngine;
public class ParentManifestProbe {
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
        MutationGraphCP12.Proposal result=MutationGraphCP12.propose(bad,null,id,"SUBTREE_MUTATION",specs,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
        System.out.println("original proposer "+result.reason+" parent="+bad.structuralHash+" child="+(result.ast==null?"none":result.ast.structuralHash));
    }
}
