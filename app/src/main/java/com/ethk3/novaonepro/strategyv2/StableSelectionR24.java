package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * A development ordering, never a grant. Only actions in the supplied
 * SELECT prefix count. Calendar coverage and realized utility keep their
 * original denominator. Each action is counted once, even where several
 * windows inspect it. Neither a label nor a grade leaves SELECT.
 */
final class StableSelectionR24 {
    static final String KEY="stableSelectionR24",ABI="R24_SELECT_WALK_2",EARLIER="R24_SELECT_PAIRS_1";
    static final String BELOW="BELOW_HALF_BY_STABLE_SELECTION";
    private StableSelectionR24(){}
    static final class Profile {
        final int rows,acts,hits,streak,level,tier,prior,recent,width,spread;
        final boolean structural;
        final double u,lower,brierGap,worst,guarded;
        private final int[] counts;
        final OrdinalDriftR24 elapsed;
        final RollingBandR24 walk;
        private Profile(boolean structural,int rows,int acts,int hits,int streak,double u,double lower,
                        double brierGap,double worst,int[] pairs,OrdinalDriftR24 elapsed,RollingBandR24 walk){
            this.walk=walk;
            if(walk!=null)check(Arrays.equals(pairs,walk.last));
            this.elapsed=elapsed;
            this.structural=structural;this.rows=rows;this.acts=acts;this.hits=hits;this.streak=streak;
            this.u=u;this.lower=lower;this.brierGap=brierGap;this.worst=worst;
            counts=pairs;
            int pair=0,lo=hits,den=Math.max(1,acts),gap=0;
            int first=0,last=0,w=0;
            boolean pass=acts>=2*WIDTH;
            // A shorter split only helps choose a research direction.
            // It cannot satisfy the 250-action stability requirement.
            for(int k=Math.min(WIDTH,acts/2);k>0&&k<=CAP/2&&k<=acts/2;k*=2){
                int a=pairs[pair++],b=pairs[pair++];
                check(a>=0&&a<=k&&b>=0&&b<=k&&a+b<=hits&&2*k-a-b<=acts-hits);
                if(w==0){w=k;first=a;last=b;}
                pass&=WinEnvelopeR24.spread(a,b,k)>0;
                // Equal-length windows only. Retain the maximum spread,
                // in hundredths of a percentage point rounded upwards.
                gap=Math.max(gap,(10000*Math.abs(a-b)+k-1)/k);
                if((long)Math.min(a,b)*den<(long)lo*k){lo=Math.min(a,b);den=k;}
                if(k<WIDTH)break;
            }
            check(pair==pairs.length);
            width=w;prior=first;recent=last;spread=gap;
            tier=pass?WinEnvelopeR24.tier(lo,den):0;
            double coverage=acts/(double)Math.max(1,rows);
            // Compare like-for-like development utility per calendar row.
            // Historical instability only reduces preference, and only
            // among candidates that still pass every existing check.
            guarded=Math.min(lower,coverage*(lo/(double)den-StatsR27.BASE))
                    -coverage*(walk==null?0.:walk.shortfall);
            boolean sound=coverage>=.15&&coverage<=SuccessiveHalvingR27.MAX_ACT&&u>0.
                    &&brierGap<=SuccessiveHalvingR27.BRIER_SLACK
                    &&(worst<0.||worst>=SuccessiveHalvingR27.WORST_BLOCK_MIN);
            // Exploratory cohorts can have a positive lower bound long
            // before the first complete pair. They must not displace
            // proven signals on the strength of an incomplete split.
            if(elapsed!=null)check(elapsed.acts==acts&&elapsed.hits==hits&&tier>=MIN
                    &&Arrays.stream(elapsed.rows).sum()==rows);
            level=sound&&structural&&tier>=MIN&&elapsed==null?2:0;
        }
        List<Object> values(){
            List<Integer> list=new ArrayList<>(counts.length);
            for(int x:counts)list.add(x);
            List<Object> data=Arrays.asList(rows,acts,hits,streak,u,lower,brierGap,worst,list,tier,level,structural);
            if(elapsed==null&&walk==null)return data;
            var extra=new ArrayList<>(data);extra.add(elapsed==null?null:elapsed.values());
            if(walk!=null)extra.add(walk.history);
            return extra;
        }
    }
    static Profile assess(PolicySpecR27 spec,ReplayEvaluatorR27.Trace r,int from,int to,ReplayScoreR27 score,double reference){
        return assess(spec,r,from,to,score,reference,null);
    }
    static Profile assess(PolicySpecR27 spec,ReplayEvaluatorR27.Trace r,int from,int to,
                          ReplayScoreR27 score,double reference,ReplayDatasetR27 data){
        int n=score.nAct;
        if(n==0)return null;
        check(from>=r.from&&to<=r.to&&from<=to&&score.nSched==to-from&&n<=score.nSched);
        int limit=Math.min(n,CAP);
        int[] suffix=new int[limit+1];
        int seen=0;
        for(int i=to-1;i>=from&&seen<limit;i--){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(r.skipped[i]||!r.act[i])continue;
            check(r.hit[i]==0||r.hit[i]==1);
            suffix[seen+1]=suffix[seen]+r.hit[i];seen++;
        }
        check(seen==limit&&(n>CAP||suffix[n]==score.hits));
        int[] pairs=new int[8];int count=0;
        for(int k=Math.min(WIDTH,n/2);k>0&&2*k<=limit;k*=2){
            pairs[count++]=suffix[2*k]-suffix[k];pairs[count++]=suffix[k];
            if(k<WIDTH)break;
        }
        double lcb=Double.isFinite(score.pairedULcb)?score.pairedULcb:-1.;
        Profile initial=new Profile(FormulaMechanismR24.structural(spec),score.nSched,n,score.hits,score.maxLosingStreak,score.pairedUMean,
                lcb,score.brier-reference,Double.isFinite(score.worstBlockHr)?score.worstBlockHr:-1.,
                Arrays.copyOf(pairs,count),null,RollingBandR24.suffix(suffix,n,score.hits));
        // A second calendar can remove the stability preference, never confer it.
        if(initial.level!=2||data==null)return initial;
        var elapsed=OrdinalDriftR24.inspect(data,from,to,r,n,score.hits);
        if(elapsed==null)return initial;
        return new Profile(initial.structural,initial.rows,n,initial.hits,initial.streak,initial.u,initial.lower,
                initial.brierGap,initial.worst,initial.counts,elapsed,initial.walk);
    }
    /**
     * A 500-draw round often has fewer than 250 actions. Give an additional
     * development priority only when the SAME executable trace has a complete
     * passing SELECT profile and its earlier disjoint calendar agrees with the
     * current round. A complete current pair still comes first. No extension
     * into TRAIN, calibration, confirmation, or any later outcome is allowed.
     */
    static Profile continuity(SuccessiveHalvingR27.Candidate c,Profile recent,
                              SplitR27 split,int from,ReplayDatasetR27 data){
        return continuity(c,recent,split,from,data,null);
    }
    static Profile continuity(SuccessiveHalvingR27.Candidate c,Profile recent,
                              SplitR27 split,int from,ReplayDatasetR27 data,SelectionExposureR35 exposure){
        if(recent==null||!recent.structural||recent.level!=0||recent.acts>=2*WIDTH||
                from<=split.selectFrom||split.selectFrom<c.trace.from||split.selectTo>c.trace.to||
                recent.rows!=split.selectTo-from||recent.rows<500||
                !supported(recent.rows,recent.acts,recent.hits,recent.u,recent.brierGap,recent.worst))return null;
        if(from-split.selectFrom<WIDTH)return null;
        if(exposure!=null)exposure.older(c.trace);
        var early=ReplayScoreR27.of(SplitR27.SELECT,c.trace,split.selectFrom,from);
        if(early.nAct<WIDTH||early.nAct+recent.acts<2*WIDTH||
                !supported(early.nSched,early.nAct,early.hits,early.pairedUMean,
                        early.brier-ReplayScoreR27.constantBrier(c.trace,split.selectFrom,from),
                        Double.isFinite(early.worstBlockHr)?early.worstBlockHr:-1.))return null;
        long delta=Math.abs((long)early.hits*recent.acts-(long)recent.hits*early.nAct);
        if(100L*delta>=3L*early.nAct*recent.acts)return null;
        var all=ReplayScoreR27.of(SplitR27.SELECT,c.trace,split.selectFrom,split.selectTo);
        check(all.nAct==early.nAct+recent.acts&&all.hits==early.hits+recent.hits);
        var full=assess(c.spec,c.trace,split.selectFrom,split.selectTo,all,
                ReplayScoreR27.constantBrier(c.trace,split.selectFrom,split.selectTo),data);
        return level(full)==2?full:null;
    }
    private static boolean supported(int rows,int n,int hits,double utility,double gap,double worst){
        return n>0&&100L*n>=15L*rows&&n<=rows*SuccessiveHalvingR27.MAX_ACT&&
                100L*hits>=MIN*(long)n&&utility>0.&&gap<=SuccessiveHalvingR27.BRIER_SLACK&&
                (worst<0.||worst>=SuccessiveHalvingR27.WORST_BLOCK_MIN);
    }
    static int screen(Profile a,Profile allA,double u,String idA,Profile b,Profile allB,double v,String idB){
        if(level(a)>0||level(b)>0||allA==null&&allB==null)return compare(a,u,idA,b,v,idB);
        if(allA==null||allB==null)return allA==null?1:-1;
        return compare(allA,u,idA,allB,v,idB);
    }
    static int level(Profile x){return x==null?0:x.level;}
    static int raw(double a,String idA,double b,String idB){
        return a!=b?Double.compare(b,a):idA.compareTo(idB);
    }
    // Base ordering for halving, survivor selection and observer seating.
    // A short run never outranks a qualifying pair. When unsupported,
    // retain the original order including its deterministic identity tie.
    static int compare(Profile a,double u,String idA,Profile b,double v,String idB){
        int c=Integer.compare(level(b),level(a));
        if(c!=0)return c;
        if(level(a)>0){
            c=Double.compare(b.guarded,a.guarded);
            if(c!=0)return c;
            c=Integer.compare(a.spread,b.spread);
            if(c!=0)return c;
            c=Integer.compare(a.streak,b.streak);
            if(c!=0)return c;
        }
        return raw(u,idA,v,idB);
    }
    static int order(EvolutionLoopR27.Member a,EvolutionLoopR27.Member b){
        return compare(a.stabilityR24,a.u,a.hash(),b.stabilityR24,b.u,b.hash());
    }
    static final class Round {
        int entered,passed,kept,stable,changed,consistent,consistentKept;
        List<Integer> values(){
            return consistent>0?Arrays.asList(entered,passed,kept,stable,changed,consistent,consistentKept)
                    :Arrays.asList(entered,passed,kept,stable,changed);
        }
    }
    static final class Log {
        SelectionExposureR35 exposure;
        final Round[] rounds={new Round(),new Round(),new Round()};
        int shifted(){
            int n=0;
            for(var r:rounds)n+=r.changed;
            return n;
        }
    }
    static void record(Map<String,Object> stats,List<EvolutionLoopR27.Member> members,
                       SuccessiveHalvingR27.Result result,int gen,String dataset){
        var report=new LinkedHashMap<String,Object>();
        var exposure=result.selectionR24.exposure;
        report.put("scope",exposure==null?ABI:SelectionExposureR35.PROTOCOL);
        if(exposure!=null)report.put("exposure",exposure.record(dataset,gen));
        report.put("generation",gen);report.put("dataset",dataset);
        report.put("formal",false);report.put("independent",false);
        var rounds=new ArrayList<Object>();
        for(var r:result.selectionR24.rounds)rounds.add(r.values());
        report.put("rounds",rounds);
        int stable=0,shortRuns=0,weak=0,drift=0,controls=0,controlTier=0;
        EvolutionLoopR27.Member original=null,selected=null;
        for(var m:members){
            if(original==null||raw(m.u,m.hash(),original.u,original.hash())<0)original=m;
            if(selected==null||order(m,selected)<0)selected=m;
            var p=m.stabilityR24;
            if(p==null?!FormulaMechanismR24.structural(m.spec):!p.structural){
                controls++;
                if(p!=null&&p.tier>=MIN)controlTier++;
            }
            else if(p==null||p.acts<2*WIDTH)shortRuns++;
            else if(p.level==2)stable++;
            else if(p.elapsed!=null||p.spread>=300)drift++;
            else weak++;
        }
        report.put("counts",Arrays.asList(members.size(),stable,shortRuns,drift,weak,controls,controlTier));
        report.put("selected",entry(selected));report.put("utility",entry(original));
        stats.put(KEY,report);
    }
    private static Object entry(EvolutionLoopR27.Member m){
        if(m==null)return null;
        return Arrays.asList(m.hash(),m.stabilityR24==null?null:m.stabilityR24.values());
    }
    private static int count(List<?> l,int i){return MatrixReceiptR24.n(l,i);}
    private static Profile decode(Object raw,boolean rolling){
        if(raw==null)return null;
        check(raw instanceof List);
        var data=(List<?>)raw;
        check(data.size()>=12&&data.size()<=14);
        int rows=count(data,0),n=count(data,1),hits=count(data,2),streak=count(data,3);
        check(rows>0&&n>0&&n<=rows&&hits<=n&&streak<=n-hits
                &&(streak==0)==(n==hits)&&n-hits<=(long)(hits+1)*streak);
        double u=finite(data.get(4)),lb=finite(data.get(5)),gap=finite(data.get(6)),worst=finite(data.get(7));
        double expected=(hits-StatsR27.BASE*n)/rows;
        double variance=(hits*.49+(n-hits)*.09-rows*expected*expected)/Math.max(1,rows-1);
        double low=rows==1?-1.:expected-StatsR27.Z95_ONE_SIDED*StrictMath.sqrt(Math.max(0.,variance)/rows);
        check(Math.abs(expected-u)<1.e-10&&Math.abs(low-lb)<1.e-8
                &&Math.abs(gap)<=1.&&(worst==-1.||worst>=0.&&worst<=1.));
        int length=0;
        for(int k=Math.min(WIDTH,n/2);k>0&&2*k<=Math.min(n,CAP);k*=2){
            length+=2;if(k<WIDTH)break;
        }
        var array=list(data.get(8),length);
        int[] values=new int[length];for(int i=0;i<length;i++)values[i]=count(array,i);
        for(int i=2;i<length;i+=2)check(values[i+1]==values[i-2]+values[i-1]);
        check(data.get(11) instanceof Boolean);
        check((rolling&&n>=2*WIDTH)==(data.size()==14));
        if(data.size()==13)check(!rolling&&data.get(12)!=null);
        RollingBandR24 walk=null;
        if(data.size()==14){
            check(data.get(13) instanceof String);
            walk=new RollingBandR24((String)data.get(13),n,hits);
            check(walk.maxLoss<=streak&&(walk.limited||walk.maxLoss==streak));
        }
        var p=new Profile((Boolean)data.get(11),rows,n,hits,streak,u,lb,gap,worst,values,
                data.size()>12&&data.get(12)!=null?OrdinalDriftR24.read(data.get(12)):null,walk);
        check(p.tier==count(data,9)&&p.level==count(data,10));return p;
    }
    private static void line(StringBuilder text,String title,String id,Profile p){
        text.append("\n").append(title).append(" ").append(id,0,12);
        if(p==null){text.append(" · 无已核出号");return;}
        text.append(p.structural?" · 结构公式":" · 描述或对照");
        text.append(String.format(Locale.ROOT," · 命中 %d/%d（%.2f%%），覆盖 %.2f%%，最长连失 %d",
                p.hits,p.acts,100.*p.hits/p.acts,100.*p.acts/p.rows,p.streak));
        if(p.acts<2*WIDTH)text.append(" · 不足 250 次");
        else{
            if(p.elapsed!=null)text.append(" · 等量出手通过，按开奖时间失稳，取消稳定优先级");
            else text.append(p.tier>=MIN?" · 分段胜率符合历史目标":" · 分段胜率未达目标");
            if(!p.structural)text.append("，不计入结构达标数");
            else if(p.elapsed==null&&p.tier>=MIN&&p.level!=2)text.append("，覆盖或质量未通过");
            for(int i=0,k=WIDTH;i<p.counts.length;i+=2,k*=2){
                int a=p.counts[i],b=p.counts[i+1];
                text.append(String.format(Locale.ROOT,"\n每段 %d 次 · %d → %d 次命中（%+.2f 个百分点）",k,a,b,100.*(b-a)/k));
            }
            if(p.walk!=null)text.append("\n").append(p.walk.describe());
            if(p.elapsed!=null)p.elapsed.describe(text);
        }
    }
    static void append(StringBuilder text,Map<String,Object> stats,int gen,String data){
        if(!stats.containsKey(KEY))return;
        var record=row(stats.get(KEY));
        boolean current=SelectionExposureR35.PROTOCOL.equals(record.get("scope"));
        SelectionExposureR35.Reader exposure=current?new SelectionExposureR35.Reader(record.get("exposure"),data,gen):null;
        boolean rolling=current||ABI.equals(record.get("scope"));
        check(record.size()==(current?10:9)&&(rolling||EARLIER.equals(record.get("scope")))&&data.equals(record.get("dataset"))
                &&gen==InductionReadbackR24.count(record,"generation",Integer.MAX_VALUE)
                &&Boolean.FALSE.equals(record.get("formal"))&&Boolean.FALSE.equals(record.get("independent")));
        int previous=-1;
        text.append("\n历史筛选 · 相邻等量出号，独立未来成绩另计");
        int turn=0;
        for(var raw:list(record.get("rounds"),3)){
            var r=list(raw,raw instanceof List&&((List<?>)raw).size()==7?7:5);
            int start=count(r,0),admitted=count(r,1),kept=count(r,2),stable=count(r,3),changed=count(r,4);
            int fresh=current?exposure.advance(start,admitted):-1;
            check((previous==-1||previous==start)&&admitted<=start&&kept==(fresh==0?admitted:(admitted+1)/2)
                    &&stable<=admitted&&changed<=Math.min(kept,admitted-kept));
            int both=r.size()==7?count(r,5):0,keptBoth=r.size()==7?count(r,6):0;
            check(r.size()==5||both>0&&both<=admitted-stable&&keptBoth==Math.min(both,Math.max(0,kept-stable)));
            previous=kept;
            if(start==0)continue;
            text.append("\n第 ").append(++turn).append(" 轮 · 进入 ").append(start)
                    .append("，通过基础检查 ").append(admitted).append("，分段及质量达标 ").append(stable)
                    .append("，保留 ").append(kept).append("，与仅按收益相比更换 ").append(changed);
            if(current)text.append("，新增开发标签 ").append(fresh).append(fresh==0?"，仅复核门槛":"");
            if(both>0)text.append("\n其中短窗不足 250 次、完整筛选达标且前后段一致 ")
                    .append(both).append("，保留 ").append(keptBoth);
        }
        var c=list(record.get("counts"),7);int all=count(c,0),qualified=count(c,1);
        int controls=count(c,5),above=count(c,6);
        check(above<=controls&&all==(long)qualified+count(c,2)+count(c,3)+count(c,4)+controls);
        text.append("\n候选池 ").append(all).append(" 条 · 结构公式 ").append(all-controls).append(" 条，分段及质量达标 ").append(qualified)
                .append("，不足 250 次 ").append(count(c,2)).append("，波动过大 ").append(count(c,3))
                .append("，其他未达标 ").append(count(c,4))
                .append("\n描述或对照 ").append(controls).append(" 条，其中分段胜率达标 ").append(above)
                .append(" 条，单独统计");
        if(all==0){check(record.get("selected")==null&&record.get("utility")==null);return;}
        var choice=list(record.get("selected"),2);var other=list(record.get("utility"),2);
        String a=(String)choice.get(0),b=(String)other.get(0);
        check(a.matches("[0-9a-f]{64}")&&b.matches("[0-9a-f]{64}"));
        Profile x=decode(choice.get(1),rolling),y=decode(other.get(1),rolling);
        check((level(x)==2)==(qualified>0));
        for(Profile p:new Profile[]{x,y})if(p!=null){
            check(p.structural?all>controls:controls>0);
            if(!p.structural&&p.tier>=MIN)check(above>0);
        }
        double left=x==null?0.:x.u,right=y==null?0.:y.u;
        check(raw(right,b,left,a)<=0&&compare(x,left,a,y,right,b)<=0);
        if(a.equals(b))check(JsonR27.write(choice).equals(JsonR27.write(other)));
        line(text,"筛选首位",a,x);
        if(!a.equals(b))line(text,"按平均收益首位",b,y);
    }
}
