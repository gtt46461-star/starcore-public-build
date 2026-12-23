package com.ethk3.novaonepro.strategyv2;
import java.util.List;

/** Six executable structure generators. They share the existing policy format, birth gate and qualification path. */
public final class StructureGeneratorRegistryR30 {
    private StructureGeneratorRegistryR30() {}
    public static final IdeaFamilyR27[] ALL = {new WindowDifference(), new PositionRotation(), new GapRebound(),
            new NeighborTransition(), new ParitySizeState(), new ConditionalIntersection()};
    // Compare the original and edited paths. Do not reinterpret legacy or reversed contrasts.
    static int directionR23(PolicyAstR27.Node n) {
        if (!"sub".equals(n.op) || n.kids.length!=2) return 0;
        for(PolicyAstR27.Node z:n.kids)
            if(!"zscore".equals(z.op)||z.kids.length!=1||!"freq".equals(z.kids[0].op)
                    ||z.kids[0].ints.length!=2) return 0;
        int[] a=n.kids[0].kids[0].ints,b=n.kids[1].kids[0].ints;
        return a[0]==b[0]?Integer.compare(b[1],a[1]):0;
    }
    static boolean usableR23(PolicyAstR27.Node n) {
        if("sub".equals(n.op) && n.kids.length==2 && n.kids[0].equals(n.kids[1]))return false;
        for(PolicyAstR27.Node k:n.kids)if(!usableR23(k))return false;
        return true;
    }
    // A replacement can introduce a different operator. For any retained
    // ordered difference at that path, a donor must not reverse its meaning.
    static boolean orderedEditsR24(PolicyAstR27.Node before,PolicyAstR27.Node after) {
        if(before==after)return true;
        if(!before.op.equals(after.op)||before.kids.length!=after.kids.length)return true;
        int direction=directionR23(before);
        if(direction!=0&&directionR23(after)!=direction)return false;
        for(int i=0;i<before.kids.length;i++)
            if(!orderedEditsR24(before.kids[i],after.kids[i]))return false;
        return true;
    }
    static boolean preservedR23(PolicyAstR27.Node prior,PolicyAstR27.Node next) {
        if(prior==next)return true;
        int sign=directionR23(prior);
        if(sign!=0 && directionR23(next)!=sign)return false;
        if(prior.kids.length!=next.kids.length||!prior.op.equals(next.op))return false;
        for(int i=0;i<prior.kids.length;i++)if(!preservedR23(prior.kids[i],next.kids[i]))return false;
        return true;
    }
    static PolicyAstR27.Node researchWindow(PolicyAstR27.Node ast,int window) {
        if(!PolicyAstR27.window(window)||!usableR23(ast))return ast;
        PolicyAstR27.Node n=oneWindowR23(ast,window);
        return usableR23(n)&&preservedR23(ast,n)?n:ast;
    }
    // A proposal changes at most one endpoint anywhere in the graph.
    private static PolicyAstR27.Node oneWindowR23(PolicyAstR27.Node n,int window){
        int dir=directionR23(n);
        if(dir!=0){
            int x=n.kids[0].kids[0].ints[1],y=n.kids[1].kids[0].ints[1];
            if(window==x||window==y)return n;
            boolean first=(window<Math.min(x,y))==(dir>0);
            PolicyAstR27.Node leaf=n.kids[first?0:1].kids[0];
            return PolicyAstR27.replace(n,first?2:4,PolicyAstR27.withInts(leaf,leaf.ints[0],window));
        }
        int slot=MutationOpsR27.windowed(n);
        if(slot>=0&&n.ints[slot]!=window){
            int[] args=n.ints.clone();args[slot]=window;return PolicyAstR27.withInts(n,args);
        }
        int offset=1;
        for(PolicyAstR27.Node k:n.kids){
            PolicyAstR27.Node edited=oneWindowR23(k,window);
            if(k!=edited)return PolicyAstR27.replace(n,offset,edited);
            offset+=k.size();
        }
        return n;
    }
    static final int[] W = {8, 32, 128, 512};
    static PolicyAstR27.Node z(PolicyAstR27.Node node) { return PolicyAstR27.op("zscore", node); }

