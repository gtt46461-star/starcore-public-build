package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Compile the chosen closure of an observed parent. WINDOW only is a
 * clock repair in the same family. PATH replaces a conditional matrix by a
 * latent-state calculation when its immediate source is unknown. */
final class ArrivalGraphR24 {
    static final int PATH=1,WINDOW=2,BOTH=3;
    static int family(String s){
        String v=ArrivalPathR24.transform(s);
        return v==null?0:ArrivalPathR24.PATH.equals(v)?PATH:WINDOW;
    }
    static Node project(Node n,int target){
        if(ArrivalPathR24.kind(n.op)||RankSurfaceR24.kind(n.op))return n;
        if((target&family(n.op))!=0)return op(ArrivalPathR24.transform(n.op),n);
        Node[] kids=null;
        for(int i=0;i<n.kids.length;i++){
            Node old=n.kids[i],value=project(old,target);
            if(value==old)continue;
            if(kids==null)kids=n.kids.clone();
            kids[i]=value;
        }
        return kids==null?n:new Node(n.op,n.ints,n.param,kids);
    }
    static final int LIMIT=7;
    private static void nominate(LinkedHashSet<Node> ideas,Node raw,int depth){
        if(ideas.size()>=LIMIT||!ArrivalPathR24.present(raw)||!BirthGateR27.fitsR24(raw,depth))return;
        try{type(raw);}catch(IllegalArgumentException unsupported){return;}
        if(rangeAndCausality(raw)==null&&RouteGuardR24.reject(raw)==null)ideas.add(raw);
    }
    // Restrict an intervention to the subexpression actually containing
    // the atom. For example, the context switch, its two branches and a
    // conditional path can have different useful observation clocks.
    private static Node single(Node root,Node focus){
        if(root.equals(focus))return project(root,BOTH);
        if(ArrivalPathR24.kind(root.op)||RankSurfaceR24.kind(root.op))return root;
        Node[] kids=null;
        for(int i=0;i<root.kids.length;i++){
            Node k=root.kids[i],z=single(k,focus);
            if(z==k)continue;
            if(kids==null)kids=root.kids.clone();
            kids[i]=z;
        }
        return kids==null?root:new Node(root.op,root.ints,root.param,kids);
    }
    static List<Node> designs(Node n,int depth){
        if(n.modelPositions!=0||RankSurfaceR24.present(n)||ArrivalPathR24.present(n)||TripleRuleR24.present(n)||LagWordR24.present(n)||RelationCircuitR24.present(n)||MotionWordR24.present(n)||FlowPolicyR24.present(n)||RankResponseR24.present(n)||
                BranchUpdateR24.present(n))return Collections.emptyList();
        LinkedHashSet<Node> ideas=new LinkedHashSet<>();
        for(int mode:new int[]{PATH,WINDOW,BOTH})nominate(ideas,project(n,mode),depth);
        for(Node atom:nodes(n)){
            if(family(atom.op)!=0)nominate(ideas,single(n,atom),depth);
            if(ideas.size()==LIMIT)break;
        }
        // Let the observed discrepancy between the two conditional laws
        // interact with another term in the actual parent. This is a
        // structural intervention, not another width or gain parameter.
        for(Node k:nodes(n)){
            if(ideas.size()==LIMIT)break;
            if(family(k.op)!=PATH)continue;
            var surprise=op("sub",project(k,PATH),k);
            nominate(ideas,op("mul",op("zscore",n),op("zscore",surprise)),depth);
            nominate(ideas,op("max",op("zscore",n),op("zscore",surprise)),depth);
        }
        return new ArrayList<>(ideas);
    }
    private ArrivalGraphR24(){}
}
