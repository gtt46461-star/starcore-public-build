package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Bind implicit source positions before comparing new discoveries.
 * No execution, manifest, signed policy ID or historical row is
 * rewritten. Only the comparison uses this projection.
 */
final class SourceBindingR24 {
    static Node project(Node node,int target,boolean family){
        if(node.leaf()){
            if(("crosscond".equals(node.op)||family&&ReceiptMatrixR24.TRANSITION.equals(node.op))
                    &&node.ints.length>0&&node.ints[0]==target)
                return leaf("trans1");
            return node;
        }
        Node[] children=null;
        for(int i=0;i<node.kids.length;i++){
            var bound=project(node.kids[i],target,family);
            if(bound!=node.kids[i]){
                if(children==null)children=node.kids.clone();
                children[i]=bound;
            }
        }
        return children==null?node:new Node(node.op,node.ints,node.param,children);
    }

    // Keep two distinct transition implementations distinct when
    // comparing programs. Only the strategy taxonomy may group an
    // implementation that handles delayed observations differently.
    static Node program(PolicySpecR27 s){
        return s.rule==PolicySpecR27.Rule.RANDOM?s.ast:project(s.ast,s.position,false);
    }
    // Grow both sides before removing an idempotent bound. In
    // particular, do not shift any later mutation's random stream.
    static Node join(String op,Node left,Node right){
        if(("min".equals(op)||"max".equals(op))&&left.equals(right)&&type(left)==Type.SCORE)
            return left;
        return PolicyAstR27.op(op,left,right);
    }
    private SourceBindingR24(){}
}
