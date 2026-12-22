package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * The whole development population is still compared. A position-bound
 * benchmark is informative in that comparison but is not a candidate for
 * a new all-site challenge. Ranking is the same on real and shuffled data.
 * No site quotas: it is legal for the same site to win every comparison.
 */
final class BoardNominationR24 {
    static final String KEY="boardNominationR24", ABI="ALL_SITE_CHALLENGER_1";
    private BoardNominationR24(){}

    private static boolean contender(EvolutionLoopR27.Member m,EvalContextR27 c){
        if(!BoardProgramR24.root(m.spec))return false;
        if(!BoardProgramR24.contract(m.spec)||Double.compare(m.tau,1.)!=0)
            throw new IllegalStateException("R24_CHALLENGER_DOMAIN");
        var p=m.stabilityR24;
        if(p==null||!p.structural||p.acts==0||!Double.isFinite(m.u))return false;
        if(p.rows!=c.split.selectSize()||Double.compare(p.u,m.u)!=0)
            throw new IllegalStateException("R24_CHALLENGER_WINDOW");
        return true;
    }
    private static void evidence(Map<String,Object> doc,EvolutionLoopR27.Member winner,EvalContextR27 c){
        var kept=winner.kept;
        var trace=winner.trace;
        if(kept!=null)kept.verify(winner,c);
        else if(trace==null||trace.position!=BoardProgramR24.DOMAIN||trace.from!=c.split.trainFrom
                ||trace.to!=c.split.selectTo||trace.temperature!=1.)
            throw new IllegalStateException("R24_CHALLENGER_INPUT");
        int[] acts=new int[10],wins=new int[10];
        int n=0,h=0,prior=0,turns=0;
        for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            int mask=kept==null?MemberChoicesR24.choice(trace,t):kept.decision(t);
            if(mask<=0)continue;
            int at=kept==null?trace.at(t):kept.at(t);
            int hit=kept==null?trace.hit[t]:kept.result(t);
            // Read only the label of an action that was made. A different
            // position in the same published result cannot receive credit.
            if(!c.data.causal.label(t)||c.data.causal.placeholder(t)||Integer.bitCount(mask)!=3||
                    (mask&~1023)!=0||at<1||at>10||hit<0||hit>1)
                throw new IllegalStateException("R24_CHALLENGER_CHOICE");
            int truth=c.labels[t][at-1];
            if(truth<1||truth>10||hit!=((mask>>>(truth-1))&1))
                throw new IllegalStateException("R24_CHALLENGER_SETTLEMENT");
            acts[at-1]++;wins[at-1]+=hit;n++;h+=hit;
            if(prior!=0&&prior!=at)turns++;
            prior=at;
        }
        var p=winner.stabilityR24;
        if(p.acts!=n||p.hits!=h)throw new IllegalStateException("R24_CHALLENGER_DENOMINATOR");
        var sites=new ArrayList<Object>();
        for(int j=0;j<10;j++)sites.add(Arrays.asList(acts[j],wins[j]));
        doc.put("sites",sites);doc.put("switches",turns);
        doc.put("actions",n);doc.put("hits",h);
        doc.put("grade",p.level);doc.put("trajectory",winner.selectActionsR24);
    }

    static final class Decision {
        final EvolutionLoopR27.Member all,field;
        final Map<String,Object> doc=new LinkedHashMap<>();
        Decision(EvolutionLoopR27 loop){
            var c=loop.context();
            EvolutionLoopR27.Member best=null,winner=null;
            int joint=0;
            for(var m:loop.population){
                if(best==null||StableSelectionR24.order(m,best)<0)best=m;
                if(contender(m,c)){
                    joint++;
                    if(winner==null||StableSelectionR24.order(m,winner)<0)winner=m;
                }
            }
            all=best;field=winner;
            doc.put("scope",ABI);doc.put("dataset",c.data.datasetHash);
            doc.put("generation",loop.generation);doc.put("formal",false);doc.put("independent",false);
            doc.put("from",c.split.selectFrom);doc.put("to",c.split.selectTo);
            doc.put("total",loop.population.size());doc.put("boards",joint);
            doc.put("research",all==null?null:all.hash());
            doc.put("challenger",field==null?null:field.hash());
            if(field!=null)evidence(doc,field,c);
        }
        EvolutionLoopR27.Member record(Map<String,Object> stats){
            stats.put(KEY,doc);
            // A non-board incumbent can remain available for mutation
            // when there is no challenge. It consumes no new holdout.
            return field!=null?field:all;
        }
    }
    static boolean ready(EvolutionLoopR27 loop,Map<String,Object> stats){
        // Existing packets have their own frozen ownership. Never turn
        // a pre-upgrade rank table into a new prospective nomination.
        if(!stats.containsKey(KEY))return false;
        var actual=new Decision(loop);
        same(stats.get(KEY),actual.doc);
        if(actual.field==null)return false;
        if(loop.champion==null||!BoardProgramR24.contract(loop.champion)
                ||!actual.field.hash().equals(loop.champion.policyHash())
                ||!actual.field.spec.canonical().equals(loop.champion.canonical())
                ||Double.compare(actual.field.tau,loop.championTau)!=0)
            throw new IllegalStateException("R24_CHALLENGER_CHANGED");
        return true;
    }
    private static int amount(Object n,int max){
        check(n instanceof Integer||n instanceof Long);
        long v=((Number)n).longValue();check(v>=0&&v<=max);return (int)v;
    }
    static void append(StringBuilder text,Map<String,Object> stats,int gen,String dataset){
        if(!stats.containsKey(KEY))return;
        var m=row(stats.get(KEY));
        check(ABI.equals(m.get("scope"))&&gen==count(m,"generation",Integer.MAX_VALUE)
                &&Objects.equals(dataset,m.get("dataset"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent")));
        int end=count(m,"to",Integer.MAX_VALUE),n=end-count(m,"from",end);
        int all=count(m,"total",Integer.MAX_VALUE),joint=count(m,"boards",all);
        String global=(String)m.get("research");
        check(all==0?global==null:global!=null&&global.matches("[0-9a-f]{64}"));
        text.append("\n十位联选 · 可比较 ").append(joint).append(" / ").append(all).append(" 条");
        if(joint==0){
            check(m.size()==11&&m.get("challenger")==null);
            text.append(" · 暂无整盘候选，保留研究对照");return;
        }
        String key=(String)m.get("challenger");
        check(m.size()==17&&key!=null&&key.matches("[0-9a-f]{64}"));
        int turns=count(m,"switches",n),actions=count(m,"actions",n),hits=count(m,"hits",actions);
        int grade=count(m,"grade",2),a=0,h=0,used=0;
        check((grade==0||grade==2)&&turns<actions);
        StringBuilder detail=new StringBuilder();
        for(Object raw:list(m.get("sites"),10)){
            var pair=list(raw,2);
            int x=amount(pair.get(0),n-a),y=amount(pair.get(1),x);
            if(x>0)used++;
            if(detail.length()>0)detail.append("  ");
            detail.append(x>0?y+"/"+x:"—");
            a+=x;h+=y;
        }
        check(a==actions&&h==hits&&used>0&&used<=turns+1);
        text.append("\n整盘候选 ").append(key,0,8);
        if(!key.equals(global))text.append(" · 全池研究首位 ").append(global,0,8);
        text.append(grade==2?" · 历史分段达标":" · 历史分段未达标");
        text.append("\n命中 ").append(h).append('/').append(a).append(" · 使用 ").append(used)
                .append(" 个位置 · 出手间换位 ").append(turns).append(" 次")
                .append("\n第 1 至 10 位 · 命中/出手\n").append(detail);
    }
}
