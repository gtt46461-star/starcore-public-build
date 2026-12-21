package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.AppConfig;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24.*;

/**
 * Orders only alternatives already stronger than the same eligible
 * incumbent (or V1 reference). Never changes the certificate gate, never
 * renominates a removed experiment and never reads a live action ledger.
 * All alternatives get exactly the same closing issues. One pass over
 * each tape, two bounded sorts, no candidate by candidate quadratic table.
 */
final class SettledRankR24 {
    static final String VERSION="R24_COMMON_DOWNSIDE_1";
    private static final double HIT=AppConfig.WIN_NET_PROFIT,LOSS=AppConfig.MISS_LOSS;
    private static void require(boolean ok){
        if(!ok)throw new IllegalStateException("R24_COMMON_DOWNSIDE");
    }
    // Distribution of net return per SCHEDULED issue. Use every possible
    // phase, including holds. Windows overlap and have no inferential role.
    // The lower fourth is an adverse-period mean, not a new confidence bound.
    static final class Period {
        final int length,windows,adverse,minActs,covered;
        final double downside,minimum;
        Period(String tape,int span,int length){
            require(tape!=null&&span<=720&&span<=tape.length()&&span>=length&&length>0);
            this.length=length;
            int offset=tape.length()-span;
            windows=span-length+1;adverse=(windows+3)/4;
            double[] net=new double[windows];
            int a=0,h=0,least=length,enough=0;
            for(int t=0;t<span;t++){
                char now=tape.charAt(offset+t);
                require(now=='H'||now=='L'||now=='_');
                if(now!='_'){a++;if(now=='H')h++;}
                if(t>=length){
                    char out=tape.charAt(offset+t-length);
                    if(out!='_'){a--;if(out=='H')h--;}
                }
                if(t+1<length)continue;
                net[t+1-length]=(HIT*h-LOSS*(a-h))/length;
                least=Math.min(least,a);
                if(100*a>=15*length)enough++;
            }
            Arrays.sort(net);
            double sum=0;
            for(int i=0;i<adverse;i++)sum+=net[i];
            minActs=least;covered=enough;
            minimum=net[0];downside=sum/adverse;
        }
        Map<String,Object> describe(){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("width",length);row.put("windows",windows);row.put("minActs",minActs);
            row.put("coverageAtLeast15",covered);row.put("lowerQuarterCount",adverse);
            row.put("lowerQuarterNetPerPeriod",downside);row.put("minimumNetPerPeriod",minimum);
            return row;
        }
    }
    // Quantise only for deterministic ranking, never for gate decisions.
    // A tolerance comparator would violate transitivity.
    private static long order(double v){
        require(Double.isFinite(v));
        return Math.round(1_000_000_000d*v);
    }
    static final class Merit implements Comparable<Merit> {
        final Entry subject;
        final Period medium,longer;
        final Span common;
        final double paired;
        final long[] priority;
        final MatchedReturnR24 local;
        Merit(Entry subject,Entry incumbent,int span,int contenders){this(subject,incumbent,span,contenders,null);}
        Merit(Entry subject,Entry incumbent,int span,int contenders,StateMatchR24 current){
            require(subject!=incumbent&&span>=240&&span<=incumbent.tape.length());
            this.subject=subject;
            common=new Span(subject.tape,span);
            medium=new Period(subject.tape,span,72);
            longer=new Period(subject.tape,span,240);
            // Same number of complete blocks for *all* competitors, even
            // when the original incumbent comparisons had different lengths.
            paired=StablePoolR24.commonFloor(subject,incumbent,span,contenders);
            local=current==null?null:new MatchedReturnR24(current,subject,incumbent,span);
            priority=new long[]{
                    longer.covered==longer.windows?1:0,
                    medium.covered==medium.windows?1:0,
                    local!=null&&local.positive?1:0,
                    local!=null&&local.positive?order(local.lower):0,
                    order(Math.min(medium.downside,longer.downside)),
                    order(longer.downside),
                    order(medium.minimum),-order(common.drawdown),-common.worst,
                    order(paired),order(common.lower),order(subject.lower),
                    order(subject.e.worstBlock),-subject.longest,
                    -order(subject.brier),-order(subject.e.ece),
                    order(Math.min(subject.e.pairedLcbVsI00,subject.e.pairedLcbVsNull))
            };
        }
        public int compareTo(Merit other){
            for(int i=0;i<priority.length;i++){
                int sign=Long.compare(other.priority[i],priority[i]);
                if(sign!=0)return sign;
            }
            // Preserve the V1 evidence/calibration tie-break, then canonical ID.
            var a=subject.e;var b=other.subject.e;
            int score=Double.compare(b.logE*b.calibrationQuality,a.logE*a.calibrationQuality);
            return score!=0?score:a.policyHash.compareTo(b.policyHash);
        }
        Map<String,Object> describe(){
            Map<String,Object> row=new LinkedHashMap<>();
            if(local!=null)row.put(MatchedReturnR24.KEY,local.describe());
            row.put("experiment",subject.e.policyHash);row.put("through",subject.through);
            row.put("matched",common.periods);row.put("blocksFloor",paired);
            row.put("net",common.net);row.put("drawdown",common.drawdown);
            row.put("longest",common.worst);row.put("72",medium.describe());row.put("240",longer.describe());
            return row;
        }
    }

