package com.ethk3.novaonepro.r952;
import java.nio.file.*;
import java.util.*;
public class CreationControls {
    static List<AtomSpecCP4> specs(Path file) throws Exception {
        List<AtomSpecCP4> data=new ArrayList<>();
        for(String row:Files.readAllLines(file)) data.add(AtomSpecCP4.fromAssetLine(row));
        return data;
    }
    static Map<String,Object> receipt(CandidateAstR952 ast, CandidateAstR952 variant,String operator,List<AtomSpecCP4> refs) {
        return StrictCanonicalJson.readContextObject(CreationChangeKindR343.receipt(ast,variant,null,"ENGINEERING",operator,"RULE_220_SOURCE",refs));
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]);
        CandidateAstR952 rule=CandidateAstR952.parse(Files.readString(dir.resolve("RULE.ast")));
        List<AtomSpecCP4> refs=specs(dir.resolve("RULE.spec"));
        CandidateCompilerR952.compile(rule,rule.graphSpec.manifest,refs);
        Map<String,Object> graph=new TreeMap<>(rule.graphSpec.canonicalObject());
        List<Map<String,Object>> nodes=new ArrayList<>((List<Map<String,Object>>)graph.get("nodes"));
        graph.put("nodes",nodes);
        for(int i=0;i<nodes.size();i++) {
            if(!"MINIMUM".equals(nodes.get(i).get("operator"))) continue;
            Map<String,Object> node=new TreeMap<>(nodes.get(i));
            List<String> inputs=new ArrayList<>((List<String>)node.get("parents"));
            Collections.reverse(inputs);
            node.put("parents",inputs);
            nodes.set(i,node);
            break;
        }
        graph.put("featureManifest",new TreeMap<>((Map<String,Object>)graph.get("featureManifest")));
        MutationGraphCP12.rebuildManifest(graph,refs);
        CandidateAstR952 reordered=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        CandidateCompilerR952.compile(reordered,reordered.graphSpec.manifest,refs);
        Map<String,Object> order=receipt(rule,reordered,"OPERATOR_MUTATION",refs);
        if(rule.structuralHash.equals(reordered.structuralHash)||!order.get("parent_shape_hash").equals(order.get("child_shape_hash")))throw new AssertionError(order);
        System.out.println(StrictCanonicalJson.writeContext(order));
        CandidateAstR952 frequency=CandidateAstR952.parse(Files.readString(dir.resolve("FREQUENCY.ast")));
        List<AtomSpecCP4> freq=specs(dir.resolve("FREQUENCY.spec"));
        List<AtomSpecCP4> universe=new ArrayList<>(freq);
        universe.addAll(specs(Path.of(args[1])));
        MutationGraphCP12.Proposal window=MutationGraphCP12.propose(frequency,null,"B07-WINDOW-CONTROL","WINDOW_MUTATION",universe,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
        if(window.ast==null)throw new AssertionError(window.reason);
        Map<String,Object> iteration=receipt(frequency,window.ast,"WINDOW_MUTATION",universe);
        if(!"PARAMETER_OR_SOURCE_ITERATION".equals(iteration.get("variation_class")))throw new AssertionError(iteration);
        System.out.println(StrictCanonicalJson.writeContext(iteration));
        try {
            MutationGraphCP12.propose(frequency,null,"B07-MISSING-ATOM","SUBTREE_MUTATION",freq.subList(1,freq.size()),Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
            throw new AssertionError("missing atom accepted");
        } catch(IllegalArgumentException expected) {
            if(!expected.getMessage().startsWith("MISSING_ATOM_SPEC:"))throw expected;
            System.out.println(expected.getMessage());
        }
        graph=new TreeMap<>(frequency.graphSpec.canonicalObject());
        graph.put("position",2);
        Map<String,Object> m=new TreeMap<>((Map<String,Object>)graph.get("featureManifest"));
        m.put("graphHash",CandidateAstR952.hashGraphKernelWithoutManifest(graph));
        graph.put("featureManifest",m);
        CandidateAstR952 wrong=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(graph));
        try {
            MutationGraphCP12.propose(wrong,null,"B07-WRONG-POSITION","SUBTREE_MUTATION",freq,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
            throw new AssertionError("wrong position accepted");
        } catch(IllegalArgumentException expected) {
            if(!"ATOM_POSITION_MISMATCH".equals(expected.getMessage()))throw expected;
            System.out.println(expected.getMessage());
        }
    }
}
