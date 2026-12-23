package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A fit of the cross-position residual does not imply a better K3 decision.
 * After its existing held-out probability test, run the ONE proposed selector
 * and the unmodified reference over the same TRAIN calendar. Neither selector
 * sees the other one's timings. The later half can veto, never nominate.
 */
final class BoardActionPairR24 {
    static final String KEY="jointReadoutPairR24",ABI="K3_TIMING_PAIR_1";
    static final String APPLIED="BOTH_INTERVALS",VETO="KEEP_ORIGINAL";
    static final int MIN=WinEnvelopeR24.MIN;
    private BoardActionPairR24(){}

    static final String SITE="siteInnovationR24";
    static final String MATCHED="sameDateChoiceR24";
    static final class Window {
        final int[] reasons=new int[5];
        List<Integer> decisions(){return Arrays.asList(reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]);}
        void unpack(Object raw){
            var source=list(raw,5);int total=0;
            for(int i=0;i<5;i++){reasons[i]=val(source,i,both-total);total+=reasons[i];}
            check(total==both&&reasons[4]==switched);
        }
        int rows,missing,both,switched,rescued,lost,added,addedHits,removed,removedHits;
        int nativeHits,childHits,unmatched;
        void add(boolean original,boolean child,boolean different,int a,int b){
            rows++;
            if(original)nativeHits+=a;
            if(child)childHits+=b;
            if(original&&child){
                both++;
                if(different){
                    switched++;
                    if(a<b)rescued++;
                    if(a>b)lost++;
                }else if(a!=b)throw new IllegalArgumentException("R24_PAIR_SAME_SITE");
            }else if(child){added++;addedHits+=b;}
            else if(original){removed++;removedHits+=a;}
        }
        int actions(){return both+added;}
        int gain(){return 100*(childHits-nativeHits)-MIN*(added-removed);}
        boolean supports(){
            // These tests establish only directional evidence. The existing
            // registration, full selection and future gates remain separate.
            return unmatched==0&&rows>=50&&both+removed>=24&&actions()>=24&&switched>0&&
                    rescued>lost&&gain()>0&&
                    (long)childHits*(both+removed)>(long)nativeHits*actions();
        }
        List<Integer> values(){
            return Arrays.asList(rows,missing,both,switched,rescued,lost,added,addedHits,removed,
                    removedHits,nativeHits,childHits,unmatched);
        }
        static Window read(Object o){
            var z=list(o,13);Window w=new Window();
            w.rows=val(z,0,10000);w.missing=val(z,1,10000-w.rows);
            w.both=val(z,2,w.rows);w.switched=val(z,3,w.both);
            w.rescued=val(z,4,w.switched);w.lost=val(z,5,w.switched-w.rescued);
            w.added=val(z,6,w.rows-w.both);w.addedHits=val(z,7,w.added);
            w.removed=val(z,8,w.rows-w.both-w.added);w.removedHits=val(z,9,w.removed);
            w.nativeHits=val(z,10,w.both+w.removed);w.childHits=val(z,11,w.both+w.added);
            w.unmatched=val(z,12,w.missing);
            int common=w.nativeHits-w.removedHits-w.lost;
            check(common>=0&&common==w.childHits-w.addedHits-w.rescued&&common<=w.both-w.rescued-w.lost);
            return w;
        }
    }
    static int val(List<?> row,int i,int max){
        long u=ResearchSignalR24.number(row.get(i));check(u>=0&&u<=max);return (int)u;
    }
    static boolean retain(Window first,Window later){
        if(!first.supports()||!later.supports())return false;
        // Do not increase the measured swing when changing a readout.
        // Integer cross-products keep both varying action denominators exact.
        long x=first.both+first.removed,y=later.both+later.removed;
        long a=first.actions(),b=later.actions();
        long before=Math.abs(first.nativeHits*y-later.nativeHits*x);
        long after=Math.abs(first.childHits*b-later.childHits*a);
        return after*x*y<=before*a*b||100*after<3*a*b;
    }

    static boolean retain(Window early,Window late,boolean signal){
        if(!retain(early,late))return false;
        if(!signal)return true;
        // A new signal-conditioned repair needs its own positive bands.
        // A less bad late segment or merely fewer attempts cannot pass.
        long a=early.actions(),b=late.actions();
        return 100L*early.childHits>=MIN*a&&100L*late.childHits>=MIN*b&&
                100L*Math.abs(early.childHits*b-late.childHits*a)<3L*a*b;
    }

    static boolean identical(Window w){
        return w.unmatched==0&&w.added==0&&w.removed==0&&w.childHits-w.nativeHits==w.rescued-w.lost;
    }
    static boolean sameDate(Window a,Window b){
        return identical(a)&&identical(b)&&retain(a,b,true);
    }
    static Window compare(BoardGrowthR24 g,ReplayEvaluatorR27.Trace parent,ReplayEvaluatorR27.Trace child,int start,int limit){
        var c=g.c;
        if(start<c.split.trainFrom||start>=limit||limit>c.split.trainTo||
                parent.to!=c.split.trainTo||child.to!=parent.to||parent.from!=c.split.trainFrom||
                child.from!=parent.from||parent.position!=DOMAIN||child.position!=DOMAIN)
            throw new IllegalArgumentException("R24_K3_TRAIN_CALENDAR");
        Window w=new Window();
        for(int t=start;t<limit;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!g.allowed(t,limit)){w.missing++;continue;}
            // Ineligible / unavailable is not a deliberate abstention.
            // Censoring just one of the streams cannot win a comparison.
            if(parent.skipped[t]||child.skipped[t]){
                if(parent.skipped[t]!=child.skipped[t])w.unmatched++;
                w.missing++;continue;
            }
            int i=parent.at(t),j=child.at(t);
            if(i==j){
                for(int k=0;k<3;k++)if(parent.k3[3*t+k]!=child.k3[3*t+k])
                    throw new IllegalStateException("R24_READOUT_CHANGED_SET");
                if(Double.compare(parent.pHit[t],child.pHit[t])!=0||parent.hit[t]!=child.hit[t])
                    throw new IllegalStateException("R24_READOUT_CHANGED_MASS");
            }
            w.add(parent.act[t],child.act[t],i!=j,parent.hit[t],child.hit[t]);
            if(parent.act[t]&&child.act[t]&&child.switchReasons!=null){
                int code=child.switchReasons[t];
                if(code<1||code>5||(code==5)!=(i!=j))throw new IllegalArgumentException("R24_MATCHED_REASON");
                w.reasons[code-1]++;
            }
        }
        return w;
    }
    static long bill(PolicySpecR27 a,PolicySpecR27 b,int n){
        return CreationBudgetR31.costUnits(a,n)+CreationBudgetR31.costUnits(b,n)+64L*n;
    }

    static Node challenge(BoardGrowthR24 g,Node original,Node chosen,PolicySpecR27 incumbent,
                          String family,int start,int mid,Map<String,Object> trial){
        if(chosen.equals(original))return original;
        if(!BoardPreferenceR24.OP.equals(chosen.op)||!valid(chosen)||!valid(original)
                ||!underlying(chosen).equals(underlying(original)))
            throw new IllegalArgumentException("R24_K3_GRAPH");
        var c=g.c;
        int end=c.split.trainTo;
        if(ReplayEvaluatorR27.allowedRowsR24(end)!=end||start<c.split.trainFrom||mid<=start||mid>=end)
            throw new IllegalArgumentException("R24_K3_CUT");
        var meta=IdeaFamilyR27.meta(family,"GENERATE",g.generation,0L,"训练段选位对照");
        var old=incumbent==null?policy(original,meta):incumbent;
        var next=policy(chosen,meta);
        if(!contract(old)||!old.ast.equals(original))
            throw new IllegalArgumentException("R24_K3_PARENT");
        long work=bill(old,next,end-c.split.trainFrom);
        var paired=new LinkedHashMap<String,Object>();trial.put(KEY,paired);
        paired.put("scope","H_TRAIN");paired.put("abi",ABI);
        boolean matched=BoardMatchedR24.root(chosen);
        if(matched){
            if(!BoardMatchedR24.supported(old)||!BoardMatchedR24.restore(chosen).equals(old.ast))
                throw new IllegalArgumentException("R24_MATCHED_PAIR_IDENTITY");
            paired.put("sameDate",BoardMatchedR24.ABI);
            if(SiteContrastR24.root(chosen))paired.put("siteBaseline",SiteContrastR24.ABI);
            if(PermutationCreditR24.root(chosen))paired.put(PermutationCreditR24.KEY,PermutationCreditR24.ABI);
        }
        boolean signal=BoardSignalR24.member(chosen);
        if(signal)paired.put("signalRepair",BoardSignalR24.ABI);
        paired.put("original",old.policyHash());paired.put("derived",next.policyHash());
        paired.put("cuts",Arrays.asList(start,mid,end));
        if(c.labels!=c.data.draws||!g.budget.quoteR24(work,work,false)){
            paired.put("state",c.labels==c.data.draws?"WAIT_BUDGET":"NON_ORIGINAL_LABELS");return original;
        }
        var space=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (128L<<10)+c.data.size()*512L,()->Thread.currentThread().isInterrupted());
        if(!space.acquired())throw new MemoryBudgetR31.CapacityWait(space.reason);
        try(var lease=space.lease){
            if(!g.budget.reserveComparisonR24(family,work)){
                paired.put("state","WAIT_BUDGET");return original;
            }
            long version=c.cache.modelSourceVersion();
            paired.put("units",work);paired.put("state","RESERVED");
            var a=ReplayEvaluatorR27.ruleTrainR24(old,c,1.,end);
            var b=ReplayEvaluatorR27.ruleTrainR24(next,c,1.,end);
            if(original.modelPositions!=0&&version!=c.cache.modelSourceVersion())
                throw new ModelSurfaceProviderR30.Blocked("PUBLICATION_CHANGED_DURING_BOARD");
            var left=compare(g,a,b,start,mid);
            var right=compare(g,a,b,mid,end);
            paired.put("before",left.values());paired.put("after",right.values());
            if(matched){
                paired.put("earlyDecision",left.decisions());paired.put("lateDecision",right.decisions());
            }
            boolean ok=matched?sameDate(left,right):retain(left,right,signal);
            paired.put("state",ok?APPLIED:VETO);
            return ok?chosen:original;
        }
    }

    static void publish(Map<String,Object> summary,Object trials){
        if(!(trials instanceof List))return;
        // Per-experiment statistics stay in the generation receipt. Do not
        // merge adjacent opportunities into an apparent portfolio win rate.
        int tested=0,accepted=0,wait=0,rescued=0,lost=0,added=0,removed=0,skipped=0,switched=0;
        int[] reasons=new int[5];int locked=0;
        int sites=0,approved=0,changes=0,gain=0,debit=0;
        int assignments=0,retained=0,shift=0,saved=0,harm=0;
        for(Object raw:(List<?>)trials){
            if(!(raw instanceof Map)||!((Map<?,?>)raw).containsKey(KEY))continue;
            var trial=row(raw);var p=row(trial.get(KEY));
            check(ABI.equals(p.get("abi"))&&"H_TRAIN".equals(p.get("scope"))&&
                    "H_TRAIN".equals(trial.get("scope"))&&((Number)trial.get("positions")).intValue()==1023);
            boolean centered=p.containsKey("siteBaseline");
            check(centered==trial.containsKey("siteBaseline"));
            if(centered)check(SiteContrastR24.ABI.equals(p.get("siteBaseline"))&&
                    SiteContrastR24.ABI.equals(trial.get("siteBaseline"))&&BoardMatchedR24.ABI.equals(p.get("sameDate")));
            boolean credit=p.containsKey(PermutationCreditR24.KEY);
            check(credit==trial.containsKey(PermutationCreditR24.KEY));
            if(credit)check(centered&&PermutationCreditR24.ABI.equals(p.get(PermutationCreditR24.KEY))&&
                    PermutationCreditR24.ABI.equals(trial.get(PermutationCreditR24.KEY)));
            String state=String.valueOf(p.get("state"));
            if("WAIT_BUDGET".equals(state)||"NON_ORIGINAL_LABELS".equals(state)){
                check(!p.containsKey("units")&&!p.containsKey("before")&&!p.containsKey("after"));wait++;continue;
            }
            check((APPLIED.equals(state)||VETO.equals(state))&&ResearchSignalR24.number(p.get("units"))>0);
            var a=Window.read(p.get("before"));var b=Window.read(p.get("after"));
            var cuts=list(p.get("cuts"),3);
            int from=val(cuts,0,10000),mid=val(cuts,1,10000),end=val(cuts,2,10000);
            check(from<mid&&mid<end&&mid-from==a.rows+a.missing&&end-mid==b.rows+b.missing);
            boolean signal=p.containsKey("signalRepair");
            check(!signal||BoardSignalR24.ABI.equals(p.get("signalRepair")));
            boolean matched=p.containsKey("sameDate");
            check(!matched||!signal&&BoardMatchedR24.ABI.equals(p.get("sameDate")));
            if(centered){
                sites++;if(APPLIED.equals(state))approved++;
                changes+=a.switched+b.switched;gain+=a.rescued+b.rescued;debit+=a.lost+b.lost;
                if(credit){
                    assignments++;if(APPLIED.equals(state))retained++;
                    shift+=a.switched+b.switched;saved+=a.rescued+b.rescued;harm+=a.lost+b.lost;
                }
            }
            if(matched){
                a.unpack(p.get("earlyDecision"));b.unpack(p.get("lateDecision"));locked++;
                for(int j=0;j<5;j++)reasons[j]+=a.reasons[j]+b.reasons[j];
            }else check(!p.containsKey("earlyDecision")&&!p.containsKey("lateDecision"));
            check((matched?sameDate(a,b):retain(a,b,signal))==APPLIED.equals(state));
            tested++;if(APPLIED.equals(state))accepted++;
            for(Window w:Arrays.asList(a,b)){
                switched+=w.switched;rescued+=w.rescued;lost+=w.lost;
                added+=w.added;removed+=w.removed;skipped+=w.missing;
            }
        }
        if(assignments>0)summary.put(PermutationCreditR24.KEY,
                Arrays.asList(PermutationCreditR24.ABI,assignments,retained,shift,saved,harm));
        if(sites>0)summary.put(SITE,Arrays.asList(SiteContrastR24.ABI,sites,approved,changes,gain,debit));
        if(locked>0)summary.put(MATCHED,Arrays.asList(BoardMatchedR24.ABI,locked,reasons[0],reasons[1],reasons[2],reasons[3],reasons[4]));
        if(tested+wait>0)summary.put(KEY,Arrays.asList(ABI,tested,accepted,wait,switched,rescued,lost,added,removed,skipped));
    }
    static void append(StringBuilder text,Map<String,Object> summary){
        check(!summary.containsKey(PermutationCreditR24.KEY)||summary.containsKey(SITE));
        if(!summary.containsKey(KEY)){check(!summary.containsKey(SITE));return;}
        check(!summary.containsKey(SITE)||summary.containsKey(MATCHED));
        var s=list(summary.get(KEY),10);
        check(ABI.equals(s.get(0)));
        int n=val(s,1,100000),ok=val(s,2,n),deferred=val(s,3,100000);
        int range=10000*n,switched=val(s,4,range),plus=val(s,5,switched),minus=val(s,6,switched-plus);
        int add=val(s,7,range-switched),remove=val(s,8,range-switched-add);
        int gaps=val(s,9,range-switched-add-remove);
        check(n+deferred>0&&plus>=2*ok);
        text.append("\n训练段选位对照 · 比较 ").append(n).append(" 条 · 两段均改善 ").append(ok).append(" 条");
        if(n>0)text.append("\n同时出号且换位 ").append(switched).append(" 次 · 挽回 ").append(plus)
                .append(" · 丢失 ").append(minus)
                .append("\n新增出号 ").append(add).append(" 次 · 放弃 ").append(remove)
                .append(" 次 · 不可比 ").append(gaps).append(" 次");
        if(summary.containsKey(MATCHED)){
            var q=list(summary.get(MATCHED),7);check(BoardMatchedR24.ABI.equals(q.get(0)));
            int programs=val(q,1,n),total=0;int[] reasons=new int[5];
            check(programs>0);
            for(int i=0;i<5;i++){reasons[i]=val(q,2+i,10000*programs-total);total+=reasons[i];}
            check(reasons[4]<=switched);
            text.append("\n同日换位对照 · ").append(programs).append(" 条 · 同时出号 ").append(total)
                    .append(" 次\n只有原位过线 ").append(reasons[0]).append(" · 仍在积累 ").append(reasons[1])
                    .append("\n支持原位 ").append(reasons[2]).append(" · 证据不足 ").append(reasons[3])
                    .append(" · 实际改选 ").append(reasons[4]);
            if(summary.containsKey(SITE)){
                var c=list(summary.get(SITE),6);check(SiteContrastR24.ABI.equals(c.get(0)));
                int count=val(c,1,programs),kept=val(c,2,Math.min(count,ok));
                int changed=val(c,3,reasons[4]),up=val(c,4,Math.min(changed,plus));
                int down=val(c,5,Math.min(changed-up,minus));
                check(count>0&&up>=2*kept&&ok-kept<=n-count&&
                        plus-up+minus-down<=switched-changed);
                text.append("\n其中四窗位置修正 ").append(count).append(" 条 · 两段通过 ").append(kept)
                        .append("\n换位 ").append(changed).append(" 次 · 挽回 ").append(up).append(" · 丢失 ").append(down);
                if(summary.containsKey(PermutationCreditR24.KEY)){
                    var r=list(summary.get(PermutationCreditR24.KEY),6);
                    check(PermutationCreditR24.ABI.equals(r.get(0)));
                    int assessed=val(r,1,count),retained=val(r,2,Math.min(assessed,kept));
                    int shift=val(r,3,Math.min(changed,assessed*10000));
                    int saved=val(r,4,Math.min(up,shift)),harm=val(r,5,Math.min(down,shift-saved));
                    check(assessed>0&&saved>=2*retained&&kept-retained<=count-assessed&&
                            up-saved>=2*(kept-retained)&&up-saved+down-harm<=changed-shift&&
                            changed-shift<=10000*(count-assessed));
                    text.append("\n其中按号码唯一分配核对 ").append(assessed)
                            .append(" 条 · 两段通过 ").append(retained)
                            .append("\n换位 ").append(shift).append(" 次 · 挽回 ").append(saved)
                            .append(" · 丢失 ").append(harm);
                }
            }
        }
        if(deferred>0)text.append("\n未执行对照 ").append(deferred).append(" 条 · 沿用原选位");
    }
}
