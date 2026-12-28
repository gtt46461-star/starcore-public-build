package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;
import static com.ethk3.novaonepro.strategyv2.BoardActionStudyR24.Table;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/** Estimate a directed transport matrix in each of the first two TRAIN quarters.
 * Each edge has one Bernoulli observation per eligible permutation. The ten
 * simultaneous destinations never multiply its denominator. The selected edge
 * is frozen before its alignment with the parent's K3 is scored. */
final class MigrationStudyR35 {
    static final String KEY="sourceMigrationR35";
    private static final String METHOD="TRAIN_DIRECTED_CARRY_V1";
    private static final int EDGES=K*K;
    private static final double CHANCE=1./K, LIMIT=StrictMath.log(2.*EDGES/.05);
    final int split;
    final int[] seen=new int[2],acted=new int[2],waitHits=new int[2];
    final int[][] moves=new int[2][EDGES],align=new int[2][EDGES],wins=new int[2][EDGES];
    final int[][] exact=new int[2][EDGES];
    private final int[] inverse=new int[K];
    private String reason;
    private int selected;
    MigrationStudyR35(int cut){split=cut;}

    void observe(int side,int[] prior,int[] result,int site,int mask,boolean original,int hit){
        check(side>=0&&side<2&&site>=0&&site<K&&prior.length==K&&result.length==K
                &&mask>0&&mask<(1<<K)&&Integer.bitCount(mask)==3);
        int a=0,b=0;
        for(int i=0;i<K;i++){
            int x=prior[i]-1,y=result[i]-1;
            check(x>=0&&x<K&&y>=0&&y<K);
            inverse[x]=i;a|=1<<x;b|=1<<y;
        }
        check(a==(1<<K)-1&&b==a&&hit==((mask>>>(result[site]-1))&1));
        seen[side]++;
        for(int j=0;j<K;j++)moves[side][inverse[result[j]-1]*K+j]++;
        if(original){acted[side]++;return;}
        waitHits[side]+=hit;
        // If the parent is already good at choosing three numbers, an
        // apparent transfer can result from that marginal skill alone.
        // Count the unique prior source of the winning number, not all three.
        if(hit==1)exact[side][inverse[result[site]-1]*K+site]++;
        for(int m=mask;m!=0;m&=m-1){
            int edge=inverse[Integer.numberOfTrailingZeros(m)]*K+site;
            align[side][edge]++;wins[side][edge]+=hit;
        }
    }

    // One-sided Bernoulli upper-tail bound. Union over both time blocks
    // and all edges requires no independence between positions.
    static double score(int successes,int n){
        return score(successes,n,CHANCE);
    }
    private static double score(int successes,int n,double chance){
        if(n<ScoreCalendarR24.MIN||successes<=n*chance)return 0.;
        double p=(double)successes/n;
        return successes*StrictMath.log(p/chance)+(successes==n?0.:
                (n-successes)*StrictMath.log((1.-p)/(1.-chance)));
    }
    Table choose(){
        selected=-1;reason="NO_STABLE_DIRECTION";
        boolean tie=false;double high=LIMIT;
        for(int e=0;e<EDGES;e++){
            double q=Math.min(score(moves[0][e],seen[0]),score(moves[1][e],seen[1]));
            if(q>high){selected=e;high=q;tie=false;}
            else if(q==high&&selected>=0)tie=true;
        }
        if(selected<0)return null;
        if(tie){reason="AMBIGUOUS";selected=-1;return null;}
        // Never try a second direction on the strength of the wait outcomes.
        Table best=new Table(SourceMigrationR35.KIND,selected/K,selected%K);
        for(int i=0;i<2;i++){
            best.n[i]=seen[i];best.success[i]=moves[i][selected];
            best.n[i+2]=align[i][selected];best.success[i+2]=wins[i][selected];
            if(best.n[i+2]<ScoreCalendarR24.MIN){reason="INSUFFICIENT_ALIGNED_WAITS";return null;}
        }
        if(best.evidence()<=0.){reason="WEAK_ALIGNED_WAITS";return null;}
        for(int i=0;i<2;i++)if(score(exact[i][selected],wins[i][selected],1./3.)<=LIMIT){
            reason="NO_WITHIN_K3_ADVANTAGE";return null;
        }
        reason="NOMINATED";return best;
    }
    static double evidence(Table table){
        double gap=1.;
        for(int i=0;i<4;i++){
            if(table.n[i]<ScoreCalendarR24.MIN)return 0.;
            double lower=StatsR27.wilson((long)table.success[i],(long)table.n[i],StatsR27.Z95_ONE_SIDED)[0];
            gap=Math.min(gap,lower-(i<2?CHANCE:BoardComplementR35.FLOOR));
        }
        return gap;
    }
    List<Object> record(){
        check(reason!=null);
        return Arrays.asList(METHOD,split,seen,acted,waitHits,Arrays.asList(moves),
                Arrays.asList(align),Arrays.asList(wins),Arrays.asList(exact),selected,reason);
    }
    static Table nominate(BoardGrowthR24 g,BoardFieldR24.Tape tape,ReplayEvaluatorR27.Trace ref,
                          int start,int cut,int fit,Map<String,Object> trial){
        var s=new MigrationStudyR35(cut);
        var d=g.c.data;
        for(int t=start;t<fit;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(ref.skipped[t]||!g.allowed(t,t<cut?cut:fit)||!SourceMigrationR35.visible(d,t))continue;
            int site=tape.at(t)-1;
            check(ref.at(t)==site+1);
            s.observe(t<cut?0:1,d.draws[t-1],d.draws[t],site,tape.rows.members(t,site),ref.act[t],ref.hit[t]);
        }
        Table q=s.choose();trial.put(KEY,s.record());return q;
    }

