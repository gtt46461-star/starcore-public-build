package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.WIDTH;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.require;

/**
 * Induce a conditional transition law on the orbits of ordered pairs of
 * positions under permutations which commute with the observed word C.
 * No digit value, particular cycle origin, or label ordering survives.
 *
 * The complete invariant of a directed edge is the length of the source
 * cycle, followed by either distance along that cycle, or the length of a
 * different destination cycle. One ticket supplies one permuted matching
 * Y. Averaging its edges within these classes is the Reynolds projection
 * under the centralizer of C. Consequently both marginals are preserved,
 * even for repeated cycle lengths and for unequal cycle sizes.
 *
 * Histories with different cycle partitions cannot pool their transition
 * matrices. Histories of the same partition can pool under any relabelling.
 * Only partitions which have actually occurred allocate storage.
 */
final class CycleLawR24 {
    static final String ABI="R24_CENTRALIZER_TRANSITIONS_1";
    // At most four different lengths. Same-cycle shifts need <=10
    // classes, different-cycle length pairs need <=4*4 classes.
    static final int CLASSES=K+16, BLOCKS=2*ExchangeMemoryR24.BINS;
    private static final int DIFFERENT=K*K;
    private static final long[] CODE=new long[K+1];
    static {
        CODE[1]=1;
        for(int i=2;i<=K;i++)CODE[i]=CODE[i-1]*(K+1);
    }

    static final class Log {
        int opened,patterns,maxClasses,matched,local,stale,scored,contrasts,supported;
        double mixLoss,staticLoss,restart,variation,history,effective;
        int last=-1,support;
        Map<String,Object> example;
        Map<String,Object> report(){
            var m=new LinkedHashMap<String,Object>();
            m.put("example",example);
            m.put("abi",ABI);m.put("formal",false);m.put("opened",opened);m.put("created",patterns);
            m.put("maxClasses",maxClasses);m.put("matched",matched);m.put("ordered",local);
            m.put("outOfOrder",stale);m.put("scored",scored);m.put("comparisons",contrasts);
            m.put("restartMass",restart);m.put("recentFavored",supported);m.put("latest",last);
            m.put("variation",variation);m.put("orderedHistory",history);m.put("effectiveRows",effective);
            m.put("issuedNLL",mixLoss);m.put("pooledNLL",staticLoss);
            return m;
        }
    }
    /**
     * Private to a single held comparison. A direction/gradient ablation
     * may reuse previously issued cyclic densities if and only if it has
     * the same clock, source word, target, observed inputs and outcomes.
     * A later pass is read-only. This tape never crosses a generation,
     * data boundary, missing-label experiment or feature cache.
     */
    static final class Tape {
        final ReplayDatasetR27 dataset;
        final int target,end,clocks,word;
        private final long[] clock;
        private final double[] values;
        private final byte[] relation;
        private int count,position,last;
        private boolean sealed;
        static long bytes(int rows){return 4096L+rows*(WIDTH+8L*(1+CLASSES));}
        Tape(PolicyAstR27.Node n,ReplayDatasetR27 d,int position,int to){
            require(OrbitSpectrumR24.valid(n)&&OrbitSpectrumR24.enriched(n.op)
                    &&position>=1&&position<=K&&to>0&&to<=d.size()&&to<=10000);
            dataset=d;target=position;end=to;clocks=n.ints[0];word=n.ints[1];
            clock=new long[to];values=new double[to*CLASSES];relation=new byte[to*WIDTH];
        }
        static boolean eligible(OrbitMemoryR24.Cut cut){
            switch(cut){
                case NO_KERNEL:case ORDER_TWO:case NO_FRAME:case TARGET_ONLY:case NO_FEEDBACK:case FULL:
                    return true;
                default:return false;
            }
        }
        void start(PolicyAstR27.Node n,ReplayDatasetR27 d,int[][] labels,int pos,int to,OrbitMemoryR24.Cut cut){
            require(eligible(cut)&&OrbitSpectrumR24.enriched(n.op)&&pos==target&&to==end
                    &&dataset==d&&labels==d.draws&&clocks==n.ints[0]&&word==n.ints[1]);
            require(sealed||count==0&&cut==OrbitMemoryR24.Cut.NO_KERNEL);
            position=0;last=-1;
        }
        void finish(){
            require(!sealed||count==position);
            count=position;sealed=true;
        }
        boolean reading(){return sealed;}
        private long identify(OrbitMemoryR24.Receipt x){
            require(x.row>last&&x.row<end&&x.source>=0&&x.source<x.row);
            last=x.row;position++;
            long v=x.source+1;
            for(int a:x.context)v=(v<<4)|a;
            return v;
        }
        private void write(OrbitMemoryR24.Receipt x,Shape shape,int[] keys,double[] curve){
            require(!sealed&&clock[x.row]==0);
            clock[x.row]=identify(x);
            System.arraycopy(curve,0,values,x.row*CLASSES,shape.area.length);
            int base=x.row*WIDTH;
            for(int j=0;j<WIDTH;j++)relation[base+j]=shape.index[keys[j]];
        }
        void read(OrbitMemoryR24.Receipt x){
            require(sealed&&clock[x.row]==identify(x));
            int base=x.row*WIDTH,start=x.row*CLASSES;
            for(int j=0;j<WIDTH;j++){
                x.exact.vectors[2*ExchangeMemoryR24.CELLS+j]=values[start+relation[base+j]];
            }
        }
    }