    public abstract static class Generator implements IdeaFamilyR27 {
        private final String id, name, idea; private final String[] kinds;
        Generator(String id, String name, String idea, String... kinds) { this.id = id; this.name = name; this.idea = idea; this.kinds = kinds; }
        public String id() { return id; } public String nameZh() { return name; } public String coreIdea() { return idea; }
        protected int position(StatsR27.SplitMix r, Context ctx) {int seed=Grow.pos(r);return ctx!=null&&ctx.research!=null?ctx.research.position(r,seed):seed;}
        protected abstract PolicyAstR27.Node program(int position, StatsR27.SplitMix r);
        public PolicySpecR27 generate(StatsR27.SplitMix r, Context ctx) {
            // In the evolution loop these slots consume all ten sites. A missing
            // comparison must never turn into an unmeasured fixed-site birth.
            if(ctx!=null&&ctx.board!=null)return ctx.board.create(r,null,null,BoardGeometryR24.law(id()));
            int tp = position(r, ctx); PolicyAstR27.Node ast = program(tp, r);
            if(ctx!=null && ctx.research!=null) ast=ctx.research.applyWindowR23(r,ast,tp);
            return Grow.spec(ast, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", ctx == null ? 0 : ctx.generation, r.state,
                    nameZh() + "：第" + tp + "位；" + ast.toString()));
        }
        public PolicySpecR27 mutate(PolicySpecR27 parent, StatsR27.SplitMix r, Context ctx) {
            if(ctx!=null&&ctx.board!=null)return BoardProgramR24.root(parent)?ctx.board.create(r,parent,null):null;
            if(BoardProgramR24.root(parent))return null;
            return Grow.swapLeaf(parent, kinds, id(), ctx == null ? 0 : ctx.generation, ctx, r);
        }
    }

    public static final class WindowDifference extends Generator {
        public WindowDifference() { super("I15", "窗口差分族", "同位置短长窗口频率偏离", "freq", "freqnb", "fdecay"); }
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            int a = r.nextInt(W.length - 1), b = a + 1 + r.nextInt(W.length - a - 1);
            return PolicyAstR27.op("sub", z(PolicyAstR27.leaf("freq", tp, W[a])), z(PolicyAstR27.leaf("freq", tp, W[b])));
        }
    }
    public static final class PositionRotation extends Generator {
        public PositionRotation() { super("I16", "位置轮换族", "以轮换位置的滞后与频率预测固定目标位置", "cross", "crosscond", "freq"); }
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            int source = (tp - 1 + 1 + r.nextInt(9)) % 10 + 1;
            return PolicyAstR27.op("add", z(PolicyAstR27.leaf("cross", source, 1 + r.nextInt(3))), z(PolicyAstR27.leaf("freq", source, W[r.nextInt(W.length)])));
        }
    }
    public static final class GapRebound extends Generator {
        public GapRebound() { super("I17", "遗漏回补族", "当前遗漏相对历史平均遗漏的偏离", "gap", "gaprank", "meangap"); }
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            return PolicyAstR27.op("sub", z(PolicyAstR27.leaf("gap", tp)), z(PolicyAstR27.leaf("meangap", tp, W[r.nextInt(W.length)])));
        }
    }
    public static final class NeighborTransition extends Generator {
        public NeighborTransition() { super("I18", "邻号转移族", "上期邻号与一阶转移的组合", "neighbor", "trans1", "trans2"); }
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            return PolicyAstR27.op("mix", 0.2 + 0.6 * r.nextDouble(), z(PolicyAstR27.leaf("neighbor", tp)), z(PolicyAstR27.leaf("trans1")));
        }
    }
    public static final class ParitySizeState extends Generator {
        public ParitySizeState() { super("I19", "奇偶大小状态族", "依据过去体制在奇偶与大小结构间切换", "oddeven", "bigsmall", "regime"); }
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            int w = W[r.nextInt(W.length)];
            return PolicyAstR27.op("if", PolicyAstR27.leaf("regime", 128), PolicyAstR27.constant(0.1),
                    z(PolicyAstR27.leaf("oddeven", tp, w)), z(PolicyAstR27.leaf("bigsmall", tp, w)));
        }
    }
    public static final class ConditionalIntersection extends Generator {
        public ConditionalIntersection() { super("I20", "条件交集族", "H_TRAIN短窗与邻位置长窗集合交集及过去体制条件", "freq", "freqnb", "regime"); }
        @Override protected int position(StatsR27.SplitMix r, Context ctx) {
            int seed = Grow.pos(r);
            if (ctx == null || ctx.evaluation == null || ctx.evaluation.split.trainTo < 128) return seed;
            EvalContextR27 eval = ctx.evaluation; int target = eval.split.trainTo;
            if(!eval.data.consecutive(target-1,127))return seed;
            int[][] shortCounts = StructureWindowR30.counts(eval.data.draws, target, 32);
            int[][] longCounts = StructureWindowR30.counts(eval.data.draws, target, 128), neighbors = new int[10][11];
            for (int p = 0; p < 10; p++) for (int n = 1; n <= 10; n++) neighbors[p][n] = longCounts[(p+9)%10][n] + longCounts[(p+1)%10][n];
            int best = seed, agreement = -1;
            for (int offset = 0; offset < 10; offset++) {
                int position = (seed - 1 + offset) % 10 + 1;
                int[] a = StructureWindowR30.top3(shortCounts, position), b = StructureWindowR30.top3(neighbors, position);
                int overlap = Integer.bitCount(BehaviorSignatureR30.mask(a[0],a[1],a[2]) & BehaviorSignatureR30.mask(b[0],b[1],b[2]));
                if (overlap > agreement) { best = position; agreement = overlap; }
            }
            return best;
        }
        @Override public PolicySpecR27 generate(StatsR27.SplitMix r,Context ctx){
            if(ctx!=null&&ctx.board!=null)return super.generate(r,ctx);
            int tp=position(r,ctx),shortIndex=r.nextInt(W.length-1);
            int longIndex=shortIndex+1+r.nextInt(W.length-shortIndex-1);
            int sw=W[shortIndex],lw=W[longIndex];
            int[] hint=ctx==null||ctx.research==null?null:ctx.research.intersectionHintR335(r,tp,sw,lw);
            // A source-bound R04 choice belongs to its original position.
            if(hint!=null){sw=hint[0];lw=hint[1];}
            else if(ctx!=null&&ctx.evaluation!=null){
                int[] choice=IntersectionSupportR24.supported(ctx,tp,shortIndex,longIndex);
                tp=choice[0];sw=choice[1];lw=choice[2];
            }
            return SetIntersectionPolicyR30.conditional(tp,sw,lw,IdeaFamilyR27.meta(id(),"GENERATE",
                    ctx==null?0:ctx.generation,r.state,
                    "Predeclared long-source-window repeat condition and exact short/neighbor K3 intersection; explicit abstention without fill"));
        }
        @Override public PolicySpecR27 mutate(PolicySpecR27 parent,StatsR27.SplitMix r,Context ctx){
            if(ctx!=null&&ctx.board!=null||BoardProgramR24.root(parent))return super.mutate(parent,r,ctx);
            PolicySpecR27 fresh=generate(r,ctx);return fresh.withMeta(new PolicySpecR27.Meta(id(),"SET_CONDITION_SOURCE",java.util.Collections.singletonList(parent.policyHash()),ctx==null?0:ctx.generation,r.state,"New conditional set identity, independent confirmation required"));}
        protected PolicyAstR27.Node program(int tp, StatsR27.SplitMix r) {
            PolicyAstR27.Node intersect = PolicyAstR27.op("min", z(PolicyAstR27.leaf("freq", tp, 32)), z(PolicyAstR27.leaf("freqnb", tp, 128)));
            return PolicyAstR27.op("if", PolicyAstR27.leaf("regime", 128), PolicyAstR27.constant(0.1), intersect, z(PolicyAstR27.leaf("freq", tp, 128)));
        }
    }
}
