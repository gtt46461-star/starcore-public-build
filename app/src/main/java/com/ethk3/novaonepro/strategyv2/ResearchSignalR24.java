package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Previously frozen forecasts can suggest where an error is located.
 * Read the full conditional distribution irrespective of action, rule or
 * profit. No record in this class is a qualification trial. A nomination
 * has no fitness, gets no inherited score and must be independently fit.
 */
final class ResearchSignalR24 {
    static final String INPUT="trajectorySourceR24",KEY="matureErrorR24",MEMORY="observationClockR24";
    static final String ABI="EXPOSED_CONDITIONAL_ERROR_1";
    static final int LIMIT=160,MIN=48,K=10;
    static final int WORK=LIMIT*40*K*24;
    final EvalContextR27 c;
    final int gen,target,stop;
    final long low,high,before;
    final Map<String,Object> summary=new LinkedHashMap<>();
    private final List<double[]> scored=new ArrayList<>();
    private final List<Long> closed=new ArrayList<>();
    private final List<Integer> index=new ArrayList<>();
    private final Set<String> ideas=new TreeSet<>(),strategies=new TreeSet<>(),owners=new TreeSet<>(),rules=new TreeSet<>();
    private long through=-1;
    private int acts;
    static void check(boolean b){if(!b)throw new IllegalStateException("R24_SIGNAL_BINDING");}
    static String hash(Object o){return StatsR27.sha256(JsonR27.write(o));}
    static long number(Object arg){
        check((arg instanceof Integer||arg instanceof Long));
        return ((Number)arg).longValue();
    }
    static Map<?,?> object(Object raw){check(raw instanceof Map);return (Map<?,?>)raw;}

