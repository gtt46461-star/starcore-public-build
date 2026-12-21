package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.op;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

/** Typed symbolic programs. Internal terms are matrices, never vectors
 * that a generic predictor may silently treat as probabilities. An
 * expression has a prediction law, a recursive composition and at least
 * two distinct input transitions. All terms refer to physical lags. */
final class MatrixProgramR24 {
    static final String BALANCE="tensor_balance",CURRENT="tensor_current",CYCLE="tensor_orbit";
    static final String FLOW="series_flow",SLOPE="series_slope",
            BRIDGE="series_bridge",TWIST="series_order";
    static final List<String> ROLLING=Collections.unmodifiableList(Arrays.asList(FLOW,SLOPE,BRIDGE,TWIST));
    static final String CHAIN="tensor_chain",COMMUTATOR="tensor_bracket",LOCAL="tensor_cell",
            PROJECT="tensor_reject",PULL="tensor_pull",
            ANGLE="tensor_coherence",ENERGY="tensor_energy_shift";
    static final String ASSIGN="predict_matching",MEMORY="predict_analogue",DEEP="predict_embedding";
    static final List<String> SOURCES=Collections.unmodifiableList(Arrays.asList(BALANCE,CURRENT,CYCLE,FLOW,SLOPE,BRIDGE,TWIST));
    static final List<String> OPS=Collections.unmodifiableList(Arrays.asList(CHAIN,COMMUTATOR,LOCAL,PROJECT,PULL,ANGLE,ENERGY));
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(ASSIGN,MEMORY,DEEP));
    static final int K=10,N=100;
    static boolean kind(String x){return head(x)||term(x);}
    static boolean head(String x){return LAWS.contains(x);}
    static boolean term(String x){return OPS.contains(x)||SOURCES.contains(x);}
    static boolean present(Node x){
        if(kind(x.op))return true;
        for(Node n:x.kids)if(present(n))return true;
        return false;
    }
    static void require(boolean x){if(!x)throw new IllegalArgumentException("R24_MATRIX_PROGRAM");}
    static boolean canonicalPair(String name){return LOCAL.equals(name)||COMMUTATOR.equals(name)||ANGLE.equals(name)||ENERGY.equals(name);}
    static Node combine(String name,Node a,Node b){
        if(canonicalPair(name)&&a.toString().compareTo(b.toString())>0)return op(name,b,a);
        return op(name,a,b);
    }
    private static boolean tree(Node n,Set<Long> transitions){
        if(n==null||n.param!=0.)return false;
        if(SOURCES.contains(n.op)){
            if(n.ints.length!=2||n.kids.length!=0)return false;
            int a=n.ints[0],b=n.ints[1];
            if(a<0||a>=b||b>9999||ROLLING.contains(n.op)&&b-a<3)return false;
            transitions.add(10000L*a+b);return true;
        }
        if(!OPS.contains(n.op)||n.kids.length!=2||n.ints.length!=0)return false;
        Node a=n.kids[0],b=n.kids[1];
        if(!tree(a,transitions)||!tree(b,transitions)||a.equals(b))return false;
        if(canonicalPair(n.op)&&a.toString().compareTo(b.toString())>=0)return false;
        // Normalize associated products to a single representation.
        return !CHAIN.equals(n.op)||!CHAIN.equals(b.op);
    }
    static boolean valid(Node n){
        if(n==null||!head(n.op)||n.param!=0.||n.ints.length!=0||n.kids.length!=1)return false;
        var edges=new HashSet<Long>();
        if(!BirthGateR27.fitsR24(n,BirthGateR27.MAX_DEPTH)||!tree(n.kids[0],edges)||edges.size()<2)return false;
        int min=Integer.MAX_VALUE,max=0;
        for(Node v:PolicyAstR27.nodes(n))if(ROLLING.contains(v.op)){
            int w=v.ints[1]-v.ints[0]+1;
            min=Math.min(min,w);max=Math.max(max,w);
        }
        return max>=10&&min<max;
    }
    /** Broad identity records the nested operations and source geometry.
     * Finer identity adds which timestamps the terms share. Changing the
     * lag lengths without changing the graph cannot add a family. */
    static String topology(Node n,boolean broad){
        var roles=new TreeSet<Integer>();
        for(Node v:PolicyAstR27.nodes(n))if(SOURCES.contains(v.op)){
            roles.add(v.ints[0]);roles.add(v.ints[1]);
        }
        return key(n,broad?null:new ArrayList<>(roles));
    }
    private static String key(Node n,List<Integer> roles){
        if(SOURCES.contains(n.op))return roles==null?n.op:n.op+"["+roles.indexOf(n.ints[0])+","+roles.indexOf(n.ints[1])+"]";
        String left=key(n.kids[0],roles);
        if(head(n.op))return n.op+"("+left+")";
        String right=key(n.kids[1],roles);
        if(canonicalPair(n.op)&&left.compareTo(right)>0)return n.op+"("+right+","+left+")";
        return n.op+"("+left+","+right+")";
    }
    static Node sample(String name){
        String rule=head(name)?name:ASSIGN,method=OPS.contains(name)?name:CHAIN;
        String a=ROLLING.contains(name)?name:SLOPE;
        Node first=leaf(a,0,5);
        if(SOURCES.contains(name)&&!ROLLING.contains(name))first=combine(LOCAL,first,leaf(name,0,1));
        return op(rule,combine(method,first,leaf(BRIDGE,0,9)));
    }
    static String explain(Node n){
        String title;
        switch(n.op){
            case BALANCE:title="双向流";break;
            case CURRENT:title="净环流";break;
            case CYCLE:title="同环投影";break;
            case FLOW:title="区间迁移";break;
            case SLOPE:title="迁移趋势";break;
            case BRIDGE:title="双步依赖残差";break;
            case TWIST:title="路径方向差";break;
            case CHAIN:title="路径合成";break;
            case COMMUTATOR:title="次序差";break;
            case LOCAL:title="局部耦合";break;
            case PROJECT:title="剔除共线响应";break;
            case PULL:title="坐标传递";break;
            case ANGLE:title="逐位置方向一致度";break;
            case ENERGY:title="逐位置相对能量差";break;
            case MEMORY:title="核条件预测";break;
            case ASSIGN:title="全位置分配";break;
            case DEEP:title="双隐层预测";break;
            default:throw new IllegalArgumentException();
        }
        if(ROLLING.contains(n.op))return title+"（截止最近已知期往前"+n.ints[0]+"期，共"+(n.ints[1]-n.ints[0]+1)+"期）";
        if(n.kids.length==0)return title+"["+n.ints[0]+","+n.ints[1]+"]";
        return title+"（"+explain(n.kids[0])+(n.kids.length==2?"，"+explain(n.kids[1]):"")+"）";
    }
    private MatrixProgramR24(){}
}
