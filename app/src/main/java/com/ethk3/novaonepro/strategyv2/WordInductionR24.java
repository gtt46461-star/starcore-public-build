package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Grow noncommuting permutation programs on an earlier part of TRAIN. The
 * later part of TRAIN may veto or confirm the frozen program, never refit it.
 * Both precede the original two veto blocks, SELECT and independent holds.
 * The beam has a separate search account from symbolic expression comparisons.
 */
final class WordInductionR24 {
    static final String KEY = "permutationGrammar", ABI = "R24_PERMUTATION_WORD_1";
    static final int WIDTH = 4, MAX_TRIALS = 2 * (ALPHABET + (LIMIT-2)*WIDTH) * (ALPHABET-1);
    private static final double PENALTY = StrictMath.log(2.0 * 3 * MAX_TRIALS);
    private final Frame[] frames;
    private final int[] outcomes;
    private final int anchor, early;
    private final Grammar grammar;
    private final Map<String,Object> report = new LinkedHashMap<>();
    private final Fit nullFit;
    private final Counts nullTest;
    private final List<PolicyAstR27.Node> selected = new ArrayList<>(2);

    static double charge(PolicyAstR27.Node n) {
        if (supports(n.op)) return PENALTY;
        double cost=0;
        for (PolicyAstR27.Node child:n.kids) cost+=charge(child);
        return cost;
    }

    static long cost(int rows) {
        return (long) rows * (MAX_TRIALS * (LIMIT + 1L) + 120 + 2*LIMIT);
    }

    /**
     * For a predicted set of k slots the symmetry null assigns k/10. A tilt b
     * multiplies each member's probability by exp(b) and renormalizes over all
     * ten slots. Aggregate by k so that large orbits never get free hits.
     */
    static final class Counts {
        final int[] size = new int[10];
        int hits;
        void add(int k, boolean hit) {
            size[k-1]++;
            if (hit) hits++;
        }
        double gain(double b) {
            double z = b * hits;
            double ratio = StrictMath.exp(b)-1;
            for(int i=0; i<10; i++) if(size[i]>0)
                z -= size[i] * StrictMath.log1p(ratio * (i+1)/10.);
            return z;
        }
        Fit fit() {
            double b=0;
            for(int pass=0; pass<8; pass++) {
                double g=hits-b, info=1, odds=StrictMath.exp(b);
                for(int i=0; i<10; i++) if(size[i]>0) {
                    double p=odds*(i+1)/(9-i+odds*(i+1));
                    g-=size[i]*p;
                    info+=size[i]*p*(1-p);
                }
                b=Math.max(-4.,Math.min(4.,b+g/info));
            }
            return new Fit(b, gain(b)-b*b/2.);
        }
        List<Integer> encode() {
            List<Integer> out=new ArrayList<>(11);
            for(int k:size)out.add(k);
            out.add(hits);
            return out;
        }
    }
    private static final class Fit {
        final double tilt, evidence;
        Fit(double b,double score) {tilt=b;evidence=score;}
    }
    private static final class Program {
        final int code;
        final Counts sample;
        final Fit fit;
        Program(int c,Counts a) {code=c;sample=a;fit=a.fit();}
    }

    private WordInductionR24(ReplayDatasetR27 data,int[] rows,int fit,int target,int anchor,Grammar grammar) {
        if(!PolicyAstR27.pos(target)||!PolicyAstR27.pos(anchor)||fit<128||fit>256||fit>rows.length)
            throw new IllegalArgumentException("R24_WORD_FIT");
        early=fit*2/3;
        this.anchor=anchor;
        this.grammar=grammar;
        if(target!=anchor)throw new IllegalArgumentException("R24_WORD_ANCHOR");
        frames=new Frame[fit];
        outcomes=new int[fit];
        int[] reference=new int[30];
        for(int i=0;i<fit;i++){
            int t=rows[i];
            if((i>0&&t<=rows[i-1])||!data.causal.label(t)||!data.causal.consecutive(t,HISTORY))
                throw new IllegalArgumentException("R24_WORD_PREFIX");
            Frame frame=frames[i]=new Frame();
            frame.load(data.draws,t);
            int y=data.draws[t][target-1];
            for(int j=0;j<10;j++)if(y==data.draws[t-1][j])outcomes[i]=j;
            if(i<early)for(int lag=1;lag<=3;lag++)for(int j=0;j<10;j++)
                if(y==data.draws[t-lag][j])reference[(lag-1)*10+j]++;
        }
        int best=bestReference(reference,early);
        nullFit=singleton(early,reference[best]).fit();
        nullTest=new Counts();
        for(int i=early;i<fit;i++){
            int t=rows[i];
            nullTest.add(1,data.draws[t][target-1]==data.draws[t-1-best/10][best%10]);
        }
        report.put("version",ABI);
        report.put("grammar",grammar.kind);report.put("omittedRootLag",grammar.omit);
        report.put("anchor",anchor);report.put("target",target);
        report.put("grow",early);report.put("check",fit-early);
        report.put("through",data.ordinals[rows[fit-1]]);
        report.put("growThrough",data.ordinals[rows[early-1]]);
        report.put("checkFrom",data.ordinals[rows[early]]);
        List<Integer> counts=new ArrayList<>(30);
        for(int x:reference)counts.add(x);
        report.put("lagControls",counts);
        report.put("baseline",best);report.put("baselineCheckHits",nullTest.hits);
        report.put("chargeNats",PENALTY);
        report.put(PATH,grow(PATH));
        report.put(CYCLE,grow(CYCLE));
    }

