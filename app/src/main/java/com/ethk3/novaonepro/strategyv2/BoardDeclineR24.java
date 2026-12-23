package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardActionStudyR24.Table;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;

/**
 * Look for a loss of conditional accuracy in the discovery prefix, even
 * when the old policy is still acting just as often. The selected row's
 * excess over its contemporaries is one observation per issue. The later
 * two TRAIN blocks may only veto the proposed intervention.
 */
final class BoardDeclineR24 {
    static final String KEY="withinBoardDecline",SCREEN="boardLossScreen";
    static void screen(StringBuilder text,Map<String,Object> m,int start,int fit){
        var v=list(m.get(SCREEN),5);
        check(v.size()==5&&Boolean.TRUE.equals(m.get("rankEligible"))&&!m.containsKey(KEY));
        int cut=n(v,0),a=n(v,1),h=n(v,2),b=n(v,3),g=n(v,4);
        check(start<cut&&cut<fit&&a>=0&&a<=cut-start&&b>=0&&b<=fit-cut&&h>=0&&h<=a&&g>=0&&g<=b);
        check(a+b<=count(m,"samples",fit-start));
        text.append("\n原信号命中 ").append(h).append('/').append(a).append(" → ").append(g).append('/').append(b)
                .append(" · ").append(a<24||b<24?"分段样本不足":100L*h<WinEnvelopeR24.MIN*(long)a?"起段未达 35%":
                        !degraded(a,h,b,g)?"未下降 3 个百分点":"交互变化证据不足");
    }
    final int split;
    final int[] acts=new int[2],hits=new int[2];
    final List<Table> left=new ArrayList<>(),right=new ArrayList<>();
    Table first,second;
    BoardDeclineR24(int split){
        this.split=split;
        for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++){
            left.add(new Table(BoardFilterR24.KIND,a,b));
            right.add(new Table(BoardFilterR24.KIND,a,b));
        }
    }
    void observe(BoardFieldR24.Tape tape,int t,int[] result,boolean emitted){
        int selected=tape.at(t)-1;
        check(selected>=0&&selected<K);
        int count=0,hit=-1;
        for(int i=0;i<K;i++){
            int y=result[i],m=tape.rows.members(t,i);
            check(y>=1&&y<=K&&Integer.bitCount(m)==3);
            int correct=(m>>>(y-1))&1;
            count+=correct;
            if(i==selected)hit=correct;
        }
        int side=t<split?0:1;
        if(emitted){acts[side]++;hits[side]+=hit;}
        int address=tape.rows.coordinates(t,selected);
        for(var cell:side==0?left:right)cell.observe(address,hit-count/(double)K,1.);
    }
    static boolean degraded(int n,int h,int m,int g){
        return n>=24&&m>=24&&h<=n&&g>=0&&g<=m&&100L*h>=WinEnvelopeR24.MIN*(long)n&&
                100L*((long)h*m-(long)g*n)>=3L*n*m;
    }
    // A shift in a two-axis interaction, with finite support on both
    // sides. Changes in a single marginal alone have zero contrast.
    static double contrast(Table x,Table y){
        double delta=0.,variance=0.;
        for(int i=0;i<4;i++){
            if(x.n[i]<8||y.n[i]<8)return 0.;
            delta+=(i==0||i==3?1.:-1.)*(y.success[i]/y.n[i]-x.success[i]/x.n[i]);
            variance+=1./x.n[i]+1./y.n[i];
        }
        return delta*delta/variance;
    }
    Table choose(){
        if(!degraded(acts[0],hits[0],acts[1],hits[1]))return null;
        double best=0.;
        for(int i=0;i<left.size();i++){
            double score=contrast(left.get(i),right.get(i));
            if(score>best){best=score;first=left.get(i);second=right.get(i);}
        }
        if(first==null)return null;
        var all=new Table(BoardFilterR24.KIND,first.a,first.b);
        for(int i=0;i<4;i++){
            all.n[i]=first.n[i]+second.n[i];
            all.success[i]=first.success[i]+second.success[i];
        }
        return all;
    }
    List<Object> receipt(){
        return Arrays.asList(split,acts[0],hits[0],acts[1],hits[1],first.record(),second.record(),
                contrast(first,second));
    }
    private static int total(Table t){return (int)Arrays.stream(t.n).sum();}
    static void describe(StringBuilder text,Map<String,Object> record,int start,int fit,
                         BoardTimingR24.Form form){
        var v=list(record.get(KEY),8);
        int middle=n(v,0),a=n(v,1),h=n(v,2),b=n(v,3),g=n(v,4);
        check(middle>start&&middle<fit&&degraded(a,h,b,g)&&Boolean.TRUE.equals(record.get("rankEligible")));
        var x=BoardActionNoteR24.motion(v.get(5),form,middle-start);
        var y=BoardActionNoteR24.motion(v.get(6),form,fit-middle);
        var z=BoardActionNoteR24.motion(record.get("question"),form,fit-start);
        check(total(x)>=a&&total(y)>=b&&total(z)<=count(record,"samples",fit-start));
        for(int i=0;i<4;i++){
            check(x.n[i]+y.n[i]==z.n[i]);
            check(close(x.success[i]+y.success[i],z.success[i]));
        }
        double gain=contrast(x,y);
        check(gain>0&&close(gain,finite(v.get(7))));
        text.append(String.format(Locale.ROOT,
                "\n训练前段 · 原信号命中 %d/%d → %d/%d，变化 %+.2f 个百分点",h,a,g,b,100.*(g/(double)b-h/(double)a)))
                .append("\n同时估计十位的共同误差和首选额外误差。各期仅记一次，后两段单独检验");
    }
}
