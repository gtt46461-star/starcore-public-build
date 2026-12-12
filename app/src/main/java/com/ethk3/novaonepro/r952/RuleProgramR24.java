package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;

/** Bounded postfix constructors over two causal scalar graphs. Only operations
 * available to the ordinary production graph compiler are accepted. */
final class RuleProgramR24 {
    static final Set<String> BINARY=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "ADD","SUBTRACT","MULTIPLY","SAFE_DIVIDE","ABS_DIFFERENCE","MINIMUM","MAXIMUM","SIGNED_PRODUCT")));
    static final Set<String> COMMUTATIVE=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "ADD","MULTIPLY","ABS_DIFFERENCE","MINIMUM","MAXIMUM")));
    static final Set<String> UNARY=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("LOG1P_ABS","SIGMOID")));
    final String program,id;
    final boolean symmetric;
    private final String[] tokens;
    RuleProgramR24(String program){
        if(program==null||program.length()>304)throw new IllegalArgumentException("RULE_PROGRAM_SIZE");
        this.program=program;tokens=program.split(" ",-1);
        if(tokens.length>23||tokens.length<3)throw new IllegalArgumentException("RULE_PROGRAM_ARITY");
        String identity=form("L","R");symmetric=identity.equals(form("R","L"));
        id=V51ChecksumEngine.sha256("R24_SCALAR_RULE_V1|"+identity);
    }
    String form(String left,String right){
        ArrayDeque<String> stack=new ArrayDeque<>();
        boolean a=false,b=false;
        for(String op:tokens){
            if("L".equals(op)){stack.push(left);a=true;continue;}
            if("R".equals(op)){stack.push(right);b=true;continue;}
            if(UNARY.contains(op)){
                if(stack.isEmpty())throw new IllegalArgumentException("RULE_UNARY_ARITY");
                stack.push(op+'('+stack.pop()+')');continue;
            }
            if("IF_GT".equals(op)){
                if(stack.size()<4)throw new IllegalArgumentException("RULE_GATE_ARITY");
                String no=stack.pop(),yes=stack.pop(),rhs=stack.pop(),lhs=stack.pop();
                if(no.equals(yes)||lhs.equals(rhs))throw new IllegalArgumentException("RULE_CONSTANT_GATE");
                stack.push("IF_GT("+lhs+','+rhs+','+yes+','+no+')');continue;
            }
            if(!BINARY.contains(op)||stack.size()<2)throw new IllegalArgumentException("RULE_OPERATOR");
            String y=stack.pop(),x=stack.pop();
            if(x.equals(y))throw new IllegalArgumentException("RULE_IDENTICAL_BRANCH");
            if(COMMUTATIVE.contains(op)&&x.compareTo(y)>0){String t=x;x=y;y=t;}
            stack.push(op+'('+x+','+y+')');
        }
        if(!(a&&b&&stack.size()==1))throw new IllegalArgumentException("RULE_TWO_SOURCES");
        return stack.pop();
    }
    /** Structural probe. Uses the same operators, safe division and missing-value
     * masks as the graph interpreter. No label or credential is supplied here. */
    TypedOperationsCP4.Value evaluate(TypedOperationsCP4.Value left,TypedOperationsCP4.Value right){
        ArrayDeque<TypedOperationsCP4.Value> stack=new ArrayDeque<>();
        for(String op:tokens){
            if("L".equals(op))stack.push(left);
            else if("R".equals(op))stack.push(right);
            else if(UNARY.contains(op))stack.push(apply(op,stack.pop()));
            else if("IF_GT".equals(op)){
                TypedOperationsCP4.Value no=stack.pop(),yes=stack.pop(),b=stack.pop(),a=stack.pop();
                stack.push(apply("CONDITIONAL",apply("THRESHOLD_GT",a,b),yes,no));
            } else{
                TypedOperationsCP4.Value b=stack.pop(),a=stack.pop();
                stack.push(apply(op,a,b));
            }
        }
        return stack.pop();
    }
    private static TypedOperationsCP4.Value apply(String op,TypedOperationsCP4.Value... args){
        return TypedOperationsCP4.apply(op,1,args,new double[0]);
    }
    /** Enumerate expanding squares without revisiting old pairs. Index zero
     * gives (2,1). The diagonal is always excluded. */
    static int[] pair(long index) {
        if(index<0||index>=Integer.MAX_VALUE*(Integer.MAX_VALUE-1L))throw new IllegalArgumentException("RULE_CURSOR");
        long k=Math.max(1L,(long)Math.sqrt(index));
        while(k*(k+1)<=index)k++;
        while((k-1)*k>index)k--;
        long offset=index-(k-1)*k;
        return offset<k?new int[]{(int)k+1,(int)offset+1}:new int[]{(int)(offset-k)+1,(int)k+1};
    }
    private static String scalar(List<Object> nodes,String id){
        Map<String,Object> from=map(nodes.get(Integer.parseInt(id.substring(1))));
        if("DOUBLE".equals(str(from,"outputType")))return id;
        if(!Arrays.asList("BOOLEAN","PROBABILITY","INTEGER").contains(str(from,"outputType")))
            throw new IllegalArgumentException("RULE_NOT_SCALAR");
        return node(nodes,"NUMERIC_TO_DOUBLE",Collections.singletonList(id));
    }
    private static String node(List<Object> nodes,String op,List<String> parents){
        String id="n"+nodes.size();
        nodes.add(fields("id",id,"operator",op,"outputType","THRESHOLD_GT".equals(op)?"BOOLEAN":"DOUBLE","atomId","","stage","FROZEN_PREDRAW",
                "unit","dimensionless","parents",parents,"parameters",Collections.emptyList()));
        return id;
    }
    /** Inputs are verified seed graphs only. Frozen teachers, matrices and live
     * state have separate owners and must never lose bindings in this lowering. */
    private static String append(List<Object> nodes,CandidateAstR952 source){
        Map<String,Object> g=source.graphSpec.canonicalObject(),manifest=map(g.get("featureManifest"));
        if(!list(manifest.get("matrixSpecRefs")).isEmpty()||!list(manifest.get("bindingHashes")).isEmpty()
                ||!list(g.get("experts")).isEmpty()||list(g.get("featureOutputIds")).size()!=1)
            throw new IllegalArgumentException("RULE_REQUIRES_UNBOUND_SCALAR");
        Map<String,String> renamed=new HashMap<>();
        for(Object raw:list(g.get("nodes"))){
            Map<String,Object> n=new TreeMap<>(map(raw));List<String> parents=new ArrayList<>();
            for(Object parent:list(n.get("parents"))){
                String alias=renamed.get(parent);
                if(alias==null)throw new IllegalArgumentException("RULE_ORDER");parents.add(alias);
            }
            String id="n"+nodes.size();
            if(renamed.put(str(n,"id"),id)!=null)throw new IllegalArgumentException("RULE_ID");
            n.put("id",id);n.put("parents",parents);nodes.add(n);
        }
        return scalar(nodes,renamed.get(list(g.get("featureOutputIds")).get(0)));
    }
    String emit(List<Object> nodes,CandidateAstR952 first,CandidateAstR952 second){
        if(first.position!=second.position||first.structuralHash.equals(second.structuralHash))
            throw new IllegalArgumentException("RULE_SOURCE_PAIR");
        String l=append(nodes,first),r=append(nodes,second);
        ArrayDeque<String> stack=new ArrayDeque<>();
        for(String op:tokens){
            if("L".equals(op))stack.push(l);
            else if("R".equals(op))stack.push(r);
            else if(UNARY.contains(op))stack.push(node(nodes,op,Collections.singletonList(stack.pop())));
            else if("IF_GT".equals(op)){
                String no=stack.pop(),yes=stack.pop(),rhs=stack.pop(),lhs=stack.pop();
                String condition=node(nodes,"THRESHOLD_GT",Arrays.asList(lhs,rhs));
                stack.push(node(nodes,"CONDITIONAL",Arrays.asList(condition,yes,no)));
            } else{
                String b=stack.pop(),a=stack.pop();
                stack.push(node(nodes,op,Arrays.asList(a,b)));
            }
        }
        if(nodes.size()>128)throw new IllegalArgumentException("RULE_NODE_BUDGET");
        return stack.pop();
    }
}
