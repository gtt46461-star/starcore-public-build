package com.ethk3.novaonepro.strategyv2;

/** The formula visible in statistics must be the same executable object
 * that generated the forecast. Display labels never define a family. */
public final class FormulaDescriptionR24 {
    public final String policy,idea,strategy,expression,recipe,mechanism,operator,origin,caption,learning;
    public final int position;
    /** Number of consecutive visible permutations needed at prediction.
     * This is neither the training sample count nor the longest memory. */
    public final int contextLength;
    public String mechanismTitle(){
        int sep=caption.indexOf(" · ");
        return board&&sep>0?caption.substring(0,sep):caption;
    }
    public String timeBasis(){
        if(!board)return "";
        if(scalePath)return "至少连续 "+contextLength+" 期可见。按实际期号回看 10、100、1,000 和 4,096 期，缺口两侧各自连续的三期都可用。"
                +"\n通过全部十个中间位置，对比近期和前段的整盘迁移。开奖后同时评估原始与修正预测，只有过去的改善超过误差波动才采用修正。";
        if(journey)return "至少连续 "+contextLength+" 期可见。每三期跟踪十个号码在各位置的两次完整移动。\n10、100、1,000、4,096 期滑动窗口分别比较去向、先后次序、同步移动和后续迁移。缺期不跨接，按已开奖样本学习。";
        return "输入需连续 "+contextLength+" 期 · 映射间隔只用于定位历史排列。"
                +"\n学习按 10、100、1000、4096 期四个时间尺度更新。尺度不等于已有样本数。";
    }
    public final boolean board,choice,renewal,journey,scalePath,motion;
    public String site(){return board?"十位联选":"第 "+position+" 位";}
    public final boolean substantive,learnedPermutation,pathWindow,responseWindow,assignmentWindow,kernelWindow,pairedWindow;
    private FormulaDescriptionR24(PolicySpecR27 p) {
        policy=p.policyHash();
        if(!BoardProgramR24.contract(p))throw new IllegalArgumentException("FORMULA_TARGET");
        board=BoardProgramR24.root(p);
        journey=board&&BoardJourneyR24.arms(p.ast)>0;
        scalePath=board&&BoardScalePathR24.armsWithPath(p.ast)>0;
        motion=board&&!BoardBlendR24.blend(p.ast)&&BoardMotionTreeR24.member(p.ast);
        choice=board&&!BoardBlendR24.blend(p.ast)&&BoardChoiceR24.member(p.ast);
        renewal=board&&!BoardBlendR24.blend(p.ast)&&BoardEpochR24.member(p.ast);
        contextLength=board?BoardProgramR24.need(p.ast):0;
        position=p.position;pathWindow=ForecastWindowR24.tracked(p.ast);
        pairedWindow=ActionSetR24.PAIRED.equals(p.ast.op);
        kernelWindow=ActionSetR24.RELATION.equals(p.ast.op);
        assignmentWindow=ActionSetR24.ASSIGN.equals(p.ast.op);
        responseWindow=ActionSetR24.RESPONSE.equals(p.ast.op);
        FormulaMechanismR24 m=new FormulaMechanismR24(p);
        substantive=m.substantive;
        idea=m.idea;strategy=m.strategy;
        mechanism=m.relation;
        boolean learned=false;
        for(PolicyAstR27.Node n:PolicyAstR27.nodes(p.ast)) learned|=PermutationWordR24.supports(n.op)||OrbitSpectrumR24.kind(n.op)||SubsetTransportR24.kind(n.op);
        learnedPermutation=learned;
        expression=p.ast.toString();
        String detail=CouplingGrowthR24.describe(p);
        learning=learning(p,detail);
        String description=method(p);
        caption=title(p,detail,description);
        recipe=explain(detail,description,learning)+(p.program==null?"":" · 选择条件 "+p.program.describe());
        origin=p.meta==null?"":p.meta.idea;
        operator=p.meta==null?"":p.meta.operator;
    }
    // Display actual operators and their time scales. A decay constant
    // does not imply that many rows were available on this phone.
    static String windows(PolicyAstR27.Node root){
        if(BoardBlendR24.contested(root))return "每期比较两位父公式、分布融合和等权对照。按已揭晓的三个号码命中差与十位整体表现择优，近期出现反向证据时回退。每期最多保留一个位置。";
        if(BoardBlendR24.blend(root))return BoardBlendR24.fixed(root)?"两个十位模型各占一半，仅供配对对照。":
                "两个模型独立学习十位分配，根据先前预测的误差和分歧逐期更新融合比例。合成后统一选一位，和双亲及等权对照比较。";
        if(BoardProgramR24.kind(root.op))return (PermutationCreditR24.root(root)?
                "每期十位联选。开奖后固定其余七位，比较每组三位的合法号码分配。相同命中数下无法换位的组合不计优势。整盘只更新一次，四窗学习与原位同日比较，保留原出号日期。":SiteContrastR24.root(root)?
                "先扣除各位置平常的评分，再比较本期的变化和号码竞争。基准按 10、100、1000、4096 期半衰期更新。开奖后用全部十位学习，降低近期失效窗口的影响。保留原出号日期，两个位置都过线、短期和长期都支持才换位。":BoardMatchedR24.root(root)?
                "沿用父公式的信号日期。比较十位之间相互占用候选号码的概率和经第三位传递的影响。只有同时过线且长短期都支持，才在当期换位。":BoardSignalR24.member(root)?
                "同日条件选位。先看原选位能否产生信号，再比较同时过线的位置。开奖后按十位中实际命中的位置组合学习。短期和长期都支持才换位。":BoardRoutingR24.member(root)?
                "逐期比较十位的相对次序、联合次序和整盘结构变化。对照原选位，只有两种选择命中结果不同时才调整优先级。":"")+
                (BoardInnovationR24.member(root)?"每期先算十个位置与十个号码的联合分配。开奖后把实际分配减去原预测，分 10、100、1000、4096 期半衰期累积误差。学习误差怎样在位置间、号码间传递，再联合重算一百格。":"")+
                (BoardCohortR24.member(root)?"比较整盘 45 对、120 组三位的迁移，扣掉较低阶关系。分别在 10、100、1000、4096 期半衰期上学习，同时比较十位，逐期按开奖修正。":"")+
                (BoardMotifR24.member(root)?"把十位与各号码的来路沿两条历史路径展开，比较四至六个节点怎样交汇。扣掉号码互斥和上一级共有的影响，按已开奖的整盘误差更新 10、100、1000、4096 期四个尺度。":"")+
                (BoardContrastR24.member(root)?"用 10、100、1000、4096 期半衰期学习十位关系。比较两个位置互换号码的差异，联合判断 100 个配对。开奖后按当期留存的网络状态学习，各窗口按贡献调整权重。":"")+
                (BoardNeuralR24.member(root)?"同时读取同一期、同一版本的十行模型概率。结合四个时间尺度的迁移矩阵，计算一组号码不重复的联合分配。缺少任一行时暂停本期预测。":"")+
                (BoardOrderR24.OP.equals(BoardPreferenceR24.base(root))?
                        "比较号码在本位的次序、各位置对同一号码的竞争，以及四个时间尺度间的变化。联合计算十个号码不重复的分配，揭晓后按整盘误差学习。先核对整盘分配能否优于等可能对照，逐期比较换位建议与原选，历史结果支持换位且近期没有转差时才采纳。":"")+
                BoardSpectrumR24.detail(BoardPreferenceR24.base(root))+
                BoardProcessR24.detail(BoardPreferenceR24.base(root))+
                (BoardMotionTreeR24.scalar(root)?BoardMotionTreeR24.DETAIL:"")+
                (BoardInteractionR24.member(root)?BoardInteractionR24.DETAIL:"")+
                BoardSequenceR24.explanation(BoardPreferenceR24.base(root))+
                BoardAdaptiveR24.detail(BoardPreferenceR24.base(root))+
                (BoardAdaptiveR24.supports(BoardPreferenceR24.base(root))?
                        "每位分别根据已揭晓的误差调整快慢模型占比，证据少时共享整体估计。":"")+
                (BoardPreferenceR24.OP.equals(root.op)?"每期比较十位候选的相对命中差，按已揭晓的反馈学习选位。未选九位不计出手。":"")+
                (BoardProgramR24.EXCHANGE.equals(BoardPreferenceR24.base(root))?"两层隐藏网络学习实际排列与 45 种两两换位的差异。":
                BoardProgramR24.COMPATIBLE.equals(BoardPreferenceR24.base(root))?"比较两项分配在历史中的共同出现与独立预期，排除重复占位。":"")+
                "逐期更新十个位置与十个号码的关联 · 学习尺度 10、100、1000、4096 期。"+
                "每期按已到结果更新权重，结合三号合计概率、分歧和过往高估选一位，最高分并列时跳过。";
        boolean matrix=false,credit=false,stream=false,group=SubsetTransportR24.present(root);
        for(var n:PolicyAstR27.nodes(root)){
            stream|=ReceiptStreamR24.kind(n.op);
            matrix|=ReceiptMatrixR24.ORBIT.equals(n.op)||ReceiptMatrixR24.TRANSITION.equals(n.op);
            credit|=SlateCreditR24.OP.equals(n.op);
        }
        if(!matrix&&!stream&&!credit&&!group)return "";
        StringBuilder s=new StringBuilder("学习尺度（实际期数取决于已到数据）");
        if(group)s.append("\n联合迁移 · 先估计整组号码的来源，再在组内分配。反馈权重每 10、100、1000、4096 期分别减半，组内证据不足时均分。");
        if(matrix)s.append("\n转移或循环矩阵 · 权重每 8、64、512、4096 期分别减半。按真实间隔学习，迟到记录从收到后才生效。");
        if(stream)s.append("\n双路学习 · 比较完整记录和近期连续记录，按 10、100、1000 期三档速度调整比重。");
        if(RankPartitionR24.present(root))s.append("\n分组校准 · 保留拟合时的分差，先估计原前三名合计命中概率，再在两组内按来源排序学习归属。反馈按 10、100、1000、4096 期减半。");
        if(credit)s.append("\n前三名分歧 · 区分共同入选、拟合独有、等权独有和都未入选，回报权重分别按 10、100、1000 期减半。");
        return s.toString();
    }
    private static String learning(PolicySpecR27 p,String detail){
        String s=windows(p.ast);
        if(detail.isEmpty()||p.meta==null)return s;
        // The annotation describes the origin, not executable inputs.
        String marker=" · 选轴窗口 ";
        int i=p.meta.reason.indexOf(marker);
        if(i<0)return s;
        int b=i+marker.length(),end=p.meta.reason.indexOf(" 期",b);
        if(end<=b||end-b>40)return s;
        String lengths=p.meta.reason.substring(b,end);
        int prior=0;
        for(String v:lengths.split("、",-1)){
            int found=-1;
            for(int w:CouplingAxesR24.WIDTH)if(v.equals(Integer.toString(w)))found=w;
            if(found<=prior)return s;
            prior=found;
        }
        return "生成记录 · 选取来源使用 "+lengths+" 期窗口"+(s.isEmpty()?"":"\n"+s);
    }
    private static String explain(String detail,String description,String learning){
        return (detail.isEmpty()?"":detail+"\n")+(learning.isEmpty()?"":learning+"\n")+description;
    }
    private static String method(PolicySpecR27 p){
        if(BoardProgramR24.root(p))return BoardProgramR24.explain(p.ast);
        if(!SubsetTransportR24.kind(p.ast.op))return PolicyAstR27.describe(p.ast);
        return SubsetTransportR24.describe(p.ast,p.position)+"\n"+
                (SubsetTransportR24.PAIR.equals(p.ast.op)?"从条件关系扣除单位置效应。":"从条件关系扣除单位置和两两效应。")+
                "用前两期还原当前迁移，跨期学习组合。组内分配按目标、循环和有向路径拟合，连续输给均分时重新学习。";
    }
    static String training(PolicySpecR27 p){
        String detail=CouplingGrowthR24.describe(p);
        return explain(detail,method(p),learning(p,detail));
    }
    private static String title(PolicySpecR27 p,String link,String text){
        if(BoardProgramR24.root(p))return BoardProgramR24.explain(p.ast).substring("十位联选 · ".length());
        if(!link.isEmpty()){
            String method=RankPartitionR24.OP.equals(p.ast.op)?"分组校准":SlateCreditR24.OP.equals(p.ast.op)?"分歧学习":
                    "I02".equals(p.meta.idea)?"逐对排序":"十类分布";
            return method+" · "+link.substring(link.indexOf('·')+1).trim();
        }
        if(SubsetTransportR24.kind(p.ast.op))return SubsetTransportR24.describe(p.ast,p.position);
        if(RankPartitionR24.OP.equals(p.ast.op))return "分组校准与成员重排";
        if(SlateCreditR24.OP.equals(p.ast.op))return "前三名分歧学习";
        return text.length()<=24?text:text.substring(0,24)+"…";
    }
    public static FormulaDescriptionR24 read(String policy,String original) {
        if(policy==null||original==null||original.length()>65536)throw new IllegalArgumentException("FORMULA_SIZE");
        PolicySpecR27 spec=PolicySpecR27.parse(original);
        if(!policy.equals(spec.policyHash()))throw new IllegalArgumentException("FORMULA_IDENTITY");
        return new FormulaDescriptionR24(spec);
    }
}
