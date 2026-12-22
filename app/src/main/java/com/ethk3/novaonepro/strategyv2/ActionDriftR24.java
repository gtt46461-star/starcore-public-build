package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;

/**
 * Route a failed adjacent-window comparison to the next research question.
 * On the same time interval, hit rate on actions is the hit rate on all
 * issued triples plus the selection difference. Subtract the two identities
 * to separate a change in ranking from a change in where the rule acts.
 * The result is accounting, not a causal attribution or a new win.
 *
 * Every candidate has already seen SELECT. Only a question and its source
 * can cross generations, never fitted parameters or a confirmation score.
 */
final class ActionDriftR24 {
    static final String KEY="actionDriftR24";
    static final class Block {
        int begin,end,issued,hits,actions,correct;
        void see(int t,boolean act,int hit){
            check(t>=0&&(hit==0||hit==1));
            if(issued==0)end=t+1;
            begin=t;issued++;hits+=hit;
            if(act){actions++;correct+=hit;}
        }
        double all(){return hits/(double)issued;}
        double selected(){return correct/(double)actions;}
        List<Integer> values(){return Arrays.asList(begin,end,issued,hits,actions,correct);}
        void verify(int width){
            check(end>begin&&end<=10000&&issued<=end-begin&&actions==width&&actions<=issued
                    &&correct<=actions&&correct<=hits&&hits-correct<=issued-actions);
        }
        static Block read(Object raw,int width){
            var v=list(raw,6);var b=new Block();
            b.begin=MatrixReceiptR24.n(v,0);b.end=MatrixReceiptR24.n(v,1);
            b.issued=MatrixReceiptR24.n(v,2);b.hits=MatrixReceiptR24.n(v,3);
            b.actions=MatrixReceiptR24.n(v,4);b.correct=MatrixReceiptR24.n(v,5);
            b.verify(width);return b;
        }
    }
    final int actions,hits,width;
    final Block older,recent;
    final double change,rank,timing;
    final boolean selection;
    final OrdinalDriftR24 elapsed;
    private ActionDriftR24(OrdinalDriftR24 o){
        elapsed=o;actions=o.acts;hits=o.hits;width=0;
        older=o.part[2];recent=o.part[3];
        change=recent.selected()-older.selected();rank=recent.all()-older.all();timing=change-rank;
        selection="TIMING".equals(o.kind);
    }
    ActionDriftR24(int n,int wins,int k,Block a,Block b){
        check((k==WIDTH||k==2*WIDTH||k==4*WIDTH||k==8*WIDTH)&&2*k<=n&&n<=10000
                &&wins<=n&&tier(wins,n)>=MIN&&a.end<=b.begin);
        a.verify(k);b.verify(k);
        check(a.correct+b.correct<=wins&&2*k-a.correct-b.correct<=n-wins
                &&a.issued+b.issued-2*k<=10000-n);
        check(failed(a,b,k));
        elapsed=null;actions=n;hits=wins;width=k;older=a;recent=b;
        change=b.selected()-a.selected();rank=b.all()-a.all();timing=change-rank;
        // The component in the direction of the drop that accounts for
        // more than half of it. A tie cannot justify special treatment.
        selection=change*timing>0&&Math.abs(timing)>Math.abs(rank)
                &&a.issued>k&&b.issued>k;
    }
    boolean ordering(){
        if(elapsed!=null)return "RANK".equals(elapsed.kind);
        return change*rank>0&&Math.abs(rank)>Math.abs(timing);
    }
    static boolean failed(Block a,Block b,int k){
        return tier(Math.min(a.correct,b.correct),k)<MIN||spread(a.correct,b.correct,k)==0;
    }
    List<Object> values(){
        if(elapsed!=null)return elapsed.values();
        return Arrays.asList(actions,hits,width,older.values(),recent.values(),
                selection?"TIMING":ordering()?"RANK":"UNRESOLVED");
    }
    static ActionDriftR24 read(Object v){
        if(v instanceof List&&((List<?>)v).size()==7)return new ActionDriftR24(OrdinalDriftR24.read(v));
        var z=list(v,6);int k=MatrixReceiptR24.n(z,2);
        var d=new ActionDriftR24(MatrixReceiptR24.n(z,0),MatrixReceiptR24.n(z,1),k,
                Block.read(z.get(3),k),Block.read(z.get(4),k));
        same(z.get(5),d.values().get(5));return d;
    }
    static ActionDriftR24 observe(EvalContextR27 c,ReplayEvaluatorR27.Trace r){
        if(r==null||c.labels!=c.data.draws||r.from>c.split.selectFrom||r.to<c.split.selectTo)return null;
        int n=0,h=0;
        Block[] pairs=new Block[8];Arrays.setAll(pairs,j->new Block());
        for(int i=c.split.selectTo-1;i>=c.split.selectFrom;i--){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(r.skipped[i]||!RankRepairR24.known(c.data,i,c.split.selectTo))continue;
            for(int j=0,k=WIDTH;j<4;j++,k*=2){
                if(n>=2*k)continue;
                Block b=pairs[2*j+(n<k?1:0)];
                // Start at the last selected ticket and end at the first.
                // Both blocks exclude holds outside their selected span.
                if(r.act[i]||b.issued>0)b.see(i,r.act[i],r.hit[i]);
            }
            if(r.act[i]){n++;h+=r.hit[i];}
        }
        if(n<2*WIDTH||tier(h,n)<MIN)return null;
        // Resolve the shortest failed pair first. Do not search for a
        // convenient interval or add the same observation across scales.
        for(int j=0,k=WIDTH;j<4&&2*k<=n;j++,k*=2){
            Block a=pairs[2*j],b=pairs[2*j+1];
            if(failed(a,b,k))return new ActionDriftR24(n,h,k,a,b);
        }
        var calendar=OrdinalDriftR24.inspect(c,r,n,h);
        return calendar==null?null:new ActionDriftR24(calendar);
    }
    static void verify(Object raw,EvalContextR27 c,ReplayEvaluatorR27.Trace t){
        var d=observe(c,t);check(d!=null);same(raw,d.values());
    }
    static void describe(StringBuilder out,Object raw){
        var d=read(raw);
        if(d.elapsed!=null)d.elapsed.describe(out);
        else out.append(String.format(Locale.ROOT,
                "\n历史分段诊断 · 总命中 %d/%d，每段 %d 次出号，命中 %d → %d，变化 %+.2f 个百分点",
                d.hits,d.actions,d.width,d.older.correct,d.recent.correct,100.*d.change));
        out.append(String.format(Locale.ROOT,
                (d.elapsed==null?"\n区间内":"\n末两段")+
                "所有可评三号 %d/%d → %d/%d，变化 %+.2f 个百分点，时机差变化 %+.2f 个百分点",
                d.older.hits,d.older.issued,d.recent.hits,d.recent.issued,100.*d.rank,100.*d.timing));
        out.append(d.selection?" · 优先研究时机":d.ordering()?" · 优先研究排序":" · 暂不归类");
        out.append("，未作独立验证");
    }
}
