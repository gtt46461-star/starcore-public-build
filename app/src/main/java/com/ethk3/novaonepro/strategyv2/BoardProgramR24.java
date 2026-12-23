package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Both axes of a programme are permutations of the entire field. The integers
 * encode compositions of observed position maps, not target indices. Zero in
 * the selector is a domain marker only. Physical actions always use 1..10.
 */
final class BoardProgramR24 {
    private BoardProgramR24(){}
    static final int K=10, DOMAIN=0;
    static final String TRANSPORT="field_transport", RELATION="field_relation", POOL="field_pool";
    static final String EXCHANGE="field_exchange",COMPATIBLE="field_compatible";
    static final String[] OPS={TRANSPORT,RELATION,POOL,EXCHANGE,COMPATIBLE,
            BoardSequenceR24.LINK,BoardSequenceR24.PATH,BoardSequenceR24.SWITCH,
            BoardAdaptiveR24.LOCAL,BoardAdaptiveR24.ORBIT,BoardAdaptiveR24.GRAPH,
            BoardProcessR24.PRODUCT,BoardProcessR24.BRANCH,BoardOrderR24.OP,
            BoardGeometryR24.ODDS,BoardGeometryR24.ORDER,BoardGeometryR24.PASSAGE,
            BoardGeometryR24.REGRET,BoardGeometryR24.MODE,BoardGeometryR24.COMMON,BoardTriplesR24.OP,
            BoardEpochR24.OP,BoardChoiceR24.OP};
    static String family(String op){
        if(BoardBlendR24.OP.equals(op))return "I11";
        if(BoardCohortR24.OP.equals(op))return "I05";
        if(BoardMotifR24.OP.equals(op))return "I12";
        if(BoardOrderR24.OP.equals(op))return "I05";
        if(BoardNeuralR24.OP.equals(op)||BoardContrastR24.OP.equals(op))return "I08";
        if(BoardSpectrumR24.kind(op))return BoardSpectrumR24.family(op);
        if(BoardMotionTreeR24.kind(op))return "I07";
        if(BoardProcessR24.supports(op))return BoardProcessR24.source(op);
        if(BoardAdaptiveR24.supports(op))return BoardAdaptiveR24.source(op);
        if(BoardSequenceR24.supports(op))return BoardSequenceR24.source(op);
        return EXCHANGE.equals(op)?"I08":COMPATIBLE.equals(op)?"I05":"I04";
    }
    static boolean structured(String op){return BoardSpectrumR24.kind(op)||BoardMotionTreeR24.kind(op)||EXCHANGE.equals(op)||COMPATIBLE.equals(op)||BoardSequenceR24.supports(op)||BoardAdaptiveR24.supports(op)||BoardProcessR24.supports(op)||BoardAssignmentR24.kind(op);}
    static final int MAX_LAG=31;
    static boolean kind(String op){
        return TRANSPORT.equals(op)||RELATION.equals(op)||POOL.equals(op)||structured(op)||BoardPreferenceR24.OP.equals(op)||BoardBlendR24.OP.equals(op);
    }
    static boolean root(PolicySpecR27 p){
        return p!=null&&p.ast!=null&&kind(p.ast.op);
    }
    static boolean present(Node n){
        if(n==null)return false;
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static boolean contract(PolicySpecR27 p){
        if(p==null||p.ast==null)return false;
        if(!root(p))return p.position>=1&&p.position<=K&&!present(p.ast)&&!BoardTimingR24.uses(p);
        if(BoardMatchedR24.root(p.ast)&&p.rule!=PolicySpecR27.Rule.SCORE_QUANTILE)return false;
        boolean known=p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&p.program==null||
                p.rule==PolicySpecR27.Rule.CONDITIONAL&&BoardTimingR24.uses(p);
        return p.position==DOMAIN&&valid(p.ast)&&known&&p.temperature==1&&!p.fitTemperature&&p.lr==0&&p.forget==0
                &&p.threshold==0&&p.rate==.30;
    }
    static PolicySpecR27 policy(Node node,PolicySpecR27.Meta meta){
        if(!valid(node))throw new IllegalArgumentException("R24_FIELD_AST");
        return new PolicySpecR27(node,DOMAIN,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,meta);
    }
    // Low-order symbols are applied first. +r maps a current position
    // back to the same member's position r draws earlier. -r reverses it.
    static boolean word(int w){
        if(w<0||w>0x3fffffff)return false;
        int prior=0;
        while(w!=0){
            int q=w&63;
            if((q&31)==0||(prior^q)==32)return false;
            prior=q;w>>>=6;
        }
        return true;
    }
    static int extend(int word,int symbol){
        if(word>=BoardJourneyR24.TAG){
            int x=extend(BoardJourneyR24.raw(word),symbol);
            return x<0?x:BoardJourneyR24.TAG|x;
        }
        if(!word(word)||symbol==0||Math.abs((long)symbol)>MAX_LAG)return -1;
        int count=0;
        for(int w=word;w>0;w>>>=6)count++;
        if(count>=5)return -1;
        int result=word|((symbol<0?32-symbol:symbol)<<(count*6));
        return word(result)?result:-1;
    }
    static boolean valid(Node n){
        if(n==null||!kind(n.op)||n.kids.length!=0||n.param!=0)return false;
        if(BoardBlendR24.blend(n))return BoardBlendR24.legal(n);
        if(BoardPreferenceR24.OP.equals(n.op)){
            if(n.ints.length!=3||!BoardPreferenceR24.validGene(n.ints[2]))return false;
            return valid(underlying(n));
        }
        if(n.ints.length!=2)return false;
        // The second marker is defined only together with the first.
        // It selects calendar windows and the paired correction learner.
        if(n.ints[1]>=BoardJourneyR24.TAG&&!BoardJourneyR24.direct(n))return false;
        int a=BoardJourneyR24.raw(n.ints[0]),b=BoardJourneyR24.raw(n.ints[1]);
        if(!word(a)||!word(b))return false;
        if(BoardSpectrumR24.kind(n.op)||BoardMotionTreeR24.kind(n.op))return a!=b&&BoardJourneyR24.direct(n);
        if(BoardCohortR24.OP.equals(n.op)||BoardInnovationR24.OP.equals(n.op))return a!=b;
        if(BoardMotifR24.OP.equals(n.op))return a!=0&&b!=0&&a!=b;
        if(BoardGeometryR24.supports(n.op)||BoardSequenceR24.supports(n.op)||BoardAdaptiveR24.ORBIT.equals(n.op)||BoardProcessR24.supports(n.op)||BoardOrderR24.OP.equals(n.op)||BoardContrastR24.OP.equals(n.op))return a!=b;
        if(POOL.equals(n.op))return a!=0&&a!=b;
        return !RELATION.equals(n.op)||a!=0||b!=0;
    }
    static Node underlying(Node n){
        return BoardPreferenceR24.OP.equals(n.op)?leaf(BoardPreferenceR24.base(n),n.ints[0],n.ints[1]):n;
    }
    static int depth(int w){
        w=BoardJourneyR24.raw(w);
        int n=1;
        for(;w>0;w>>>=6)n=Math.max(n,(w&31)+1);
        return n;
    }
    static int symbols(int w){
        w=BoardJourneyR24.raw(w);
        int n=0;for(;w>0;w>>>=6)n++;return n;
    }
    // Reconstruct the suffix at THIS cutoff. A delayed receipt may
    // restore a later context, never one that has already been sealed.
    static int visible(ReplayDatasetR27 d,int t,int limit){
        int n=Math.min(t,limit);
        int i=Math.min(n,d.causal.depth(t));
        if(i==n||d.legacyIdentityR31)return i;
        long before=d.causal.before(t);
        while(i<n&&d.consecutive(t,i+1)&&d.recordedDrawKnownByR341(t-1-i,before))i++;
        return i;
    }
    static int need(Node n){
        if(BoardBlendR24.blend(n))return Math.max(need(BoardBlendR24.arm(n,0)),need(BoardBlendR24.arm(n,1)));
        return Math.max(BoardJourneyR24.direct(n)?3:1,Math.max(depth(n.ints[0]),depth(n.ints[1])));
    }
    // Numeric lags do not manufacture new ideas. The two operation
    // sequences and their direction of composition do change the law.
    static String shape(int w,boolean text){
        w=BoardJourneyR24.raw(w);
        if(w==0)return text?"原坐标":"I";
        StringJoiner s=new StringJoiner(text?" → ":"");
        for(;w>0;w>>>=6){
            boolean back=(w&32)==0;
            s.add(text?(back?"回溯":"正向")+(w&31)+"期":back?"B":"F");
        }
        return s.toString();
    }
    static String relation(Node n,boolean broad){
        if(BoardBlendR24.blend(n))return BoardBlendR24.shape(n,broad);
        if(BoardPreferenceR24.OP.equals(n.op)){
            // Different lag values alone are never new mechanisms.
            String law=relation(underlying(n),broad);
            return broad?law:law+"/PAIRED("+BoardPreferenceR24.formula(n.ints[2])+")";
        }
        String a=shape(n.ints[0],false),b=shape(n.ints[1],false);
        return (BoardScalePathR24.active(n)?"TEN_CALENDAR_":BoardJourneyR24.direct(n)?"TEN_TRAJECTORY_":"TEN_")+n.op.toUpperCase(Locale.ROOT)+"("+a+","+b+
                (broad?"":BoardJourneyR24.raw(n.ints[0])==BoardJourneyR24.raw(n.ints[1])?",COUPLED":",SEPARATE")+")";
    }
    static String explain(Node n){
        if(BoardBlendR24.blend(n))return BoardBlendR24.describe(n);
        if(BoardPreferenceR24.OP.equals(n.op))
            return explain(underlying(n))+" · 配对选位 "+BoardPreferenceR24.formula(n.ints[2]);
        String law=BoardSpectrumR24.kind(n.op)?BoardSpectrumR24.title(n.op):
                BoardMotionTreeR24.kind(n.op)?BoardMotionTreeR24.title(n.op):
                BoardInnovationR24.OP.equals(n.op)?"双向误差矩阵学习":
                BoardCohortR24.OP.equals(n.op)?"二元与三元组联合迁移":
                BoardMotifR24.OP.equals(n.op)?"双路径交汇与分层校正":
                BoardContrastR24.OP.equals(n.op)?"四尺度矩形竞争网络":
                BoardNeuralR24.OP.equals(n.op)?"神经网络与跨期路径联合分配":
                BoardOrderR24.OP.equals(n.op)?"行列联合次序分配":
                BoardProcessR24.supports(n.op)?BoardProcessR24.label(n.op):
                BoardAdaptiveR24.supports(n.op)?BoardAdaptiveR24.name(n.op):
                BoardSequenceR24.supports(n.op)?BoardSequenceR24.label(n.op):TRANSPORT.equals(n.op)?"双轴迁移":RELATION.equals(n.op)?"环路条件迁移":
                EXCHANGE.equals(n.op)?"置换对比网络":COMPATIBLE.equals(n.op)?"双边分配协同":"双路径联合匹配";
        return "十位联选 · "+law+(BoardScalePathR24.active(n)?" · 跨窗路径 · ":BoardJourneyR24.direct(n)?" · 整盘迁移 · ":" · ")+shape(n.ints[0],true)+" / "+shape(n.ints[1],true);
    }
    static void inverse(int[] map,int[] out){
        for(int i=0;i<K;i++)out[map[i]]=i;
    }
    /** t is exclusive. Always construct maps from the complete permutation. */
    static void map(ReplayDatasetR27 d,int t,int word,int[] out,int[] scratch){
        word=BoardJourneyR24.raw(word);
        for(int i=0;i<K;i++)out[i]=i;
        for(int w=word;w>0;w>>>=6){
            int[] later=d.draws[t-1],earlier=d.draws[t-1-(w&31)];
            int[] from=(w&32)==0?later:earlier,to=from==later?earlier:later;
            for(int i=0;i<K;i++)scratch[to[i]-1]=i;
            for(int i=0;i<K;i++)out[i]=scratch[from[out[i]]-1];
        }
    }
}
