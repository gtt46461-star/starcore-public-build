package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionDriftR24.Block;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;

/**
 * A second clock for a policy whose adjacent action windows look stable.
 * Use all four equal duration quarters of the pre-assigned SELECT range.
 * Neither the last ticket nor a winning streak defines its boundaries.
 * The evidence can fund a research question only. It cannot be a fit,
 * a promotion or a settlement. Gaps are counted, never filled with misses.
 */
final class OrdinalDriftR24 {
    static final String ABI="R24_ISSUE_QUARTERS_1";
    final long first;
    final int span,acts,hits;
    final Block[] part;
    final int[] rows;
    final String kind;
    private static int n(List<?> a,int i){return MatrixReceiptR24.n(a,i);}
    private int edge(int i){return (i*span+3)/4;}
    private int width(int i){return edge(i+1)-edge(i);}
    private boolean supported(int i){
        Block b=part[i];int length=width(i);
        return b.actions>=24&&b.issued*2>=length&&b.actions*100>=15*length;
    }
    // A real change of >=3 points in the selected fraction, explained by
    // one component in BOTH disjoint comparisons. Use exact cross products
    // even when action counts differ. Allow either direction of movement.
    static int source(Block x,Block y){
        long move=(long)y.correct*x.actions-(long)x.correct*y.actions;
        long selected=(long)x.actions*y.actions;
        if(100L*Math.abs(move)<3L*selected)return 0;
        long all=(long)y.hits*x.issued-(long)x.hits*y.issued;
        long contrast=2L*all*selected-move*x.issued*y.issued;
        if(contrast==0)return 0;
        if((contrast>0)==(move>0))return 1;
        return x.issued>x.actions&&y.issued>y.actions?-1:0;
    }
    private OrdinalDriftR24(long start,int length,Block[] b,int[] sizes){
        first=start;span=length;part=b;rows=sizes;
        int count=0,total=0;
        for(Block a:b){count+=a.actions;total+=a.correct;}
        acts=count;hits=total;
        int u=source(b[0],b[1]),v=source(b[2],b[3]);
        kind=u==v&&u!=0?(u>0?"RANK":"TIMING"):"UNRESOLVED";
    }
    private boolean repeated(){
        for(int j=0;j<4;j++)if(!supported(j))return false;
        for(int j=0;j<4;j+=2){
            Block x=part[j],y=part[j+1];
            long move=(long)y.correct*x.actions-(long)x.correct*y.actions;
            if(100L*Math.abs(move)<3L*x.actions*y.actions)return false;
        }
        return true;
    }
    private void validate(){
        check(span>=2*WIDTH&&span<=20000&&acts>=2*WIDTH&&acts<=10000&&tier(hits,acts)>=MIN);
        int last=0,observed=0;
        for(int j=0;j<4;j++){
            Block b=part[j];int size=rows[j];
            b.verify(b.actions);
            check(b.begin>=last&&b.end-b.begin<=size&&size<=width(j)
                    &&b.issued<=size&&b.issued>=b.actions);
            last=b.end;observed+=size;
        }
        check(observed<=10000&&repeated());
    }
    List<Object> values(){
        var groups=new ArrayList<Object>();
        for(int i=0;i<4;i++)groups.add(Arrays.asList(rows[i],part[i].values()));
        return Arrays.asList(ABI,first,span,acts,hits,groups,kind);
    }
    static OrdinalDriftR24 read(Object raw){
        var v=list(raw,7);same(ABI,v.get(0));
        check(v.get(1) instanceof Long||v.get(1) instanceof Integer);
        long first=((Number)v.get(1)).longValue();
        check(first>=-(1L<<45)&&first<(1L<<45));
        var groups=list(v.get(5),4);Block[] b=new Block[4];int[] sizes=new int[4];
        for(int j=0;j<4;j++){
            var g=list(groups.get(j),2);sizes[j]=n(g,0);
            var block=list(g.get(1),6);b[j]=Block.read(block,n(block,4));
        }
        OrdinalDriftR24 o=new OrdinalDriftR24(first,n(v,2),b,sizes);
        o.validate();same(o.values(),raw);return o;
    }
    static OrdinalDriftR24 inspect(EvalContextR27 c,ReplayEvaluatorR27.Trace tr,int acts,int hits){
        return inspect(c.data,c.split.selectFrom,c.split.selectTo,tr,acts,hits);
    }
    static OrdinalDriftR24 inspect(ReplayDatasetR27 data,int from,int to,ReplayEvaluatorR27.Trace tr,int acts,int hits){
        if(data==null||from<0||to>data.size()||to-from<2*WIDTH||tr.from>from||tr.to<to
                ||acts<2*WIDTH||tier(hits,acts)<MIN)return null;
        long[] ord=data.ordinals;long first=ord[from],last=ord[to-1];
        if(first<-(1L<<45)||first>=(1L<<45)||last<first||last>=first+20000)return null;
        int span=(int)(last-first)+1;
        if(span<2*WIDTH||span<to-from)return null;
        var groups=new Block[4];Arrays.setAll(groups,k->new Block());int[] sizes=new int[4];
        for(int t=to-1;t>=from;t--){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(ord[t]<first||ord[t]>last||t+1<to&&ord[t]>=ord[t+1])return null;
            int j=(int)((ord[t]-first)*4/span);
            sizes[j]++;
            if(tr.skipped[t]||!RankRepairR24.known(data,t,to))continue;
            groups[j].see(t,tr.act[t],tr.hit[t]);
        }
        OrdinalDriftR24 o=new OrdinalDriftR24(first,span,groups,sizes);
        if(acts!=o.acts||hits!=o.hits||!o.repeated())return null;
        o.validate();return o;
    }
    void describe(StringBuilder out){
        out.append("\n按开奖时间复核 · 历史 ").append(span).append(" 期，总命中 ")
                .append(hits).append('/').append(acts).append("，等出手量分段通过，按时间分段有波动");
        for(int j=0;j<4;j++){
            Block b=part[j];int w=width(j);
            out.append(String.format(Locale.ROOT,
                    "\n第 %d–%d 期 · 命中 %d/%d（%.2f%%），出手覆盖 %.2f%%，所有可评三号 %d/%d，观望 %d，未评分 %d，缺期 %d",
                    edge(j)+1,edge(j+1),b.correct,b.actions,100.*b.selected(),100.*b.actions/w,
                    b.hits,b.issued,b.issued-b.actions,rows[j]-b.issued,w-rows[j]));
        }
        out.append("。前两段与后两段分别比较，胜率变化均至少 3 个百分点");
    }
}
