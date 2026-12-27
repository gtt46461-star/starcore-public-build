package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;
import static com.ethk3.novaonepro.strategyv2.BoardActionStudyR24.Table;

/** Discover one question from the first two TRAIN quarters. The other two
 * quarters can only veto it. No SELECT or confirmation label enters here. */
final class WaitStudyR35 {
    static final String KEY="waitStudyR35";
    private static final int CELLS=1<<BoardRowsR24.N;
    final int split;
    private final int[][] count=new int[2][CELLS],hit=new int[2][CELLS];
    private final int[] total=new int[2],wins=new int[2];
    private final long[] prior=new long[ScoreCalendarR24.MIN];
    private int cursor;
    private double bestLogGain;

    WaitStudyR35(int split){this.split=split;}

    void observe(BoardFieldR24.Tape tape,ReplayDatasetR27 d,ReplayEvaluatorR27.Trace original,int t,boolean visible) {
        if(t==0||!d.consecutive(t,1))cursor=0;
        if(original.skipped[t])return;
        int index=cursor%prior.length;
        boolean eligible=cursor>=prior.length&&d.ordinals[t]-prior[index]<=ReplayEvaluatorR27.QUANTILE_WINDOW;
        prior[index]=d.ordinals[t];cursor++;
        if(!eligible||!visible||original.act[t])return;
        int site=tape.at(t)-1;
        check(site>=0&&site<10&&original.at(t)==site+1);
        int outcome=(tape.rows.members(t,site)>>>(d.draws[t][site]-1))&1;
        check(outcome==original.hit[t]);
        int state=BoardComplementR35.context(tape,t,site);
        if(state>=0)add(t<split?0:1,state,outcome);
    }

    void add(int block,int cell,int outcome) {
        check(block>=0&&block<2&&cell>=0&&cell<CELLS&&(outcome==0||outcome==1));
        count[block][cell]++;hit[block][cell]+=outcome;
        total[block]++;wins[block]+=outcome;
    }

    private double probability(int successes,int cases){
        double outside=(wins[0]-successes+10.*BoardComplementR35.FLOOR)/(total[0]-cases+10.);
        return (successes+12.*outside)/(cases+12.);
    }
    private static double logScore(double p,int h,int n){
        return h*StrictMath.log(p)+(n-h)*StrictMath.log1p(-p);
    }

    // Fit logit(p) = intercept + A + B on the first block only. Row and
    // column sums leave one free shift on the diagonals. Solve for a unit
    // odds ratio. Half a count of each class per cell avoids separation.
    private static double additiveScore(int[] seen,int[] won){
        double[] good=new double[4],bad=new double[4];
        for(int i=0;i<4;i++){
            good[i]=won[i]+.5;
            bad[i]=seen[i]-won[i]+.5;
        }
        double lo=-Math.min(Math.min(good[0],good[3]),Math.min(bad[1],bad[2]));
        double hi=Math.min(Math.min(bad[0],bad[3]),Math.min(good[1],good[2]));
        for(int j=0;j<40;j++){
            double d=(lo+hi)/2.;
            double left=(good[0]+d)*(good[3]+d)*(bad[1]+d)*(bad[2]+d);
            double right=(bad[0]-d)*(bad[3]-d)*(good[1]-d)*(good[2]-d);
            if(left<right)lo=d;else hi=d;
        }
        double shift=(lo+hi)/2.,score=0.;
        for(int i=0;i<4;i++){
            double p=(good[i]+(i==0||i==3?shift:-shift))/(seen[i]+1.);
            score+=logScore(p,won[4+i],seen[4+i]);
        }
        return score;
    }