    private static final class Block {
        int n;
        final int[] counts;
        Block(int width){counts=new int[width];}
        void join(Block next){
            for(int i=0;i<counts.length;i++)counts[i]+=next.counts[i];
            n+=next.n;
        }
    }
    static final class Shape {
        final byte[] index=new byte[2*WIDTH];
        final int[] area,source,all,ordered;
        final Block[] pieces=new Block[BLOCKS];
        int seen,usable,latest=-1,size;
        Shape(int[] keys){
            Arrays.fill(index,(byte)-1);
            int[] frequency=new int[index.length];
            for(int k:keys)frequency[k]++;
            int n=0;
            for(int i=0;i<index.length;i++)if(frequency[i]!=0)index[i]=(byte)n++;
            require(n>0&&n<=CLASSES);
            area=new int[n];source=new int[n];all=new int[n];ordered=new int[n];
            for(int k=0;k<frequency.length;k++)if(frequency[k]>0){
                int slot=index[k];area[slot]=frequency[k];source[slot]=1+(k%WIDTH)/K;
            }
        }
        // Keep one or two blocks of each occupied size, most recent
        // first. Merge the two oldest adjacent blocks of a triple.
        // Thus even an exact power of two still has recent cut points.
        void append(int[] bin,int row,boolean temporal,Log log){
            seen++;
            for(int k:bin)all[k]++;
            if(row<=latest){
                if(log!=null)log.stale++;
                return;
            }
            latest=row;
            if(log!=null)log.local++;
            if(!temporal)return;
            usable++;
            require(size<BLOCKS);
            Block fresh=pieces[size];
            if(fresh==null)fresh=new Block(area.length);
            else Arrays.fill(fresh.counts,0);
            fresh.n=1;
            for(int k:bin){fresh.counts[k]++;ordered[k]++;}
            System.arraycopy(pieces,0,pieces,1,size);
            pieces[0]=fresh;size++;
            for(int i=0;i+2<size&&pieces[i].n==pieces[i+2].n;i++){
                require(pieces[i].n==pieces[i+1].n);
                Block older=pieces[i+2];pieces[i+1].join(older);
                System.arraycopy(pieces,i+3,pieces,i+2,size-i-3);
                pieces[--size]=older;
            }
        }
    }

    private final Map<Long,Shape> states=new HashMap<>();
    private final int[] length=new int[K],cycle=new int[K],offset=new int[K];
    private final int[] keys=new int[WIDTH],bin=new int[K];
    private final int[] recent=new int[CLASSES],rows=new int[BLOCKS];
    private final double[] posterior=new double[BLOCKS],pooled=new double[CLASSES],answer=new double[CLASSES];
    private final boolean temporal;
    private final Log log;
    CycleLawR24(boolean temporal,Log log){this.temporal=temporal;this.log=log;}