    // The incumbent and V1 are never counted as alternatives here. Sorting
    // the canonical ids makes the receipt independent of cursor order.
    final int matched,alternatives,supported,blockedHere;
    final StateMatchR24 context;
    final Map<String,Object> firstVeto;
    final Merit best,second;
    final String chain;
    SettledRankR24(Entry incumbent,List<CertificateGateR27.Evidence> stronger,Map<String,Entry> pool){
        this(incumbent,stronger,pool,null);
    }
    SettledRankR24(Entry incumbent,List<CertificateGateR27.Evidence> stronger,Map<String,Entry> pool,
                   StateMatchR24 current){
        require(incumbent!=null&&pool.get(incumbent.e.policyHash)==incumbent&&!stronger.isEmpty());
        context=current;
        int n=incumbent.tape.length();
        SortedMap<String,Entry> sorted=new TreeMap<>();
        for(var e:stronger){
            Entry x=pool.get(e.policyHash);
            require(x!=null&&x.e==e&&x!=incumbent&&x.through==incumbent.through&&
                    sorted.put(e.policyHash,x)==null);
            n=Math.min(n,x.tape.length());
        }
        matched=n/24*24;alternatives=sorted.size();
        require(matched>=240);
        int count=0;Merit first=null,next=null;
        String proof=StatsR27.sha256(VERSION+"|"+incumbent.prefix+"|"+incumbent.digest+"|"+
                incumbent.through+"|"+matched+"|"+pool.size());
        if(context!=null)proof=StatsR27.sha256(proof+context.seal);
        int denied=0;Map<String,Object> risk=null;
        for(Entry x:sorted.values()){
            var score=new Merit(x,incumbent,matched,pool.size()-1,current);
            if(score.local!=null)proof=StatsR27.sha256(proof+JsonR27.write(score.local.describe()));
            proof=StatsR27.sha256(proof+x.e.policyHash+x.prefix+x.digest+Arrays.toString(score.priority));
            if(!(score.paired>0))continue;
            if(score.local!=null&&score.local.veto){
                denied++;
                if(risk==null){risk=score.local.describe();risk.put("experiment",x.e.policyHash);}
                continue;
            }
            count++;
            if(first==null||score.compareTo(first)<0){
                next=first;first=score;
            }else if(next==null||score.compareTo(next)<0)next=score;
        }
        supported=count;best=first;second=next;chain=proof;blockedHere=denied;firstVeto=risk;
    }
    Map<String,Object> describe(){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("method",VERSION);row.put("commonPeriods",matched);
        row.put("alternatives",alternatives);row.put("supported",supported);
        row.put("winner",best==null?null:best.describe());
        row.put("runnerUp",second==null?null:second.describe());
        if(context!=null){
            row.put(StateMatchR24.KEY,context.record());
            row.put("blockedInPattern",blockedHere);row.put("patternExample",firstVeto);
        }
        row.put("rollingWindowsAreDescriptive",true);
        row.put("replayHash",chain);
        return row;
    }
}