    private static Counts singleton(int n,int hits) {
        Counts stats=new Counts();stats.size[0]=n;stats.hits=hits;return stats;
    }
    private static int bestReference(int[] hit,int n) {
        int selected=0;
        double best=Double.NEGATIVE_INFINITY;
        for(int i=0;i<hit.length;i++){
            double v=singleton(n,hit[i]).fit().evidence;
            if(v>best){selected=i;best=v;}
        }
        return selected;
    }
    private Counts measure(String op,int code,int first,int last) {
        Counts c=new Counts();
        boolean path=PATH.equals(op);
        for(int i=first;i<last;i++){
            Frame f=frames[i];
            if(path)c.add(1,f.walk(anchor-1,code)==outcomes[i]);
            else{
                int orbit=f.orbit(anchor-1,code);
                c.add(Integer.bitCount(orbit),(orbit&(1<<outcomes[i]))!=0);
            }
        }
        return c;
    }
    private static final Comparator<Program> ORDER=(a,b)-> {
        int c=Double.compare(b.fit.evidence,a.fit.evidence);
        return c!=0?c:Integer.compare(a.code,b.code);
    };

    /**
     * Operators act left to right. Chains extend one discovered prefix.
     * Conjugation g w g^-1 tests the same relation in a different frame.
     * A commutator g h g^-1 h^-1 isolates noncommuting transformations:
     * whenever the two changes commute its endpoint is the identity.
     * Families are still keyed from executable semantics, never these lane names.
     */
    static final class Grammar {
        final int offset, omit;
        final String kind;
        Grammar(int offset,int omit){
            if(omit<0||omit>3||offset!=0&&offset!=3&&offset!=7)
                throw new IllegalArgumentException("R24_WORD_GRAMMAR");
            this.offset=offset;this.omit=omit;
            kind=offset==0?"COMPOSITION":offset==3?"CONJUGATION":"COMMUTATOR";
        }
        private static void add(List<Integer> out,String op,int code) {
            if(valid(op,1,code)&&!out.contains(code))out.add(code);
        }
        List<Integer> next(String op,List<Integer> prefixes){
            List<Integer> result=new ArrayList<>();
            for(int prefix:prefixes){
                int first=prefix&7;
                if(length(prefix)==1 && (first+1)/2==omit)continue;
                for(int letter=1;letter<=ALPHABET;letter++){
                    int candidate;
                    if(offset==0 || offset==7 && length(prefix)>1) {
                        candidate=append(prefix,letter);
                    }else{
                        if((first+1)/2==(letter+1)/2)continue;
                        if(length(prefix)==1){
                            candidate=append(append(prefix,letter),inverse(prefix));
                            if(offset==7)candidate=append(candidate,inverse(letter));
                        }else{
                            candidate=append((prefix<<3)|letter,inverse(letter));
                        }
                    }
                    // The same orbit can be read backwards. Its inverse
                    // starts at the final map. Test both orientations before
                    // the canonical code discards one of the two roots.
                    if(length(prefix)==1 && CYCLE.equals(op) && ((reverse(candidate)&7)+1)/2==omit)continue;
                    add(result,op,candidate);
                }
            }
            return result;
        }
    }
    private static List<Integer> initial() {
        List<Integer> list=new ArrayList<>();
        for(int letter=1;letter<=ALPHABET;letter++)list.add(letter);
        return list;
    }
    private static boolean admitted(double growGain,double checkGain) {
        return growGain>PENALTY && checkGain>StrictMath.log(2.);
    }
    private Map<String,Object> grow(String kind) {
        Program leader=null;
        List<Integer> beam=initial();
        List<List<Integer>> branches=new ArrayList<>();
        int attempts=0;
        for(int depth=2;depth<=LIMIT;depth++){
            List<Program> population=new ArrayList<>();
            for(int word:grammar.next(kind,beam)){
                CooperativeContinuationR26.poll();
                population.add(new Program(word,measure(kind,word,0,early)));
            }
            if(population.isEmpty())break;
            attempts+=population.size();
            population.sort(ORDER);
            if(leader==null||ORDER.compare(population.get(0),leader)<0)leader=population.get(0);
            beam=new ArrayList<>();
            for(int i=0;i<Math.min(WIDTH,population.size());i++)
                beam.add(population.get(i).code);
            branches.add(beam);
        }
        if(leader==null||attempts>MAX_TRIALS/2)throw new IllegalStateException("R24_WORD_BEAM");
        Counts hold=measure(kind,leader.code,early,frames.length);
        double growth=leader.fit.evidence-nullFit.evidence;
        double later=hold.gain(leader.fit.tilt)-Math.max(0,nullTest.gain(nullFit.tilt));
        boolean keep=admitted(growth,later);
        if(keep)selected.add(PolicyAstR27.leaf(kind,anchor,leader.code));
        Map<String,Object> trace=new LinkedHashMap<>();
        trace.put("frontiers",branches);trace.put("attempts",attempts);
        trace.put("word",leader.code);trace.put("expression",explain(kind,anchor,leader.code));
        trace.put("growCounts",leader.sample.encode());trace.put("checkCounts",hold.encode());
        trace.put("tilt",leader.fit.tilt);trace.put("excessFitNats",growth);
        trace.put("excessCheckNats",later);trace.put("acceptedInput",keep);
        return trace;
    }