    static Table read(StringBuilder text,Map<String,Object> report,int start,int fit){
        var raw=list(JsonR27.parse(JsonR27.write(report.get(KEY))),11);
        var screen=list(report.get(BoardDeclineR24.SCREEN),5);
        int cut=n(raw,1);
        check(start<cut&&cut<fit&&cut==n(screen,0));
        var s=new MigrationStudyR35(cut);
        for(int i=0;i<2;i++){
            int length=i==0?cut-start:fit-cut;
            int total=s.seen[i]=n(list(raw.get(2),2),i);
            int acted=s.acted[i]=n(list(raw.get(3),2),i);
            int paid=s.waitHits[i]=n(list(raw.get(4),2),i);
            int waits=total-acted,parent=n(screen,1+2*i);
            check(acted<=total&&acted<=parent&&waits+parent<=length&&paid<=waits);
            var a=list(list(raw.get(5),2).get(i),EDGES);
            var b=list(list(raw.get(6),2).get(i),EDGES);
            var c=list(list(raw.get(7),2).get(i),EDGES);
            int[] rows=new int[K],cols=new int[K];
            var d=list(list(raw.get(8),2).get(i),EDGES);
            int trials=0,hits=0,sources=0;
            for(int e=0;e<EDGES;e++){
                int moves=s.moves[i][e]=n(a,e),aligned=s.align[i][e]=n(b,e),won=s.wins[i][e]=n(c,e);
                int same=s.exact[i][e]=n(d,e);
                check(same<=moves&&same<=won&&moves+aligned-same<=total);
                check(moves<=total&&aligned<=waits&&won<=aligned&&won<=paid&&aligned-won<=waits-paid);
                rows[e/K]+=moves;cols[e%K]+=moves;
                trials+=aligned;hits+=won;sources+=same;
            }
            for(int j=0;j<K;j++)check(rows[j]==total&&cols[j]==total);
            check(trials==3*waits&&hits==3*paid&&sources==paid);
        }
        check(s.seen[0]+s.seen[1]<=count(report,"samples",fit-start));
        var best=s.choose();
        same(raw,s.record());
        text.append("\n上期到本期的十位迁移 · 两段可用 ").append(s.seen[0]).append("、").append(s.seen[1]).append(" 期");
        if(s.selected>=0){
            int e=s.selected;
            text.append(" · 位置 ").append(e/K+1).append(" → ").append(e%K+1)
                    .append("\n两段同号迁移 ").append(s.moves[0][e]).append("、").append(s.moves[1][e])
                    .append(" 次 · 对齐未选期命中 ").append(s.wins[0][e]).append('/').append(s.align[0][e])
                    .append("、").append(s.wins[1][e]).append('/').append(s.align[1][e])
                    .append(" · 其中来源号码命中 ").append(s.exact[0][e]).append("、").append(s.exact[1][e]).append(" 次");
        }
        if(best!=null){
            same(report.get("question"),best.record());
            text.append(" · 仅交后两段验证");
        }else if("AMBIGUOUS".equals(s.reason))text.append(" · 多条同强方向，未选取");
        else if("INSUFFICIENT_ALIGNED_WAITS".equals(s.reason))text.append(" · 对齐未选期不足");
        else if("WEAK_ALIGNED_WAITS".equals(s.reason))text.append(" · 未选期下界不足");
        else if("NO_WITHIN_K3_ADVANTAGE".equals(s.reason))text.append(" · 来源号码在三个号码中未显示稳定优势");
        else text.append(" · 两段未发现稳定方向");
        return best;
    }
}
