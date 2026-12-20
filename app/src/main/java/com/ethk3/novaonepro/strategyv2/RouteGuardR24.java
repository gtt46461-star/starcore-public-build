package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Admission checks for newly proposed graphs only. Do not normalize an
 * executed parent, imported evidence, or any frozen decision. The evaluator
 * compares each of the ten cells separately. A fact learnt at one cell is
 * valid inside an immediate arm, but need not hold across rank or time.
 */
final class RouteGuardR24 {
    static final String REPEAT="UNREACHABLE_ROUTE";
    static final String EQUAL="EQUAL_ROUTE_ARMS";
    static final String TIE="UNIFORM_RANK_INDEX";
    private RouteGuardR24(){}

    static boolean same(Node a,Node b){
        if(a==b)return true;
        if(!a.op.equals(b.op)||a.param!=b.param||a.kids.length!=b.kids.length||
                !Arrays.equals(a.ints,b.ints))return false;
        for(int i=0;i<a.kids.length;i++)if(!same(a.kids[i],b.kids[i]))return false;
        return true;
    }
    static boolean uniform(Node n){
        if("c".equals(n.op)||"regime".equals(n.op))return true;
        if(n.kids.length==0||BranchUpdateR24.kind(n.op)||"rank".equals(n.op))return false;
        for(Node child:n.kids)if(!uniform(child))return false;
        return true;
    }
    // With Java's strict >, a NaN takes the false branch each time.
    private static int forced(Node a,boolean high,Node b){
        if(!same(a.kids[0],b.kids[0]))return -1;
        Node x=a.kids[1],y=b.kids[1];
        if(same(x,y))return high?2:3;
        if("c".equals(x.op)&&"c".equals(y.op)){
            if(high&&x.param>=y.param)return 2;
            if(!high&&x.param<=y.param)return 3;
        }
        return -1;
    }

    /** Simplify a direct repeated test when building a NEW score, without
     * moving any biased updater or recalculating the old prediction. */
    static Node route(Node signal,Node threshold,Node yes,Node no){
        Node outer=PolicyAstR27.op("if",signal,threshold,yes,no);
        Node y=live(outer,true,yes),n=live(outer,false,no);
        // Keep an equal-arm result visible to admission as a rejected
        // attempt. Neither branch counts as an additional idea.
        return y==yes&&n==no?outer:PolicyAstR27.op("if",signal,threshold,y,n);
    }
    private static Node live(Node test,boolean high,Node n){
        while("if".equals(n.op)){
            int arm=forced(test,high,n);
            if(arm<0)break;
            n=n.kids[arm];
        }
        return n;
    }
    static String reject(Node root){return inspect(root,null);}
    private static final class Path {
        final Node test;
        final boolean high;
        final Path prior;
        Path(Node n,boolean side,Path parent){test=n;high=side;prior=parent;}
    }
    private static String inspect(Node n,Path path){
        if("rank".equals(n.op)&&uniform(n.kids[0]))return TIE;
        if("if".equals(n.op)){
            if(same(n.kids[2],n.kids[3]))return EQUAL;
            for(Path p=path;p!=null;p=p.prior)
                if(forced(p.test,p.high,n)>=0)return REPEAT;
        }
        for(int i=0;i<n.kids.length;i++){
            Path next="if".equals(n.op)&&i>=2?new Path(n,i==2,path):null;
            String reason=inspect(n.kids[i],next);
            if(reason!=null)return reason;
        }
        return null;
    }
}