    Table choose() {
        bestLogGain=0.;
        for(int i=0;i<2;i++)
            if(total[i]<ScoreCalendarR24.MIN||StatsR27.wilson(wins[i],total[i],StatsR27.Z95_ONE_SIDED)[0]
                    <=BoardComplementR35.FLOOR)return null;
        double pooled=(wins[0]+10.*BoardComplementR35.FLOOR)/(total[0]+10.);
        Table best=null;
        for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++){
            int[] seen=new int[8],won=new int[8];
            for(int k=0;k<CELLS;k++){
                int g=((k>>>a)&1)|(((k>>>b)&1)<<1);
                for(int block=0;block<2;block++){
                    seen[4*block+g]+=count[block][k];won[4*block+g]+=hit[block][k];
                }
            }
            double joint=0.,left=0.,right=0.;
            for(int i=0;i<4;i++){
                if(seen[i]<8||seen[4+i]<8){joint=Double.NEGATIVE_INFINITY;break;}
                int h=won[4+i],n=seen[4+i];
                joint+=logScore(probability(won[i],seen[i]),h,n);
                left+=logScore(probability(won[i]+won[i^2],seen[i]+seen[i^2]),h,n);
                right+=logScore(probability(won[i]+won[i^1],seen[i]+seen[i^1]),h,n);
            }
            if(!Double.isFinite(joint))continue;
            // Two useful axes can act entirely through main effects.
            // Fit and score all four controls on the identical observations.
            double controls=Math.max(Math.max(left,right),logScore(pooled,wins[1],total[1]));
            double gain=joint-Math.max(controls,additiveScore(seen,won));
            if(gain>StrictMath.log(BoardRowsR24.N*(BoardRowsR24.N-1)/2.)&&gain>bestLogGain){
                bestLogGain=gain;
                best=new Table(BoardComplementR35.KIND,a,b);
                for(int i=0;i<4;i++){
                    best.n[i]=seen[i]+seen[4+i];
                    best.success[i]=won[i]+won[4+i]-BoardComplementR35.FLOOR*best.n[i];
                }
            }
        }
        return best;
    }
    List<Object> record(){
        return Arrays.asList(split,Arrays.asList(count[0].clone(),count[1].clone()),
                Arrays.asList(hit[0].clone(),hit[1].clone()),bestLogGain);
    }

    /** Recompute the selected partition and every claimed trial from the
     * complete contingency tables. A changed score is not proof of a win. */
    static Table read(StringBuilder out,Map<String,Object> report,int start,int fit) {
        var rows=list(JsonR27.parse(JsonR27.write(report.get(KEY))),4);
        int cut=n(rows,0);
        var screen=list(report.get(BoardDeclineR24.SCREEN),5);
        check(start<cut&&cut<fit&&n(screen,0)==cut&&Boolean.TRUE.equals(report.get("rankEligible")));
        var discovery=new WaitStudyR35(cut);
        for(int i=0;i<2;i++){
            var seen=list(list(rows.get(1),2).get(i),CELLS);
            var won=list(list(rows.get(2),2).get(i),CELLS);
            for(int j=0;j<CELLS;j++){
                int trials=n(seen,j),success=n(won,j);
                check(success<=trials);
                discovery.total[i]+=discovery.count[i][j]=trials;
                discovery.wins[i]+=discovery.hit[i][j]=success;
            }
            check(discovery.total[i]+n(screen,1+2*i)<=(i==0?cut-start:fit-cut));
        }
        check(discovery.total[0]+discovery.total[1]+n(screen,1)+n(screen,3)<=count(report,"samples",fit-start));
        var selected=discovery.choose();
        same(rows,discovery.record());
        out.append("\n原规则未选期，在前两段分别命中 ").append(discovery.wins[0]).append('/').append(discovery.total[0])
                .append("、").append(discovery.wins[1]).append('/').append(discovery.total[1]);
        if(selected==null)out.append("。分组证据不足，未采用增补规则。");
        else {
            same(report.get("question"),selected.record());
            out.append("。按第一段拟合，第二段相对合并、两个单因素和双因素无交互模型中最强者的对数似然增益为 ")
                    .append(String.format(Locale.ROOT,"%.4f",discovery.bestLogGain))
                    .append("。后两段仍需分别验证。");
        }
        return selected;
    }
}
