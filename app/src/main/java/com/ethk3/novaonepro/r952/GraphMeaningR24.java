package com.ethk3.novaonepro.r952;

import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Research grouping over compiled AST3 outputs. Does not replace the immutable
 * genome, protocol, numeric ABI, learner, parent, or frozen-model identity. */
public final class GraphMeaningR24 {
    public static final String REVISION="CP12_REACHABLE_OPERATOR_1";
    private static final Set<String> COMMUTES=new HashSet<>(Arrays.asList("ADD","MULTIPLY","MINIMUM","MAXIMUM","ABS_DIFFERENCE"));
    public final String idea,mechanism,structure,parameters;
    public final int activeNodes,declaredNodes;
    private final Map<String,Object> policy;
    public GraphMeaningR24(CandidateAstR952 ast,List<AtomSpecCP4> specs){
        if(ast.formatVersion!=3)throw new IllegalArgumentException("R24_MEANING_REQUIRES_AST3");
        Map<String,Object> root=ast.graphSpec.canonicalObject();
        Map<String,AtomSpecCP4> atoms=new HashMap<>();
        for(AtomSpecCP4 s:specs)atoms.put(s.atomId,s);
        Map<String,MatrixBindingsCP12.Ref> matrices=new HashMap<>();
        for(MatrixBindingsCP12.Ref ref:MatrixBindingsCP12.validate(ast,ast.graphSpec.manifest))matrices.put(ref.nodeId,ref);
        Map<String,LongSummaryBindingsR80.Ref> summaries=new HashMap<>();
        for(LongSummaryBindingsR80.Ref ref:ast.graphSpec.manifest.summarySpecRefs)summaries.put(ref.nodeId,ref);
        Map<String,Map<String,Object>> graph=new LinkedHashMap<>();
        for(Object raw:list(root.get("nodes"))){
            Map<String,Object> n=map(raw);
            if(graph.put(str(n,"id"),n)!=null)throw new IllegalArgumentException("R24_MEANING_ID");
        }
        List<String> outputs=new ArrayList<>();
        for(Object id:list(root.get("featureOutputIds")))outputs.add((String)id);
        if(!"@MODEL".equals(root.get("outputId")))outputs.add(str(root,"outputId"));
        Set<String> live=new HashSet<>();
        ArrayDeque<String> todo=new ArrayDeque<>(outputs);
        while(!todo.isEmpty()){
            String id=todo.pop();if(!live.add(id))continue;
            Map<String,Object> n=graph.get(id);
            if(n==null)throw new IllegalArgumentException("R24_MEANING_OUTPUT");
            for(Object parent:list(n.get("parents")))todo.push((String)parent);
        }
        activeNodes=live.size();declaredNodes=graph.size();
        Map<String,String> forms=new HashMap<>(),values=new HashMap<>();
        Set<String> channels=new TreeSet<>(),operators=new TreeSet<>();
        for(Map.Entry<String,Map<String,Object>> entry:graph.entrySet()){
            String id=entry.getKey();if(!live.contains(id))continue;
            Map<String,Object> n=entry.getValue();
            String op=str(n,"operator");
            Map<String,Object> shape=fields("operator",op,"output",n.get("outputType"),"unit",n.get("unit"),
                    "stage",n.get("stage"),"arity",list(n.get("parameters")).size());
            Map<String,Object> exact=new TreeMap<>(shape);
            exact.put("values",n.get("parameters"));
            if("ATOM".equals(op)){
                AtomSpecCP4 spec=atoms.get(str(n,"atomId"));
                if(spec==null)throw new IllegalArgumentException("R24_MEANING_UNBOUND_INPUT");
                Object channel;
                if(matrices.containsKey(id)){
                    MatrixBindingsCP12.Ref r=matrices.get(id);
                    String partition=r.partition(ast.position);
                    boolean row=r.metric.startsWith("sourceRowV2~")||r.metric.startsWith("sourceSmoothedRowV2~")
                            ||r.metric.startsWith("latestRow~")||r.metric.startsWith("latestSmoothedRow~");
                    boolean cross=row?r.metricSourceCP13(ast.position)[0]!=ast.position:
                            partition.contains("|sourcePosition:")&&!partition.contains("|sourcePosition:"+ast.position+"|");
                    channel=fields("source","MATRIX","type",r.type.name(),"metric",r.metric.replaceFirst("~[0-9]$",""),
                            "relation",cross?"CROSS":"OWN","condition",row?"PREVIOUS_ROW":"AGGREGATE",
                            "lagged",partition.contains("|lag:"),"regime",partition.contains("|regime:"));
                    exact.put("reference",r.manifest);
                }else if(summaries.containsKey(id)){
                    LongSummaryBindingsR80.Ref ref=summaries.get(id);
                    channel=fields("source","LONG_SUMMARY","metric",ref.metric);
                    exact.put("summary",fields("epoch",ref.epochHash,"spec",ref.specHash,"window",ref.window,"digit",ref.digit));
                }else{
                    Map<String,Object> params=map(StrictCanonicalJson.readAtomObject(spec.canonicalSpec).get("params"));
                    channel=fields("source",spec.context,"primitive",spec.family,"revision",spec.version,
                            "relation",spec.position==ast.position?"OWN":"CROSS","transform",spec.transform,
                            "regime",spec.regime,"binding",spec.requiresBinding,
                            "arguments",new ArrayList<>(new TreeSet<>(params.keySet())),
                            "order",params.get("order"));
                    exact.put("atom",spec.specHash);
                }
                shape.put("channel",channel);shape.put("missing",spec.missingPolicy);
                exact.put("channel",channel);exact.put("missing",spec.missingPolicy);
                channels.add(digest(fields("source",channel,"missing",spec.missingPolicy)));
            }else operators.add(op);
            shape.put("parents",parents(n,forms,op));exact.put("parents",parents(n,values,op));
            forms.put(id,digest(shape));values.put(id,digest(exact));
        }
        policy=fields("version",REVISION,"sources",new ArrayList<>(channels),"timing","PREDRAW_ONLY",
                "role","RESEARCH","teacher",!list(root.get("experts")).isEmpty());
        idea=digest(policy);
        policy.put("head",root.get("modelKind"));policy.put("normalizer",root.get("normalizerPolicy"));
        policy.put("activation",new ArrayList<>(operators));policy.put("decision","SINGLE_POSITION_TOP3");
        mechanism=digest(policy);
        List<String> formOut=new ArrayList<>(),parameterOut=new ArrayList<>();
        for(String id:outputs){formOut.add(forms.get(id));parameterOut.add(values.get(id));}
        policy.put("dimension",root.get("inputDimension"));policy.put("experts",list(root.get("experts")).size());
        policy.put("features",formOut);
        structure=digest(policy);
        parameters=digest(fields("shape",structure,"compiled",root.get("compilerRevision"),"position",ast.position,
                "parameters",parameterOut,"teacherVersions",root.get("experts"),
                "binding",ast.graphSpec.manifest.bindingHashes,"missing",ast.graphSpec.manifest.missingPolicyPerFeature));
    }
    static List<String> parents(Map<String,Object> n,Map<String,String> known,String op){
        List<String> digests=new ArrayList<>();
        for(Object id:list(n.get("parents"))){
            String value=known.get(id);
            if(value==null)throw new IllegalArgumentException("R24_MEANING_ORDER");
            digests.add(value);
        }
        if(COMMUTES.contains(op))Collections.sort(digests);
        return digests;
    }
    private static String digest(Map<String,Object> value){return sha256(StrictCanonicalJson.writeContext(value));}
}