    static List<PolicyAstR27.Node> discover(ReplayDatasetR27 data,int[] rows,int fit,int target,int anchor,Map<String,Object> record) {
        return discover(data,rows,fit,target,anchor,record,0,0);
    }
    static List<PolicyAstR27.Node> discover(ReplayDatasetR27 data,int[] rows,int fit,int target,int anchor,
                                           Map<String,Object> record,int offset,int omit) {
        WordInductionR24 model=new WordInductionR24(data,rows,fit,target,anchor,new Grammar(offset,omit));
        record.put(KEY, model.report);
        return model.selected;
    }

    private static int exact(Object x,int max) {
        check(x instanceof Integer||x instanceof Long);
        long n=((Number)x).longValue();
        check(n>=0&&n<=max);
        return (int)n;
    }
    private static Counts decode(String kind,Object raw,int n) {
        List<?> items=list(raw,11);
        Counts c=new Counts();int total=0;
        for(int i=0;i<10;i++)total+=c.size[i]=exact(items.get(i),n);
        c.hits=exact(items.get(10),n);
        check(total==n && c.hits>=c.size[9] && (!PATH.equals(kind)||c.size[0]==n));
        return c;
    }
    private static void verifyTrial(String op,Map<String,Object> m,int anchor,int train,int held,
                                    Fit base,double baseline,Set<String> inputs,Grammar grammar) {
        List<Integer> beam=initial();
        int count=0;
        int winner=exact(m.get("word"),32767);
        boolean selected=false;
        Object value=m.get("frontiers");
        check(value instanceof List);
        List<?> levels=(List<?>)value;
        int level=0;
        for(int depth=2;depth<=LIMIT;depth++) {
            List<Integer> allowed=grammar.next(op,beam);
            if(allowed.isEmpty())break;
            count+=allowed.size();
            check(level<levels.size());
            List<?> encoded=list(levels.get(level++),Math.min(WIDTH,allowed.size()));
            beam=new ArrayList<>();
            for(Object x:encoded){
                int code=exact(x,32767);
                check(allowed.contains(code)&&!beam.contains(code));
                beam.add(code);
            }
            if(beam.get(0)==winner)selected=true;
        }
        check(selected && level==levels.size() && count==exact(m.get("attempts"),MAX_TRIALS/2));
        check(valid(op,anchor,winner) && explain(op,anchor,winner).equals(m.get("expression")));
        Counts grow=decode(op,m.get("growCounts"),train);
        Counts later=decode(op,m.get("checkCounts"),held);
        Fit fit=grow.fit();
        double a=fit.evidence-base.evidence,b=later.gain(fit.tilt)-Math.max(0,baseline);
        check(close(finite(m.get("tilt")),fit.tilt)
                && close(finite(m.get("excessFitNats")),a) && close(finite(m.get("excessCheckNats")),b)
                && Boolean.valueOf(admitted(a,b)).equals(m.get("acceptedInput")));
        if(admitted(a,b))inputs.add(PolicyAstR27.leaf(op,anchor,winner).toString());
    }

