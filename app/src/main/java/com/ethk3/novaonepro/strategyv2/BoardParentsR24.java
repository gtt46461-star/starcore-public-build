package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Route the first ordinary repair, fusion and action slots to provenanced
 * whole-board parents, even when there is no second slot. The input is the
 * preceding population's TRAIN decisions, not its holdout, SELECT hit tape
 * or any live control. This is a diagnosis, never a qualification.
 */
final class BoardParentsR24 {
    static final String KEY="boardParentsR24",ABI="TRAIN_EXPOSURE_DRIFT_1";
    final BoardGrowthR24 growth;
    final Map<String,Object> entry=new LinkedHashMap<>();
    PolicySpecR27 repair,selector,left,right;
    // Extra or unmatched parent seats. A deferral has no prediction, no
    // synthetic parent and no monetary outcome. Keep it in the same sealed
    // discovery record as the fit and select counts, including after resume.
    static final String WAIT="jointParentWaitR24";
    static final String[] CODES={"REPAIR_PARENT","REPAIR_STUDY","PAIR_PARENT","PAIR_STUDY","RULE_PARENT","RULE_STUDY","RULE_USED"};
    static final String[] WHY={"缺少可修复的上代十位公式","修复比较未产生可执行子代",
            "缺少两个不同来源的十位父公式","融合比较未产生可执行子代",
            "缺少可评估出手时机的上代十位公式","时机比较未产生可执行规则","本轮已评估出手时机"};
    static boolean parent(BoardGrowthR24 growth,PolicySpecR27 p){
        return root(p)&&contract(p)&&!PolicyContractR30.controlOnly(p)&&p.meta!=null&&p.meta.generation<growth.generation;
    }
    static PolicySpecR27 defer(BoardGrowthR24 growth,String code){
        var stats=growth.stats;
        var wait=new LinkedHashMap<String,Object>();
        if(stats.containsKey(WAIT))wait.putAll(row(stats.get(WAIT)));
        long count=wait.containsKey(code)?((Number)wait.get(code)).longValue():0L;
        wait.put(code,Math.addExact(count,1L));
        stats.put(WAIT,wait);
        return null;
    }
    static PolicySpecR27 ordinary(IdeaFamilyR27.Context ctx,String id,StatsR27.SplitMix rng){
        var g=ctx.board;
        if("I10".equals(id)){
            if(!parent(g,ctx.champion))return defer(g,"REPAIR_PARENT");
            PolicySpecR27 p=g.repair(rng,ctx.champion);
            return p!=null?p:defer(g,"REPAIR_STUDY");
        }
        if("I11".equals(id)){
            List<PolicySpecR27> possible=new ArrayList<>();
            Set<PolicyAstR27.Node> independent=new HashSet<>();
            for(var p:ctx.archive)if(parent(g,p)&&blendable(p)&&independent.add(underlying(p.ast)))possible.add(p);
            if(possible.size()<2)return defer(g,"PAIR_PARENT");
            PolicySpecR27 p=g.join(possible,rng);
            return p!=null?p:defer(g,"PAIR_STUDY");
        }
        if(!"I13".equals(id))throw new IllegalArgumentException("R24_PARENT_SEAT");
        if(g.stats.containsKey(BoardTimingR24.KEY))return defer(g,"RULE_USED");
        PolicySpecR27 base=ctx.champion;
        if(!parent(g,base)||BoardMatchedR24.root(base.ast)||!g.freshAction(base)){
            base=null;
            for(var p:ctx.archive)if(parent(g,p)&&!BoardMatchedR24.root(p.ast)&&g.freshAction(p)){base=p;break;}
        }
        if(base==null)return defer(g,"RULE_PARENT");
        PolicySpecR27 p=BoardActionStudyR24.train(g,base);
        return p!=null?p:defer(g,"RULE_STUDY");
    }
    static void explainWait(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(WAIT))return;
        var wait=row(note.get(WAIT));int seen=0;
        out.append("\n十位研究暂缓 · 未计为新公式");
        for(int i=0;i<CODES.length;i++)if(wait.containsKey(CODES[i])){
            int n=count(wait,CODES[i],Integer.MAX_VALUE);check(n>0);seen++;
            out.append("\n").append(WHY[i]).append(" · ").append(n).append(" 次");
        }
        check(seen>0&&seen==wait.size());
    }
    static int[] widths(int n){
        // Never invent a long horizon from a partial block. Pair the
        // longest two disjoint samples available in addition to fixed scales.
        int largest=Math.min(4096,n/2),count=0;
        int[] result=new int[4];
        for(int w:new int[]{10,100,1000})if(w<largest)result[count++]=w;
        if(largest>=10)result[count++]=largest;
        return Arrays.copyOf(result,count);
    }

    // A K3 event at position i is represented by the double-centred
    // outer product (e_i - 1/10) x (membership - 3/10). For a uniform
    // permutation the normalized inner product is the correlation of two
    // submitted claims. The denominator is 189, including for self-pairs.
    static final class Block {
        final int[] cells=new int[100],sites=new int[10],symbols=new int[10];
        int valid,n;
        void put(int claim){
            if(claim==-1)return;
            valid++;
            if(claim==0)return;
            int site=(claim>>>11)-1,mask=claim&1023;
            if(site<0||site>=10||(claim&1024)!=0||Integer.bitCount(mask)!=3)
                throw new IllegalArgumentException("R24_PARENT_CLAIM");
            sites[site]++;n++;
            for(int m=mask;m!=0;m&=m-1){
                int digit=Integer.numberOfTrailingZeros(m);
                cells[10*site+digit]++;symbols[digit]++;
            }
        }
        long dot(Block other){
            long v=9L*n*other.n;
            for(int i=0;i<100;i++)v+=100L*cells[i]*other.cells[i];
            // The row sum is three times its signal count in each
            // operand, so centering the row term costs 10 * 3 * 3.
            for(int i=0;i<10;i++)v-=90L*sites[i]*other.sites[i]+10L*symbols[i]*other.symbols[i];
            return v;
        }
        // A single signal has unit squared length. Remove self-pairs
        // from the two within-window terms to reduce finite-sample bias.
        double distance(Block b){
            if(n<2||b.n<2)return 0.;
            double aa=(dot(this)-189L*n)/(189.*n*(n-1));
            double bb=(b.dot(b)-189L*b.n)/(189.*b.n*(b.n-1));
            return Math.max(0.,aa+bb-2.*dot(b)/(189.*n*b.n));
        }
        // Rank like-for-like changes, without allowing a nearly empty
        // short window to win by scale alone. For two independent samples
        // of uniform K3 claims the centred vector lives in 9 x 9 dimensions.
        // Its mean is zero and its second moment is I/81. This reference
        // variance is a ranking scale, not a p-value or a promotion test.
        double relativeChange(Block b){
            double change=distance(b);
            if(change==0.)return 0.;
            double reference=2./n/(n-1)+2./b.n/(b.n-1)+4./n/b.n;
            return 9.*change/Math.sqrt(reference);
        }
        double rateChange(Block b){
            if(valid==0||b.valid==0)return 0.;
            double p=(n+b.n)/(double)(valid+b.valid);
            if(p==0.||p==1.)return 0.;
            double d=n/(double)valid-b.n/(double)b.valid;
            return d*d/(p*(1.-p)*(1./valid+1./b.valid));
        }
    }
    static final class Window {
        final int width;
        final Block prior=new Block(),recent=new Block();
        Window(int width){this.width=width;}
        boolean valid(){return prior.valid*2>=width&&recent.valid*2>=width;}
        List<Object> note(PolicySpecR27 p){
            return Arrays.asList(p.policyHash(),width,prior.valid,prior.n,recent.valid,recent.n);
        }
    }
    static final class Path {
        final EvolutionLoopR27.Member m;
        final int start,end;
        final Window[] windows;
        final int[] acts=new int[2];
        Path(EvolutionLoopR27.Member member,EvalContextR27 c){
            m=member;start=c.split.trainFrom;end=c.split.trainTo;
            if(m.kept!=null)m.kept.verify(m,c);
            else if(m.trace==null||m.trace.position!=0||m.trace.from!=start||m.trace.to!=c.split.selectTo||
                    Double.compare(m.trace.temperature,m.tau)!=0)
                throw new IllegalStateException("R24_PARENT_TRACE");
            int length=end-start;
            int[] scales=widths(length);
            windows=new Window[scales.length];
            for(int i=0;i<scales.length;i++)windows[i]=new Window(scales[i]);
            for(int t=start;t<end;t++){
                if((t&127)==0)CooperativeContinuationR26.poll();
                int value=at(t);
                if(value>0)acts[t<start+length/2?0:1]++;
                for(Window w:windows)if(t>=end-2*w.width)
                    (t<end-w.width?w.prior:w.recent).put(value);
            }
        }
        int at(int t){
            if(t<start||t>=end)throw new IllegalArgumentException("R24_PARENT_CALENDAR");
            return claim(m,t);
        }
        int support(){return Math.min(acts[0],acts[1]);}
    }
    // Reject clones and disjoint-calendar accidents. A mixture is
    // contestable only on dates when both parents had an action.
    static final class Pair {
        final int[] common=new int[2];
        final long[] cross=new long[2];
        void put(int i,int x,int y){
            if(x<=0||y<=0)return;
            common[i]++;
            int k=Integer.bitCount(x&y&1023);
            cross[i]+=(x>>>11)==(y>>>11)?9*(10*k-9):9-10*k;
        }
        double residual(){
            double worst=Double.POSITIVE_INFINITY;
            for(int i=0;i<2;i++){
                if(common[i]<24)return 0.;
                double r=cross[i]/(189.*common[i]);
                worst=Math.min(worst,common[i]*(1.-r*r));
            }
            return worst;
        }
        List<Object> note(PolicySpecR27 a,PolicySpecR27 b){
            return Arrays.asList(a.policyHash(),b.policyHash(),common[0],cross[0],common[1],cross[1]);
        }
    }
    static boolean eligible(EvolutionLoopR27.Member m,int gen){
        var p=m.spec;
        return root(p)&&p.meta!=null&&p.meta.generation<gen&&m.tau==1.
                &&(m.kept!=null||m.trace!=null)&&contract(p)&&!PolicyContractR30.controlOnly(p);
    }

    private static int claim(EvolutionLoopR27.Member m,int t){
        int mask=m.kept!=null?m.kept.decision(t):MemberChoicesR24.choice(m.trace,t);
        if(mask<=0)return mask;
        int site=m.kept!=null?m.kept.at(t):m.trace.at(t);
        return mask|(site<<11);
    }
    private static boolean blendable(PolicySpecR27 p){
        // The existing mixture preserves the two scoring programs but
        // not an externally fitted timing rule. Never erase that rule.
        return !BoardBlendR24.blend(p.ast)&&!BoardMatchedR24.root(p.ast)&&p.program==null;
    }
    // Compare only the submitted choices in the opening third of TRAIN.
    // One crossing per date at most. Never inspect the realized numbers,
    // later score bands, future labels or an observer's current position.
    static int[] crossings(EvolutionLoopR27.Member selected,List<EvolutionLoopR27.Member> pool,int start,int end){
        int[] n=new int[4];
        int length=(end-start)/3;
        for(int j=0;j<length;j++){
            if((j&31)==0)CooperativeContinuationR26.poll();
            int at=start+j,base=claim(selected,at);
            if(base<=0)continue;
            int best=-1;
            for(var peer:pool){
                if(peer==selected)continue;
                int other=claim(peer,at);
                if(other<=0||(base>>>11)==(other>>>11))continue;
                best=Math.max(best,Integer.bitCount(base&other&1023));
                if(best==3)break;
            }
            if(best<0)continue;
            int i=j<length/2?0:2;
            n[i]++;if(best>0)n[i+1]++;
        }
        return n;
    }
    boolean permutationStudy;
    BoardParentsR24(BoardGrowthR24 g,List<EvolutionLoopR27.Member> previous){
        growth=g;
        var c=g.c;
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(g.generation<1||n<300||c.labels!=c.data.draws||ReplayEvaluatorR27.allowedRowsR24(end)!=end)return;
        var candidates=new ArrayList<EvolutionLoopR27.Member>();
        for(var m:previous)if(eligible(m,g.generation))candidates.add(m);
        if(candidates.isEmpty())return;
        long units=128L*n*candidates.size();
        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24("I11",units))return;
        candidates.sort(Comparator.comparing(EvolutionLoopR27.Member::hash));
        entry.put("abi",ABI);entry.put("dataset",c.data.datasetHash);entry.put("generation",g.generation);
        entry.put("scope","H_TRAIN");entry.put("formal",false);entry.put("independent",false);
        entry.put("positions",1023);entry.put("parents",candidates.size());
        entry.put("from",start);entry.put("to",end);entry.put("units",units);
        Path anchor=null,changed=null;
        Window levelWindow=null;PolicySpecR27 levelParent=null;
        double location=0.,pressure=0.;
        for(var member:candidates){
            var p=member.spec;
            var path=new Path(member,c);
            boolean available=!BoardMatchedR24.root(p.ast)&&g.freshAction(p);
            if(blendable(p)&&path.support()>=24&&(anchor==null||path.support()>anchor.support()))anchor=path;
            for(var w:path.windows)if(w.valid()){
                double score=w.prior.relativeChange(w.recent);
                if(score>location&&blendable(p)){
                    changed=path;repair=p;location=score;entry.put("I10",w.note(p));
                }
                // A stable density need not mean stable accuracy. Preserve
                // a fully observed native parent for a TRAIN-only audit
                // when there is no detectable change in exposure.
                if(available&&blendable(p)&&w.prior.n>=24&&w.recent.n>=24&&(levelWindow==null||
                        Math.min(w.prior.n,w.recent.n)>Math.min(levelWindow.prior.n,levelWindow.recent.n))){
                    levelWindow=w;levelParent=p;
                }
                double rate=w.prior.rateChange(w.recent);
                if(available&&rate>pressure){
                    selector=p;pressure=rate;entry.put("I13",w.note(p));
                }
            }
        }
        if(selector==null&&levelParent!=null){
            selector=levelParent;
            entry.put("I13",levelWindow.note(selector));
            entry.put("I13Steady",true);
        }
        if(changed!=null&&BoardMatchedR24.supported(repair)){
            int[] overlap=crossings(changed.m,candidates,start,end);
            permutationStudy=overlap[1]>0&&overlap[3]>0;
            entry.put("I10Overlap",Arrays.asList(repair.policyHash(),overlap[0],overlap[1],overlap[2],overlap[3],
                    permutationStudy?PermutationCreditR24.ABI:SiteContrastR24.ABI));
        }
        if(anchor!=null){
            double diversity=0.;
            for(var member:candidates){
                PolicySpecR27 a=anchor.m.spec,b=member.spec;
                if(!blendable(b)||member==anchor.m||underlying(a.ast).equals(underlying(b.ast))||
                        BoardPreferenceR24.base(a.ast).equals(BoardPreferenceR24.base(b.ast)))continue;
                var pair=new Pair();
                for(int t=start;t<end;t++){
                    if((t&127)==0)CooperativeContinuationR26.poll();
                    pair.put(t<start+n/2?0:1,anchor.at(t),claim(member,t));
                }
                if(pair.residual()>diversity){
                    left=a;right=b;diversity=pair.residual();entry.put("I11",pair.note(left,right));
                }
            }
        }
        g.stats.put(KEY,entry);
    }
    boolean supports(String id){return entry.containsKey(id);}
    PolicySpecR27 propose(String id,StatsR27.SplitMix rng){
        if(!supports(id)||entry.containsKey(id+"Result"))throw new IllegalStateException("R24_PARENT_ROLE");
        PolicySpecR27 p;
        if(id.equals("I10"))p=growth.repair(rng,repair,true,permutationStudy);
        else if(id.equals("I11"))p=growth.combine(rng,left,right);
        else if(id.equals("I13"))p=BoardActionStudyR24.train(growth,selector);
        else throw new IllegalArgumentException("R24_PARENT_ACTION");
        if(p!=null&&(!root(p)||!contract(p)||p.meta==null||p.meta.parents.isEmpty()))
            throw new IllegalStateException("R24_PARENT_LOST");
        entry.put(id+"Result",p==null?"NO_PROPOSAL":p.policyHash());
        return p;
    }
    private static int amount(Object v,int max){
        check(v instanceof Long||v instanceof Integer);
        long n=((Number)v).longValue();
        check(n>=0&&n<=max);
        return (int)n;
    }
    static void append(StringBuilder text,Map<String,Object> source,int gen,String dataset){
        if(!source.containsKey(KEY))return;
        check(source.get(KEY) instanceof Map);
        var m=row(source.get(KEY));
        check(ABI.equals(m.get("abi"))&&(dataset==null||dataset.equals(m.get("dataset")))&&"H_TRAIN".equals(m.get("scope"))
                &&Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent"))
                &&count(m,"generation",Integer.MAX_VALUE)==gen&&count(m,"positions",1023)==1023);
        int n=count(m,"to",Integer.MAX_VALUE)-count(m,"from",Integer.MAX_VALUE);
        int parents=count(m,"parents",Integer.MAX_VALUE);
        check(n>=300&&parents>0&&m.get("units") instanceof Long&&((Number)m.get("units")).longValue()==128L*n*parents);
        text.append("\n\n十位父公式研究 · 训练段 ").append(n).append(" 期，比较 ").append(parents)
                .append(" 条公式的选位和信号，未读取命中结果")
                .append("\n每组用相邻的两个窗口比较，各取 ").append(Arrays.toString(widths(n))).append(" 期");
        if(m.containsKey("I10Overlap"))check(m.containsKey("I10"));
        for(String id:new String[]{"I10","I11","I13"})if(m.containsKey(id)){
            var q=list(m.get(id),6);
            check(q.size()==6&&q.get(0) instanceof String&&q.get(0).toString().matches("[0-9a-f]{64}"));
            text.append("\n").append(q.get(0).toString(),0,10);
            if("I11".equals(id)){
                check(q.get(1) instanceof String&&q.get(1).toString().matches("[0-9a-f]{64}")&&!q.get(1).equals(q.get(0)));
                int a=amount(q.get(2),n/2),b=amount(q.get(4),n-n/2);
                check(a>=24&&b>=24);
                for(int i=0;i<2;i++){
                    Object v=q.get(3+2*i);
                    long bound=189L*(i==0?a:b);
                    check(v instanceof Long&&((Number)v).longValue()>-bound&&((Number)v).longValue()<bound);
                }
                text.append(" × ").append(q.get(1).toString(),0,10)
                    .append(" · 跨机制融合，两段共同信号 ").append(a).append(" / ").append(b);
            }else{
                int w=amount(q.get(1),n/2);
                check(Arrays.binarySearch(widths(n),w)>=0);
                boolean steady="I13".equals(id)&&Boolean.TRUE.equals(m.get("I13Steady"));
                if(steady){
                    int a=amount(q.get(2),w),b=amount(q.get(4),w);
                    int x=amount(q.get(3),a),y=amount(q.get(5),b);
                    check(x>=24&&y>=24&&(long)x*b==(long)y*a);
                }
                text.append("I10".equals(id)?" · 选位与组合变化":steady?" · 信号频率持平，复核命中变化":" · 信号密度变化").append("，相邻两段各 ").append(w).append(" 期");
                for(int i=0;i<2;i++){
                    int valid=amount(q.get(2+2*i),w);
                    check(2*valid>=w);
                    text.append(i==0?"，信号 ":" → ").append(amount(q.get(3+2*i),valid)).append('/').append(valid);
                }
            }
            if("I10".equals(id)&&m.containsKey("I10Overlap")){
                var v=list(m.get("I10Overlap"),6);
                check(v.size()==6&&q.get(0).equals(v.get(0)));
                int a=amount(v.get(1),n/6),b=amount(v.get(2),a);
                int c=amount(v.get(3),n/3-n/6),d=amount(v.get(4),c);
                boolean crossed=b>0&&d>0;
                check((crossed?PermutationCreditR24.ABI:SiteContrastR24.ABI).equals(v.get(5)));
                text.append("\n训练前段 · 不同位置同日出号且重码 ").append(b).append('/').append(a)
                        .append(" → ").append(d).append('/').append(c)
                        .append(crossed?" · 提议按合法分配核对":" · 提议四窗偏差核对");
            }
            Object result=m.get(id+"Result");
            if(result==null)text.append(" · 未分配名额");
            else if("NO_PROPOSAL".equals(result))text.append(" · 未产生新提案");
            else{
                check(result instanceof String&&result.toString().matches("[0-9a-f]{64}"));
                text.append(" · 提案 ").append(result.toString(),0,10).append("，仍须筛选");
            }
        }
    }
}