    /** The last admitted row precedes both path discovery and the veto.
     * Only the predeclared fit part of the earliest inner TRAIN fold is visible. */
    static int fitEnd(ReplayDatasetR27 d,int begin,int end){
        int n=0;
        for(int t=begin;t<end;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(d.causal.depth(t)>=2)n++;
        }
        if(n<48)return -1;
        int split=begin;
        for(int i=0;i<n/2;split++)if(d.causal.depth(split)>=2)i++;
        return split;
    }
    static int upper(EvalContextR27 c){
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        return cuts==null?-1:fitEnd(c.data,cuts[0],cuts[1]);
    }
    ResearchSignalR24(EvalContextR27 c,int gen,int stop,long last){
        this.c=c;this.gen=gen;this.stop=stop;target=1+(gen-1)%K;
        var d=c.data;
        check(gen>0&&c.labels==d.draws&&!d.legacyIdentityR31&&stop>c.split.trainFrom+2&&stop<c.split.trainTo);
        low=Math.max(last+1,d.ordinals[c.split.trainFrom+2]);high=d.ordinals[stop-1];
        before=d.causal.before(stop);
        summary.put("abi",ABI);summary.put("target",target);summary.put("generation",gen);
        summary.put("dataset",d.datasetHash);summary.put("split",c.split.describe());summary.put("last",last);
        summary.put("low",low);summary.put("high",high);summary.put("before",before);summary.put("formal",false);
    }
    boolean add(int t,double[] p,PolicySpecR27 owner,int action,long settled){
        var d=c.data;
        if(t<c.split.trainFrom+2||t>=stop||d.ordinals[t]<low||d.ordinals[t]>high||
                d.ordinals[t]<=through||!d.recordedDrawKnownByR341(t,before)||d.causal.depth(t)<2||
                settled<d.knownAtR31[t]||settled>=before||index.size()>=LIMIT||target!=owner.position||action<0||action>1||p==null||p.length!=K)return false;
        double sum=0;
        for(double q:p){if(!(q>=0&&q<=1))return false;sum+=q;}
        if(Math.abs(sum-1)>1.e-8)return false;
        if(PolicyContractR30.controlOnly(owner)||!new FormulaMechanismR24(owner).substantive)return false;
        String key=owner.policyHash();
        if(owners.add(key)){
            var f=new FormulaMechanismR24(owner);
            ideas.add(f.idea);strategies.add(f.strategy);rules.add(owner.rule.name());
        }
        closed.add(settled);index.add(t);scored.add(p.clone());through=d.ordinals[t];acts+=action;
        return true;
    }
    // Estimate the conditional log-loss gradient in a proposed relation
    // using the whole simplex. No hit threshold, selection mask, terminal
    // position, digit identity or coefficient from the old asset is copied.
    private static final class Contrast {
        final int reference,direction;
        final boolean relative;
        final double[] correction=new double[K],info=new double[K],mass=new double[K];
        double held;
        Contrast(int code){
            reference=code%80/8;direction=code%8;relative=code<80;
        }
        void update(boolean training,boolean transition,int[] move,int[] source,int winner,double[] p){
            if(transition)for(int z=0;z<K;z++)correction[z]=StrictMath.exp(correction[z]/(1+info[z]));
            int mark=move[reference],chosen=-1;
            double denominator=0;
            Arrays.fill(mass,0);
            for(int s=0;s<K;s++){
                int z=TrajectoryTreeR24.token(relative,reference,s,s,move[s],mark,1<<s);
                if(source[s]==winner)chosen=z;
                double q=p[source[s]-1];
                if(training)mass[z]+=q;
                else denominator+=q*correction[z];
            }
            check(chosen>=0);
            if(training){
                for(int z=0;z<K;z++){
                    double q=Math.min(1,mass[z]);
                    correction[z]+=(z==chosen?1:0)-q;
                    info[z]+=q*(1-q);
                }
            }else held+=StrictMath.log(correction[chosen]/denominator);
        }
    }
    Map<String,Object> resolve(long blocked,String originals){
        int n=index.size();
        if(n<MIN)return null;
        var values=new LinkedHashMap<Integer,Contrast>();
        for(int k=0;k<20;k++)for(int dir=1;dir<=2;dir++){
            int code=k*8+dir;
            if((blocked&TrajectoryInductionR24.ban(code))==0)values.put(code,new Contrast(code));
        }
        int split=n/2,learned=0;
        long inner=c.data.causal.before(index.get(split));
        int[] forward=new int[K],inverse=new int[K],slots=new int[K];
        int[][] rows=c.data.draws;
        for(int i=0;i<n;i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            if(i<split){
                if(closed.get(i)>=inner||!c.data.recordedDrawKnownByR341(index.get(i),inner))continue;
                learned++;
            }
            int t=index.get(i),winner=rows[t][target-1];
            int[] a=rows[t-1],b=rows[t-2];
            for(int s=0;s<K;s++)slots[b[s]-1]=s;
            for(int s=0;s<K;s++){
                int j=slots[a[s]-1];forward[s]=j;inverse[j]=s;
            }
            for(var r:values.values())r.update(i<split,i==split,r.direction==1?forward:inverse,a,winner,scored.get(i));
        }
        if(learned<MIN/2)return null;
        summary.put("training",learned);summary.put("cut",inner);
        var evidence=new ArrayList<Object>();
        int selected=0;double largest=0;
        for(var candidate:values.entrySet()){
            double score=candidate.getValue().held;
            check(Double.isFinite(score));
            evidence.add(Arrays.asList(candidate.getKey(),score));
            if(score>largest){selected=candidate.getKey();largest=score;}
        }
        summary.put("n",n);summary.put("actions",acts);summary.put("through",through);
        summary.put("families",new ArrayList<>(ideas));summary.put("strategies",new ArrayList<>(strategies));
        summary.put("rules",new ArrayList<>(rules));summary.put("sources",new ArrayList<>(owners));
        summary.put("originals",originals);summary.put("blocked",blocked);summary.put("scores",evidence);
        summary.put("nomination",selected);summary.put("seal",hash(summary));
        return summary;
    }
    static long[] clock(Object saved){
        long[] values=new long[K];Arrays.fill(values,-1);
        if(saved==null)return values;
        Map<?,?> data=object(saved);
        check(ABI.equals(data.get("abi"))&&data.get("values") instanceof List);
        var from=(List<?>)data.get("values");
        check(from.size()==K&&hash(from).equals(data.get("seal")));
        for(int i=0;i<K;i++){values[i]=number(from.get(i));check(values[i]>=-1&&values[i]<Long.MAX_VALUE);}
        return values;
    }
    static Object readClock(Map<String,Object> stats){
        Object prior=stats.get(MEMORY);clock(prior);return prior;
    }
    static int inspect(Object source,EvalContextR27 c,int gen,long blocked,Object previous){
        if(source==null)return 0;
        int seat=(gen-1)%K;
        var m=object(source);
        var unsigned=new LinkedHashMap<Object,Object>(m);
        var seal=unsigned.remove("seal");
        check(hash(unsigned).equals(seal)&&ABI.equals(m.get("abi"))&&Boolean.FALSE.equals(m.get("formal"))
                &&number(m.get("generation"))==gen&&number(m.get("target"))==seat+1
                &&c.data.datasetHash.equals(m.get("dataset"))&&c.split.describe().equals(m.get("split"))
                &&blocked==number(m.get("blocked"))&&number(m.get("last"))==clock(previous)[seat]);
        var expected=new ResearchSignalR24(c,gen,upper(c),number(m.get("last")));
        long n=number(m.get("n")),through=number(m.get("through"));
        check(n>=MIN&&n<=LIMIT&&number(m.get("actions"))>=0&&number(m.get("actions"))<=n&&
                expected.before>0&&number(m.get("before"))==expected.before&&number(m.get("high"))==expected.high
                &&number(m.get("low"))==expected.low&&through>=expected.low+n-1&&through<=expected.high
                &&m.get("originals") instanceof String&&((String)m.get("originals")).matches("[0-9a-f]{64}"));
        int code=0;double best=0;long used=0;
        for(Object item:(List<?>)m.get("scores")){
            var point=(List<?>)item;
            int k=Math.toIntExact(number(point.get(0)));
            long bit=TrajectoryInductionR24.ban(k);
            double score=((Number)point.get(1)).doubleValue();
            check(((blocked|used)&bit)==0&&Double.isFinite(score));
            used|=bit;
            if(score>best){code=k;best=score;}
        }
        check((used|blocked)==(1L<<40)-1&&code==number(m.get("nomination")));
        return code;
    }
    static void consume(Map<String,Object> stats,EvalContextR27 c,int gen){
        var source=stats.get(INPUT);
        if(source==null||!stats.containsKey(TrajectoryStudyR24.KEY))return;
        var plan=object(stats.get(TrajectoryStudyR24.KEY));
        if(!plan.containsKey(KEY))return;
        check(hash(source).equals(plan.get(KEY)));
        long blocked=number(plan.get("blocked"));
        inspect(source,c,gen,blocked,stats.get(MEMORY));
        long[] progress=clock(stats.get(MEMORY));
        progress[(gen-1)%K]=number(object(source).get("through"));
        var cursor=new LinkedHashMap<String,Object>();
        var many=new ArrayList<Long>();for(long v:progress)many.add(v);
        cursor.put("abi",ABI);cursor.put("values",many);cursor.put("seal",hash(many));
        stats.put(MEMORY,cursor);
    }
}