    // Reopen the search width, extension grammar and chronological selection
    // from sufficient statistics. A rehashed 'accepted' bit is not authority.
    static void verify(Map<String,Object> fit,PolicyAstR27.Node program) {
        boolean current=SymbolicInductionR24.hasWordSearch(fit.get("version"));
        Set<String> authorized=new HashSet<>();
        if (current) {
            boolean started=fit.containsKey("reservedCost");
            check(started==fit.containsKey("primaryLag") && started==fit.containsKey("excludedLag")
                    && started==fit.containsKey("fitRows") && started==fit.containsKey("atoms")
                    && started==fit.containsKey(KEY) && (started||program==null));
            if(!started) check(Arrays.asList("SHORT_SPLIT","NOT_OBSERVED_TRAINING","INSUFFICIENT_BUDGET",
                    "INSUFFICIENT_CAUSAL_HISTORY").contains(fit.get("result")));
            else check(fit.get("atoms") instanceof List && ((List<?>)fit.get("atoms")).size()<=SymbolicInductionR24.wordLimit(fit.get("version"))
                    && exact(fit.get("primaryLag"),3)>0 && exact(fit.get("primaryLag"),3)!=exact(fit.get("excludedLag"),3));
        }
        if (current && fit.containsKey("primaryLag")) {
            Map<String,Object> record=row(fit.get(KEY));
            int axis=exact(fit.get("target"),10),anchor=exact(record.get("anchor"),10);
            Object profile=fit.get("fitProfile");
            int offset="LEVELS".equals(profile)?0:"LEVEL_OR_INNOVATION".equals(profile)?3:
                    "ROBUST_INNOVATION".equals(profile)?7:-1;
            check(offset>=0);
            Grammar grammar=new Grammar(offset,exact(fit.get("excludedLag"),3));
            check(grammar.kind.equals(record.get("grammar")) && grammar.omit==exact(record.get("omittedRootLag"),3));
            int n=exact(fit.get("fitRows"),256);
            int first=exact(record.get("grow"),n),second=exact(record.get("check"),n);
            check(ABI.equals(record.get("version")) && n>=128 && first==n*2/3 && first+second==n
                    &&axis>0 && anchor==axis && axis==exact(record.get("target"),10)
                    && close(finite(record.get("chargeNats")),PENALTY)
                    && finite(record.get("through"))==finite(fit.get("fitEnd"))
                    && finite(fit.get("fitStart"))<finite(record.get("growThrough"))
                    && finite(record.get("growThrough"))<finite(record.get("checkFrom"))
                    && finite(record.get("checkFrom"))<finite(record.get("through")));
            List<?> raw=list(record.get("lagControls"),30);
            int[] controls=new int[30];
            int sum=0;
            for(int i=0;i<30;i++){
                sum+=controls[i]=exact(raw.get(i),first);
                if(i%10==9){check(sum==first);sum=0;}
            }
            int best=bestReference(controls,first);
            check(best==exact(record.get("baseline"),29));
            Fit nullModel=singleton(first,controls[best]).fit();
            double late=singleton(second,exact(record.get("baselineCheckHits"),second)).gain(nullModel.tilt);
            for(String op:Arrays.asList(PATH,CYCLE))
                verifyTrial(op,row(record.get(op)),anchor,first,second,nullModel,late,authorized,grammar);
        } else check(!fit.containsKey(KEY));
        Set<String> actuallyUsed=new HashSet<>();
        if(fit.get("atoms") instanceof List)for(Object token:(List<?>)fit.get("atoms")){
            check(token instanceof String&&((String)token).length()<=128);
            String value=(String)token;
            if(value.contains(PATH)||value.contains(CYCLE))
                check(authorized.contains(value)&&actuallyUsed.add(value));
        }
        if(program!=null)for(PolicyAstR27.Node node:PolicyAstR27.nodes(program))
            if(supports(node.op))check(actuallyUsed.contains(node.toString()));
    }
}
