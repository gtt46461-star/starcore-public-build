package com.ethk3.novaonepro.strategyv2;

import java.util.Locale;

/** Immutable display copy of a pre-draw board that survived the owner,
 * timestamp and selected probability checks. No inference here. */
public final class BoardReceiptR24 {
    public final String issue;
    private final long ordinal;
    public final int position,feedback,actual;
    public final boolean acted,settled,hit;
    private final double[] values,score,scale;
    private final int[] selected,permutation;
    private final BoardReferenceR24 reference;
    private final BoardChoiceProofR24 contrast;
    private final BoardTreeProofR24 motion;
    private final boolean treeExpected;
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){
        this(board,fact,board.reference);
    }
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier){
        this(board,fact,earlier,board.comparison);
    }
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier,
                    BoardChoiceProofR24 frozen){
        this(board,fact,earlier,frozen,board.tree,board.tree!=null);
    }
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact,BoardReferenceR24 earlier,
                    BoardChoiceProofR24 frozen,BoardTreeProofR24 tree,boolean expected){
        contrast=frozen;motion=tree;treeExpected=expected;
        reference=earlier!=null&&earlier.valid(board.selected)?earlier:null;
        ordinal=board.ordinal;issue=fact.issue;position=board.selected;feedback=board.settled;
        scale=board.mixture.clone();values=board.values.clone();score=board.merit.clone();selected=board.masks.clone();
        acted=fact.acted;settled="VERIFIED".equals(fact.status);
        permutation=fact.opened();
        if(settled&&(permutation==null||permutation[position-1]!=fact.actual))throw new IllegalArgumentException("R24_FIELD_OPEN");
        actual=settled?fact.actual:0;hit=settled&&acted&&fact.hit==1;
    }
    /** Compare only the scores in the sealed predraw original. Never use a
     * revealed outcome, a current model or a freshly recomputed alternative.
     * Equal non-leading scores are shown in physical order for readability. */
    public int[] ranking(){
        int[] order=new int[10];
        for(int i=0;i<10;i++){
            int j=i;
            while(j>0&&score[order[j-1]]<score[i]){
                order[j]=order[j-1];j--;
            }
            order[j]=i;
        }
        return order;
    }
    private double total(int row){return BoardFieldR24.mass(values,10*row,selected[row]);}
    public String margin(){
        int[] order=ranking();
        int winner=order[0],second=order[1];
        if(winner!=position-1||!Double.isFinite(score[winner])||!(score[winner]-score[second]>1e-12))
            return "无法核实原选评分";
        double diff=score[winner]-score[second];
        String delta=diff<.0001?"不足 0.0001":String.format(Locale.ROOT,"%.4f",diff);
        int top=0;
        for(int i=1;i<10;i++)if(total(i)>total(top))top=i;
        String why=total(top)-total(winner)>1e-12?
                "有其他位置的三号概率和更高":"三号概率和也居首";
        return "十位已评分 · 领先次高 "+delta+"\n"+why+"，按最终评分选位";
    }
    public String rankingLine(int row){
        boolean restricted=reference!=null&&reference.kind==BoardReferenceR24.SIGNAL;
        String note=restricted?((reference.admissible&(1<<row))!=0?" · 过线":" · 未过线"):"";
        return String.format(Locale.ROOT,"第 %d 位    %s%s%s\n评分 %+.5f    三号概率和 %.2f%%",
                row+1,members(row),row+1==position?" · 原选":"",note,score[row],100.*total(row));
    }
    /** Values copied from the frozen prediction, before this result.
     * A timeline must not average them using the later hit or skip. */
    public double horizonWeight(int index){
        if(index<0||index>=4||scale.length!=4)throw new IllegalArgumentException("R24_SCALE_RANGE");
        return scale[index];
    }
    public String weights(){return weights(false);}
    public String weights(boolean renewal){
        var text=new StringBuilder(renewal?"分段半衰期权重":"当期学习权重");
        for(int h=0;h<scale.length;h++){
            double pct=100.*scale[h];
            text.append(h%2==0?'\n':"      ").append(BoardFieldR24.SPANS[h]).append(" 期    ")
                    .append(pct<.05?"<0.05%":String.format(Locale.ROOT,"%.1f%%",pct));
        }
        if(motion!=null)text.append("\n\n").append(motion.path());
        return text.toString();
    }
    public double probability(int row,int value){return values[row*10+value];}
    public boolean included(int row,int value){return (selected[row]&(1<<value))!=0;}
    public String members(int row){
        StringBuilder out=new StringBuilder();
        for(int j=0;j<10;j++)if(included(row,j)){
            if(out.length()!=0)out.append(" / ");
            out.append(j+1);
        }
        return out.toString();
    }
    public int opened(int row){return permutation==null?0:permutation[row];}
    public boolean paired(){return contrast!=null;}
    public String pairedSets(boolean reveal){
        if(contrast==null)return "本期没有可核实的改组前原件。";
        return contrast.selected(position-1,reveal&&settled?actual:0,selected[position-1]);
    }
    public String pairedDetail(boolean reveal){
        return contrast==null?"":contrast.detail(position-1,selected,reveal&&settled?permutation:null);
    }
    public String prior(){
        String note=motion!=null?"\n"+motion.headline(position,selected):
                treeExpected?"\n本期缺少可核实的条件树记录。":"";
        if(reference==null)return note;
        String role=reference.kind==BoardReferenceR24.SIGNAL?"同日比较":
                reference.kind==BoardReferenceR24.ROLE?"次序比较":
                reference.kind==BoardReferenceR24.ORDER?"校正前":"配对前";
        return note+"\n"+role+"    "+(reference.prior==position?"保留第 "+position+" 位":
                "第 "+reference.prior+" 位 → 第 "+position+" 位")+
                (reference.kind==BoardReferenceR24.SIGNAL?"    同时过线 "+Integer.bitCount(reference.admissible)+" 位":"");
    }
    /** Restrict to verified signals with an actual sealed alternative.
     * Include retained sites in both denominators. An exact comparison
     * always uses the same result date and candidate masks for both sides.
     */
    public static String changes(java.util.List<BoardReceiptR24> list){
        int all=0,n=0,before=0,after=0,switched=0,saved=0,lost=0,both=0;
        var seen=new java.util.HashSet<Long>();
        for(var b:list){
            if(!b.settled||!b.acted)continue;
            if(!seen.add(b.ordinal))return "期次重复，暂停对照";
            all++;
            if(b.reference==null)continue;
            int j=b.reference.prior-1;
            boolean original=b.included(j,b.opened(j)-1);
            n++;
            if(original)before++;
            if(b.hit)after++;
            if(b.position==j+1)continue;
            switched++;
            if(!original&&b.hit)saved++;
            if(original&&!b.hit)lost++;
            if(original&&b.hit)both++;
        }
        if(n==0)return all==0?"暂无已结信号":"本页 "+all+" 次已结信号没有换位前原件";
        return String.format(Locale.ROOT,"同一期换位对照    %d/%d 次有原件\n"+
                "调整前 %d/%d    %.2f%%\n最终选择 %d/%d    %.2f%%    %+.2f 点\n"+
                "保留 %d 次    换位 %d 次\n挽回 %d    丢失 %d    同中 %d    同失 %d",
                n,all,before,n,100.*before/n,after,n,100.*after/n,100.*(after-before)/n,
                n-switched,switched,saved,lost,both,switched-saved-lost-both);
    }
    public String comparison(){
        if(!settled)return "开奖后核对原选与其余位置";
        int n=0;
        for(int i=0;i<10;i++)if(included(i,opened(i)-1))n++;
        String text="十位中有 "+n+" 位的候选包含对应开奖号";
        if(reference==null||!acted||reference.prior==position)return text;
        int j=reference.prior-1;
        return text+"\n换位前第 "+(j+1)+" 位"+(included(j,opened(j)-1)?"命中":"未中")+"，仅作对照";
    }
    /** Every issue has equal weight. Non-actions contribute to the diagnostic
     * denominators only. No alternative action, trade or monetary amount. */
    public static String account(java.util.List<BoardReceiptR24> list){
        int n=0,all=0,chosen=0,acts=0,hits=0;
        for(var b:list){
            if(!b.settled)continue;
            n++;
            for(int i=0;i<10;i++)if(b.included(i,b.opened(i)-1))all++;
            if(b.included(b.position-1,b.actual-1))chosen++;
            if(b.acted){acts++;if(b.hit)hits++;}
        }
        if(n==0)return "本页尚无核实开奖的联选原件";
        double baseline=10.*all/n,raw=100.*chosen/n;
        String summary=String.format(Locale.ROOT,
                "已核实 %d 期    十位平均 %.2f%%\n原选位置 %d/%d    %.2f%%    %+.2f 点",
                n,baseline,chosen,n,raw,raw-baseline);
        if(acts==0)return summary+"\n全部跳过，暂无出手样本";
        return summary+String.format(Locale.ROOT,
                "\n按规则出手 %d/%d    %.2f%%    %+.2f 点",hits,acts,100.*hits/acts,100.*hits/acts-raw);
    }
    /** One verified original per issue, in the immutable order returned by
     * the ledger. Signals without a result and deliberate abstentions never
     * enter a hit-rate denominator. Other nine rows are diagnostics only. */
    public static final class Positions {
        public final int distinct,changes,signals,hits,waiting,abstained;
        private final int[] count=new int[10],active=new int[10],won=new int[10],pending=new int[10];
        private Positions(java.util.List<BoardReceiptR24> list){
            int n=0,prior=0,switched=0,total=0,wins=0,open=0,skip=0;
            var seen=new java.util.HashSet<Long>();
            for(var b:list){
                int i=b.position-1;
                if(i<0||i>=10||!seen.add(b.ordinal))
                    throw new IllegalArgumentException("R24_BOARD_DUPLICATE_OR_SITE");
                if(count[i]++==0)n++;
                if(prior!=0&&prior!=b.position)switched++;
                prior=b.position;
                if(!b.acted){skip++;continue;}
                if(!b.settled){pending[i]++;open++;continue;}
                active[i]++;total++;
                if(b.hit){won[i]++;wins++;}
            }
            distinct=n;changes=switched;signals=total;hits=wins;waiting=open;abstained=skip;
        }
        public int forecasts(int row){return count[row];}
        public int actions(int row){return active[row];}
        public int wins(int row){return won[row];}
        public int waiting(int row){return pending[row];}
        public String summary(){
            return "本页原选覆盖 "+distinct+"/10 位    相邻记录换位 "+changes+" 次"+
                    "\n已结信号 "+signals+"    命中 "+hits+"    待结 "+waiting+"    跳过 "+abstained;
        }
    }
    public static Positions positions(java.util.List<BoardReceiptR24> list){return new Positions(list);}
    private static final class Half {
        int issues,signals,hits,covered;
        void add(BoardReceiptR24 b){
            issues++;
            if(!b.acted)return;
            signals++;if(b.hit)hits++;
            for(int i=0;i<10;i++)if(b.included(i,b.opened(i)-1))covered++;
        }
        double rate(){return 100.*hits/signals;}
        double board(){return 10.*covered/signals;}
        String describe(String title){
            String text=title+" "+issues+" 期";
            if(signals==0)return text+"    无已结信号";
            return text+String.format(Locale.ROOT,"    %d/%d    %.2f%%\n十位平均 %.2f%%    选位差 %+.2f 点",
                    hits,signals,rate(),board(),rate()-board());
        }
    }
    /** Fixed calendar split on verified issues, then measure the entire
     * field only on the exact signal dates in each half. No future edit,
     * replacement exposure, pending draw or estimated outcome. */
    public static String contrast(java.util.List<BoardReceiptR24> list){
        var ordered=new java.util.ArrayList<BoardReceiptR24>();
        for(var b:list)if(b.settled)ordered.add(b);
        ordered.sort(java.util.Comparator.comparingLong(b->b.ordinal));
        var early=new Half();var late=new Half();
        if(ordered.size()<2)return "至少需要两期已核实的十位原件";
        for(int i=0;i<ordered.size();i++){
            var x=ordered.get(i);
            if(i!=0&&x.ordinal==ordered.get(i-1).ordinal)return "期次重复，暂不比较";
            (i<ordered.size()/2?early:late).add(x);
        }
        String text=early.describe("前段")+"\n\n"+late.describe("后段");
        if(early.signals==0||late.signals==0)return text+"\n\n一段无信号，暂无差值";
        double hit=late.rate()-early.rate(),field=late.board()-early.board();
        return text+String.format(Locale.ROOT,
                "\n\n原选命中率变化 %+.2f 点\n同期十位平均变化 %+.2f 点\n选位差变化 %+.2f 点",hit,field,hit-field);
    }
    public String state(){
        if(!settled)return acted?"已冻结 · 待结算":"已跳过 · 待开奖";
        return "开出 "+actual+(acted?(hit?" · 命中":" · 未中"):" · 原定跳过，不记盈亏");
    }
    public String describe(int row){
        return "第 "+(row+1)+" 位  "+members(row)+(row+1==position?"   已选":"   未选")+
                String.format(Locale.ROOT,"\n三号概率和 %.2f%%    选位评分 %+.4f",
                        100.*BoardFieldR24.mass(values,row*10,selected[row]),score[row])+
                (motion==null?"":motion.row(row,selected[row]));
    }
}
