package com.ethk3.novaonepro;

import java.util.*;
import com.ethk3.novaonepro.strategyv2.FormulaCurveR24;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain;

/**
 * A read-only comparison under one executable, source, and ceiling. Pages
 * arrive newest first. The period denominator includes gaps, pending records
 * and passes. Win rates use only actual verified actions, never a page mean.
 */
final class FormulaStabilityR24 {
    static final int MAX=1440;
    static final int PENDING=4;
    private static final int[] WINDOWS={24,72,250,720};
    final Domain domain;
    final String identity;
    private final String[] issues=new String[MAX];
    private final byte[] values=new byte[MAX];
    private int size;

    FormulaStabilityR24(Domain d,String id){
        if(d==null||id==null||id.isEmpty())throw new IllegalArgumentException("R24_STABILITY_KEY");
        domain=d;identity=id;
    }
    int count(){return size;}
    boolean full(){return size>=MAX;}
    private void add(String issue,int value){
        if(full()||issue==null||issue.isEmpty()||value<0||value>PENDING
                ||(size>0&&issue.compareTo(issues[size-1])>=0))
            throw new IllegalArgumentException("R24_STABILITY_ORDER");
        issues[size]=issue;values[size++]=(byte)value;
    }
    void accept(FormulaWindowR24 w){
        if(w.domain!=domain||!identity.equals(w.identity)||w.scheduled>FormulaWindowR24.LIMIT
                ||w.scheduled<1||w.scheduled+size>MAX||w.acts!=w.series.size())
            throw new IllegalArgumentException("R24_STABILITY_SCOPE");
        int at=size;
        for(int i=(int)w.scheduled-1;i>=0;i--)add(w.issueAt(i),w.codeAt(i));
        Block added=block(at,size);
        if(added.acts!=w.acts||added.hits!=w.hits||added.net!=w.cents||added.waiting!=w.pending
                ||added.invalid!=w.invalid||added.pass!=w.pass||!added.first.equals(w.first)
                ||!added.last.equals(w.last))throw new IllegalArgumentException("R24_STABILITY_MISMATCH");
    }
    static FormulaStabilityR24 history(FormulaWindowR24 page,FormulaCurveR24 source,String earlier){
        if(page.domain!=Domain.SELECT||source==null||!source.complete())
            throw new IllegalArgumentException("R24_STABILITY_TAPE");
        var r=new FormulaStabilityR24(page.domain,page.identity);
        r.accept(page);
        int end=source.before(earlier);
        for(int i=0;i<r.count();i++)
            if(end-i-1<0||source.state(end-i-1)!=r.values[i]||!source.issue(end-i-1).equals(r.issues[i]))
                throw new IllegalArgumentException("R24_STABILITY_ANCHOR");
        for(int i=end-r.count()-1;i>=0&&!r.full();i--)r.add(source.issue(i),source.state(i));
        return r;
    }
    static final class Block {
        String first="",last="";
        int span,acts,hits,pass,waiting,invalid,run,longest;
        long net,peak,drawdown;
        void add(int state){
            span++;
            if(state==PENDING){waiting++;return;}
            if(state==FormulaCurveR24.GAP){invalid++;return;}
            if(state==FormulaCurveR24.PASS){pass++;return;}
            acts++;
            if(state==FormulaCurveR24.HIT){hits++;net+=FormulaWindowR24.WIN;run=0;}
            else if(state==FormulaCurveR24.MISS){net+=FormulaWindowR24.MISS;longest=Math.max(longest,++run);}
            else throw new IllegalArgumentException("R24_STABILITY_STATE");
            peak=Math.max(peak,net);drawdown=Math.max(drawdown,peak-net);
        }
        int band(){
            if(acts==0)return -1;
            return hits*100>=50*acts?50:hits*100>=40*acts?40:hits*100>=35*acts?35:0;
        }
        String ratio(){
            if(acts==0)return "无已核命中分母";
            return String.format(Locale.ROOT,"%d/%d    %.2f%%",hits,acts,100.0*hits/acts);
        }
        String tier(){
            switch(band()){
                case 50:return "≥50%";
                case 40:return "40% 至不足 50%";
                case 35:return "35% 至不足 40%";
                case 0:return "不足 35%";
                default:return "暂无分档";
            }
        }
        String details(Domain domain){
            String header=first+" — "+last+"\n"+span+" 条记录    "+ratio();
            String count="未出号 "+pass+"    待结 "+waiting+"    缺期或未核 "+invalid;
            if(acts==0)return header+"\n"+count;
            return header+"\n"+count+"\n"+tier()+(acts<250?"    已核出号不足 250 次":"")
                    +"\n"+domain.unit+" "+amount(net)+"    最大回撤 "+amount(drawdown)
                    +"\n最长连续未中 "+longest+" 次";
        }
        static String amount(long cents){return String.format(Locale.ROOT,"%.2f",cents/100.);}
    }
    private Block block(int from,int to){
        if(from<0||to<from||to>size)throw new IllegalArgumentException("R24_STABILITY_RANGE");
        Block b=new Block();
        if(from<to){
            b.first=issues[to-1];b.last=issues[from];
            for(int t=to-1;t>=from;t--)b.add(values[t]);
        }
        return b;
    }
    Block all(){return block(0,size);}
    Block recent(int span){return block(0,Math.min(size,span));}
    Block earlier(int span){
        if(span<1||span>MAX/2)throw new IllegalArgumentException("R24_STABILITY_HORIZON");
        return size>=2*span?block(span,span*2):null;
    }
    int preferred(){
        for(int i=WINDOWS.length-1;i>=0;i--)if(size>=2*WINDOWS[i])return WINDOWS[i];
        return WINDOWS[0];
    }
    static int[] options(){return WINDOWS.clone();}
    String calendarProfile(){
        if(size<1)return "暂无可核对的记录";
        Block t=all();
        String coverage=domain==Domain.SELECT?"历史出号覆盖":"已结信号占记录比例";
        String out=String.format(Locale.ROOT,"%s  %d / %d    %.2f%%",coverage,t.acts,size,100.*t.acts/size);
        if(domain==Domain.SELECT&&100L*t.acts<15L*size)out+="\n此范围低于 15% 的历史筛选覆盖要求";
        if(size<2)return out;
        int split=(size+1)/2;
        Block a=block(split,size),b=block(0,split);
        out+="\n前 "+a.span+" 条    "+a.ratio()+"\n后 "+b.span+" 条    "+b.ratio();
        if(a.acts==0||b.acts==0)return out+"\n至少一段没有已结样本";
        long diff=Math.abs((long)b.hits*a.acts-(long)a.hits*b.acts);
        double points=100.*diff/(a.acts*(double)b.acts);
        out+=String.format(Locale.ROOT,"\n两段相差 %.2f 个百分点",points);
        if(100L*diff>3L*a.acts*b.acts)out+="    超出 3 点";
        return out;
    }
    String rateEnvelope(){
        var e=new com.ethk3.novaonepro.strategyv2.WinEnvelopeR24();
        for(int i=size-1;i>=0;i--){
            if(values[i]==FormulaCurveR24.HIT)e.add(true);
            if(values[i]==FormulaCurveR24.MISS)e.add(false);
        }
        Block total=all();
        return "当前范围 · "+e.progress(total.acts,total.hits)+"\n"+e.description();
    }
    String contrast(int span){
        Block b=recent(span),a=earlier(span);
        String what=domain==Domain.REAL?"正式记录":domain==Domain.SELECT?"历史期次":"冻结记录";
        String title="最近 "+span+" 条"+what;
        if(b.span<span)title+="    仅有 "+b.span+" 条";
        String text=title+"\n"+b.details(domain);
        if(a==null)return text+"\n\n前一个完整窗口不足，无法比较";
        text+="\n\n此前 "+span+" 条\n"+a.details(domain);
        if(a.acts==0||b.acts==0)return text+"\n\n至少一段无有效出号，不比较命中率";
        return text+String.format(Locale.ROOT,"\n\n命中率变化  %+.2f 个百分点",100.*b.hits/b.acts-100.*a.hits/a.acts);
    }
}