    Shape identify(int[] c){
        int seen=0;long id=0;
        for(int start=0;start<K;start++){
            if((seen&(1<<start))!=0)continue;
            int j=start,n=0;
            do{
                require(j>=0&&j<K&&(seen&(1<<j))==0);
                cycle[j]=start;offset[j]=n++;
                seen|=1<<j;j=c[j];
            }while(j!=start);
            for(int i=start;i<K;i++)if(cycle[i]==start&&(seen&(1<<i))!=0)length[i]=n;
            id+=CODE[n];
        }
        require(seen==(1<<K)-1);
        for(int i=0;i<K;i++){
            int base=(length[i]-1)*K;
            for(int j=0;j<K;j++){
                int d=offset[j]-offset[i];
                keys[i*K+j]=base+(cycle[i]==cycle[j]?(d<0?d+length[i]:d):DIFFERENT+length[j]-1);
            }
        }
        Shape s=states.get(id);
        if(s==null){
            s=new Shape(keys);states.put(id,s);require(states.size()<=42);
            if(log!=null){log.patterns++;log.maxClasses=Math.max(log.maxClasses,s.area.length);}
        }
        return s;
    }
    int classes(){return states.size();}
    int code(int i,int j){return keys[i*K+j];}
    private static double lg(int n){
        require(n>0&&n<=100100);
        if(n<=ExchangeMemoryR24.FACT.length)return ExchangeMemoryR24.FACT[n-1];
        // Stirling with the first two Bernoulli corrections. The
        // omitted term at these counts is far below the ulp of log Γ.
        double r=1./n;
        return (n-.5)*StrictMath.log(n)-n+.91893853320467274178+r*(1./12.-r*r/360.);
    }
    private static double contrast(int a,int b,int prior){
        return a==0||b==0?0.:lg(a+prior)+lg(b+prior)-lg(prior)-lg(a+b+prior);
    }
    /** The current target chooses the source stratum before Y is known.
     * Compare whole and split ordered likelihoods with Dirichlet prior
     * proportional to orbit size. Average the log ratio over the m source
     * slots in this stratum. This is a model weight, never m trials.
     * Assign half the prior to pooling and split the other half over
     * available chronological cuts, then average complete matrices. */
    private void adapt(Shape s,int target,int t){
        int classes=s.area.length;
        for(int c=0;c<classes;c++)pooled[c]=(1.+(double)s.all[c]/s.area[c])/(K+s.seen);
        if(!temporal||s.size<2){
            System.arraycopy(pooled,0,answer,0,classes);
            return;
        }
        int degree=length[target],m=0;
        for(int n:length)if(n==degree)m++;
        Arrays.fill(recent,0);
        int r=0,choices=s.size-1;
        double peak=0,penalty=StrictMath.log(choices);
        for(int j=0;j<choices;j++){
            Block b=s.pieces[j];r+=b.n;rows[j]=r;
            double score=-contrast(r*m,(s.usable-r)*m,K*m);
            for(int c=0;c<classes;c++)if(s.source[c]==degree){
                recent[c]+=b.counts[c];
                score+=contrast(recent[c],s.ordered[c]-recent[c],s.area[c]);
            }
            posterior[j]=score/m-penalty;
            peak=Math.max(peak,posterior[j]);
        }
        double full=StrictMath.exp(-peak),z=full;
        for(int j=0;j<choices;j++)z+=posterior[j]=StrictMath.exp(posterior[j]-peak);
        require(Double.isFinite(z)&&z>0);
        double keep=full/z;
        for(int c=0;c<classes;c++)answer[c]=keep*pooled[c];
        Arrays.fill(recent,0);
        double exposure=keep*s.usable;
        for(int j=0;j<choices;j++){
            double p=posterior[j]/z;
            exposure+=p*rows[j];
            double mix=p/(K+rows[j]);
            int[] counts=s.pieces[j].counts;
            for(int c=0;c<classes;c++){
                recent[c]+=counts[c];
                answer[c]+=mix*(1.+(double)recent[c]/s.area[c]);
            }
        }
        if(log!=null){
            log.contrasts+=choices;
            log.restart+=1.-keep;
            log.history+=s.usable;
            log.effective+=exposure;
            if(keep<.5){log.supported++;log.last=t;}
            for(int j=0;j<K;j++){
                int c=s.index[keys[target*K+j]];
                log.variation+=.5*Math.abs(answer[c]-pooled[c]);
            }
        }
    }
    // Keep a reconstructable prediction, selected by the amount of
    // information *before* the result. Refresh only on support doubling.
    // Nothing here examines whether this prediction later won.
    private static List<Integer> numbers(int[] raw){
        var v=new ArrayList<Integer>(raw.length);
        for(int k:raw)v.add(k);
        return v;
    }
    private void remember(Shape s,OrbitMemoryR24.Receipt x,int target){
        if(s.seen==0||s.seen<2*log.support)return;
        var m=new LinkedHashMap<String,Object>();
        m.put("formal",false);m.put("row",x.row);m.put("source",x.source);
        m.put("target",target+1);m.put("word",numbers(x.context));m.put("past",s.seen);
        m.put("ordered",s.usable);m.put("all",numbers(s.all));m.put("area",numbers(s.area));
        var parts=new ArrayList<Object>();
        for(int i=0;i<s.size;i++)parts.add(Arrays.asList(s.pieces[i].n,numbers(s.pieces[i].counts)));
        m.put("blocks",parts);
        var recent=new ArrayList<Double>();var prior=new ArrayList<Double>();
        var whole=new ArrayList<Double>();
        for(int j=0;j<K;j++){
            int a=s.index[keys[target*K+j]];
            prior.add(pooled[a]);whole.add(answer[a]);
            int q=s.pieces[0].counts[a];
            recent.add((1.+(double)q/s.area[a])/(K+s.pieces[0].n));
        }
        m.put("newest",recent);m.put("pooled",prior);m.put("combined",whole);
        log.support=s.seen;log.example=m;
    }

