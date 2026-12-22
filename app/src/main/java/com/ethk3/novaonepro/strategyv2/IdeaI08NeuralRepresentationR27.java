package com.ethk3.novaonepro.strategyv2;

/** R27-023 I08 神经表示族: 让网络/家族模型自己学特征. */
public final class IdeaI08NeuralRepresentationR27 implements IdeaFamilyR27 {
    // A legacy R26 kernel is a comparison proposal. Every new neural
    // consumer is an entire assignment, including after mutation.
    static final String[] KINDS = {"family"};
    // Use a paid, native board slot for a history-trained model even
    // before there is an archived external network in H_TRAIN.
    static String jointSlot(int slot,int ordinary,int generation){
        if(slot==1)return ordinary==2&&(generation&1)==1?BoardProgramR24.EXCHANGE:BoardContrastR24.OP;
        return slot==2?BoardProgramR24.EXCHANGE:null;
    }
    public String id() { return "I08"; }
    public String nameZh() { return "神经表示族"; }
    public String coreIdea() { return "让网络/家族模型自己学特征"; }
    static int gen(IdeaFamilyR27.Context ctx) { return ctx == null ? 0 : ctx.generation; }
    public PolicySpecR27 generate(StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(ctx!=null&&ctx.board!=null){
            // Keep an actual archived network when its early training and
            // both disjoint validation intervals can be replayed. One
            // publication, a partial field and a future model cannot do so.
            // The native contrast network has its own evidence and inputs.
            if(BoardNeuralR24.available(ctx)){
                var trained=ctx.board.create(r,null,null,BoardNeuralR24.OP);
                if(trained!=null)return trained;
            }
            return ctx.board.create(r,null,null,BoardContrastR24.OP);
        }
        // Standalone legacy comparisons do not own the board training ledger.
        int tp = IdeaFamilyR27.Grow.pos(r);
        if(BoardNeuralR24.available(ctx)&&r.chance(.5)){
            // One canonical seed, never ten differently labelled copies.
            // It still has to pass exactly the same replay and birth gate.
            return BoardProgramR24.policy(PolicyAstR27.leaf(BoardNeuralR24.OP,0,0),
                    IdeaFamilyR27.meta(id(),"GENERATE",gen(ctx),r.state,"AtomNet 十位联合分配 · 四尺度原始路径，待独立筛选"));
        }
        PolicyAstR27.Node ast = PolicyAstR27.op("zscore", IdeaFamilyR27.Grow.leaf("family",tp,r));
        if (r.chance(0.4)) ast = PolicyAstR27.op("ema", IdeaFamilyR27.Grow.round(0.1 + 0.8 * r.nextDouble()), ast);
        return IdeaFamilyR27.Grow.spec(ast, tp, r, IdeaFamilyR27.meta(id(), "GENERATE", gen(ctx), r.state, "R26 家族核参考 · 未调用 AtomNet"));
    }
    public PolicySpecR27 mutate(PolicySpecR27 p, StatsR27.SplitMix r, IdeaFamilyR27.Context ctx) {
        if(BoardProgramR24.root(p))return ctx==null||ctx.board==null?null:ctx.board.create(r,p,null);
        return IdeaFamilyR27.Grow.swapLeaf(p,KINDS,id(),gen(ctx),ctx,r);
    }
}