    /** Reopen from integer sufficient statistics. Check the count
     * constraints of every ordered block and of the late-only remainder
     * before deriving both forecast vectors and the display sentence. */
    private static int[] integers(Object raw,int n,int bound){
        List<?> row=InductionReadbackR24.list(raw,n);
        int[] out=new int[n];
        for(int i=0;i<n;i++){
            Object x=row.get(i);
            require(x instanceof Long||x instanceof Integer);
            long v=((Number)x).longValue();require(v>=0&&v<=bound);out[i]=(int)v;
        }
        return out;
    }
    private void valid(Shape s,int n,int[] counts){
        for(int k:counts)require(k>=0&&k<=n*K);
        for(int r=0;r<K;r++){
            double from=0,to=0;
            for(int j=0;j<K;j++){
                int a=s.index[keys[r*K+j]],b=s.index[keys[j*K+r]];
                from+=(double)counts[a]/s.area[a];
                to+=(double)counts[b]/s.area[b];
            }
            require(InductionReadbackR24.close(from,n)&&InductionReadbackR24.close(to,n));
        }
    }
    static String explain(Object raw,int target,int receipts,int issued){
        CycleLawR24 law=new CycleLawR24(true,new Log());
        return law.describe(InductionReadbackR24.row(raw),target,receipts,issued);
    }
    private String describe(Map<String,Object> m,int target,int receipts,int issued){
        require(Boolean.FALSE.equals(m.get("formal")));
        int at=InductionReadbackR24.count(m,"row",9999);
        int src=InductionReadbackR24.count(m,"source",at-1);
        require(at-src<=OrbitSpectrumR24.MAX_LAG&&target>0&&target<=K
                &&target==InductionReadbackR24.count(m,"target",K));
        int[] word=integers(m.get("word"),K,K-1);
        var s=identify(word);
        int size=s.area.length;require(Arrays.equals(s.area,integers(m.get("area"),size,WIDTH)));
        s.seen=InductionReadbackR24.count(m,"past",Math.min(receipts,at));
        require(s.seen>0&&s.seen<issued);
        int[] original=integers(m.get("all"),size,s.seen*K);
        valid(s,s.seen,original);
        System.arraycopy(original,0,s.all,0,size);
        require(m.get("blocks") instanceof List);
        var blocks=(List<?>)m.get("blocks");
        require(!blocks.isEmpty()&&blocks.size()<=BLOCKS);
        int last=0,repeated=0;
        for(Object raw:blocks){
            var b=InductionReadbackR24.list(raw,2);
            int n=integers(b.subList(0,1),1,s.seen)[0];
            require(n>=last&&Integer.bitCount(n)==1&&s.usable+n<=s.seen);
            repeated=n==last?repeated+1:1;
            require(repeated<=2&&n==(last==0?1:n==last?last:last*2));
            last=n;
            var p=new Block(size);p.n=n;
            int[] counts=integers(b.get(1),size,n*K);valid(s,n,counts);
            for(int i=0;i<size;i++){
                p.counts[i]=counts[i];s.ordered[i]+=counts[i];original[i]-=counts[i];
            }
            s.usable+=n;s.pieces[s.size++]=p;
        }
        valid(s,s.seen-s.usable,original);
        require(s.usable==InductionReadbackR24.count(m,"ordered",s.seen));
        var ticket=new OrbitMemoryR24.Receipt();
        System.arraycopy(word,0,ticket.context,0,K);ticket.row=at;ticket.source=src;
        int r=target-1;
        adapt(s,r,at);remember(s,ticket,r);
        for(String k:new String[]{"newest","pooled","combined"}){
            var a=InductionReadbackR24.list(m.get(k),K);
            var b=InductionReadbackR24.list(log.example.get(k),K);
            for(int i=0;i<K;i++)require(InductionReadbackR24.close(
                    InductionReadbackR24.finite(a.get(i)),InductionReadbackR24.finite(b.get(i))));
        }
        int best=0;
        for(int j=1;j<K;j++){
            if(answer[s.index[keys[K*r+j]]]>answer[s.index[keys[K*r+best]]])best=j;
        }
        int edge=keys[K*r+best],c=s.index[edge];
        String direction=edge>=DIFFERENT?"转入另一条 "+length[best]+" 位环":
                edge%K==0?"本环原位":"沿本环前进 "+(edge%K)+" 步";
        double shortP=(1.+(double)s.pieces[0].counts[c]/s.area[c])/(K+s.pieces[0].n);
        return String.format(Locale.ROOT,
                "\n预测前示例 · 训练第 %d 行 · 第 %d 位属于 %d 位环，%s，映至参考行第 %d 位"+
                "\n同构历史 %d 期 · 该位置概率，最近一次更新 %.2f%%，长期 %.2f%%，组合 %.2f%%（环路分量）",
                at+1,target,length[r],direction,best+1,s.seen,100*shortP,100*pooled[c],100*answer[c]);
    }
    void predict(OrbitMemoryR24.Receipt x,int target){predict(x,target,null);}
    void predict(OrbitMemoryR24.Receipt x,int target,Tape tape){
        Shape s=identify(x.context);adapt(s,target,x.row);
        if(temporal&&log!=null)remember(s,x,target);
        if(tape!=null)tape.write(x,s,keys,answer);
        var stamp=x.exact;
        System.arraycopy(pooled,0,stamp.stationary,0,s.area.length);
        for(int j=0;j<WIDTH;j++)stamp.vectors[2*ExchangeMemoryR24.CELLS+j]=answer[s.index[keys[j]]];
        if(log!=null){log.opened++;if(s.seen!=0)log.matched++;}
    }
    void learn(OrbitMemoryR24.Receipt x,int[] y){
        Shape s=identify(x.context);
        for(int r=0;r<K;r++)bin[r]=s.index[keys[K*r+y[r]]];
        if(log!=null&&x.exact.available){
            for(int r=0;r<K;r++){
                log.mixLoss-=StrictMath.log(x.exact.vectors[2*ExchangeMemoryR24.CELLS+K*r+y[r]])/K;
                log.staticLoss-=StrictMath.log(x.exact.stationary[bin[r]])/K;
            }
            log.scored++;
        }
        s.append(bin,x.row,temporal,log);
    }
}
