package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.require;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;

/**
 * Exact first moments of three distinct permutation laws, conditional on
 * an induced path. Each ticket is a complete assignment, not ten trials.
 * If C is the data-induced map, ask which coordinate system makes the
 * unknown assignment Y predictable. In the parent coordinates the three
 * conditional laws solve for Y, Y o C^-1, and C o Y. Push them back to the
 * actual coordinates at prediction time. Every row and column sums to one.
 *
 * Keep the nonlinear recurrence as a separate learner. Its reservoir
 * expansion weights never enter these counts or the evidence allocation.
 * At receipt time use the previously issued distributions, even if a later
 * ticket already settled and changed the sufficient statistics.
 */
final class ExchangeMemoryR24 {
    static final int FIELDS=3, CELLS=FIELDS*WIDTH, BINS=14, CYCLE=2+2*FIELDS, MODELS=CYCLE+1;
    static final int RAW=0, BASE=1, WHOLE=2, SEGMENT=WHOLE+FIELDS;
    static final String ABI="R24_ASSIGNMENT_MOMENTS_1";
    // For a row with a symmetric Dirichlet(1,...,1) prior, evidence of
    // the ordered observations is (K-1)! product(x!)/(K+n-1)!.
    static final double[] FACT=new double[10000+K];
    static { for(int i=2;i<FACT.length;i++) FACT[i]=FACT[i-1]+StrictMath.log(i); }

    static final class Block {
        final int[] freq=new int[CELLS];
        int count,first=Integer.MAX_VALUE,last=-1;

        void unit(int[] assignment,int row){
            Arrays.fill(freq,0);
            for(int i:assignment)freq[i]=1;
            count=1;first=last=row;
        }
        void add(Block older){
            for(int i=0;i<CELLS;i++)freq[i]+=older.freq[i];
            count+=older.count;first=Math.min(first,older.first);last=Math.max(last,older.last);
        }
        void replace(Block b){
            System.arraycopy(b.freq,0,freq,0,CELLS);
            count=b.count;first=b.first;last=b.last;
        }
        // Ratio between two separately generated sequences and their
        // pooled sequence. Average logs over slots, so a whole draw is one
        // update. Used to nominate a change in a learner, never as a test
        // for qualification or a confidence level on future outcomes.
        double change(Block earlier,int field){
            int n=count,m=earlier.count;
            require(n==m&&n>0&&field>=0&&field<FIELDS);
            double offset=FACT[K-1]+FACT[n+m+K-1]-FACT[n+K-1]-FACT[m+K-1];
            double amount=0;
            for(int j=field*WIDTH;j<(field+1)*WIDTH;j++){
                int a=freq[j],b=earlier.freq[j];
                amount+=FACT[a]+FACT[b]-FACT[a+b];
            }
            return offset+amount/K;
        }
    }

    /** Saved once per outstanding forecast. Row order and the association
     * between forecasts and actual symbols are fixed by the owning Receipt. */
    static final class Stamp {
        final double[] vectors=new double[2*CELLS+WIDTH],mix=new double[WIDTH];
        final double[] stationary=new double[CycleLawR24.CLASSES];
        int created=-1;
        ExchangeMemoryR24 owner;
        boolean available;
    }
    static final class Log {
        int deposits,comparisons,ambiguous,changes,old,started,lossRows;
        final CycleLawR24.Log orbits=new CycleLawR24.Log();
        final int[] actions=new int[FIELDS];
        final double[] mass=new double[MODELS];
        double loss,rawLoss,peak;
        int first=-1,last=-1;
        void record(int now,double score,int axis){
            if(first<0)first=now;
            last=now;actions[axis]++;changes++;peak=Math.max(peak,score);
        }
        Map<String,Object> report(){
            var m=new LinkedHashMap<String,Object>();
            m.put("abi",ABI);m.put("deposits",deposits);m.put("contrasts",comparisons);
            var axes=new ArrayList<Integer>(FIELDS);
            var allocation=new ArrayList<Double>(MODELS);
            for(int i:actions)axes.add(i);
            for(double v:mass)allocation.add(v);
            m.put("overlap",ambiguous);m.put("changes",changes);m.put("axes",axes);
            m.put("firstKnown",first);m.put("lastKnown",last);m.put("peak",peak);
            m.put("earlierReceipts",old);m.put("opened",started);m.put("mass",allocation);
            m.put("pairedRows",lossRows);m.put("issuedNLL",loss);m.put("kernelNLL",rawLoss);
            m.put("orbits",orbits.report());m.put("formal",false);
            return m;
        }
    }

    private final Block all=new Block(),local=new Block();
    private final Block[] ready=new Block[BINS];
    private Block carry=new Block();
    private final int[] entries=new int[FIELDS*K],coord=new int[K];
    private int floor=-1,resetAt=-1,last=-1,issued=-1,learned;
    private final double[] posterior=new double[MODELS],shares=new double[MODELS];
    private final double[] update=new double[MODELS];
    private final boolean[] active=new boolean[MODELS];
    private final Cut cut;
    private final int target;
    private final Log log;
    private int depth;
    // Optional second posterior over the same raw and all-time densities.
    // No second tree, reset history or locally cut assignment can enter it.
    private ExchangeMemoryR24 globalOnly;
    private CycleLawR24 cycles;
    private CycleLawR24.Tape records;
    void attach(CycleLawR24.Tape tape){
        require(cycles!=null&&records==null&&log==null&&issued<0&&CycleLawR24.Tape.eligible(cut));
        records=tape;
        if(tape.reading())cycles=null;
    }
    private final double[] globalVector=new double[WIDTH];
    boolean globalAvailable;
    void startPanel(){
        require(cut==Cut.NO_AXES&&globalOnly==null&&last<0);
        globalOnly=new ExchangeMemoryR24(target,Cut.NO_SEGMENT,null);
        cycles=globalOnly.cycles;
    }
    double globalAt(int i){return globalVector[i];}
    private final int[][] recent;
    private final int[] issuedAt;
    static final int SHORT=24;

    ExchangeMemoryR24(int target,Cut cut,Log log){
        require(target>=0&&target<K);
        this.cut=cut;this.target=target;this.log=log;
        for(int i=0;i<MODELS;i++){
            if(i==CYCLE&&(cut==Cut.RECENT||cut==Cut.NO_AXES||cut==Cut.NO_ORBITS))continue;
            boolean temporal=i>=SEGMENT&&i<CYCLE;
            if(temporal&&(cut==Cut.STATIC_TIME||cut==Cut.NO_SEGMENT||cut==Cut.RECENT))continue;
            if(i>=WHOLE&&cut==Cut.NO_AXES&&(i-WHOLE)%FIELDS>0)continue;
            active[i]=true;depth++;
        }
        require(depth>=3);
        if(active[CYCLE])cycles=new CycleLawR24(active[SEGMENT],log==null?null:log.orbits);
        for(int i=0;i<MODELS;i++)posterior[i]=prior(i);
        recent=cut==Cut.RECENT?new int[SHORT][FIELDS*K]:null;
        issuedAt=cut==Cut.RECENT?new int[SHORT]:null;
        if(issuedAt!=null)Arrays.fill(issuedAt,-1);
    }
    private double prior(int i){return !active[i]?0:i==BASE?.5:.5/(depth-1);}
    private void orientation(Receipt x){
        for(int i=0;i<K;i++)coord[i]=x.framed?x.context[i]:i;
    }
    private void observe(Receipt x,int[] y){
        orientation(x);
        for(int r=0;r<K;r++){
            int i=coord[r],j=coord[y[r]];
            entries[r]=K*i+j;
            entries[K+r]=WIDTH+K*x.context[i]+j;
            entries[2*K+r]=2*WIDTH+K*i+x.context[j];
        }
    }
    private void expire(int row){
        if(issuedAt==null)return;
        for(int i=0;i<SHORT;i++){
            if(issuedAt[i]<0||row-issuedAt[i]<=SHORT)continue;
            for(int k:recent[i])require(--all.freq[k]>=0);
            require(--all.count>=0);issuedAt[i]=-1;
        }
    }
    private void add(Receipt x,int now){
        if(issuedAt!=null){
            expire(now);
            if(now-x.row>SHORT)return;
            int where=x.row%SHORT;
            require(issuedAt[where]<0);
            issuedAt[where]=x.row;
            System.arraycopy(entries,0,recent[where],0,entries.length);
        }
        all.count++;
        for(int i:entries)all.freq[i]++;
        if(log!=null)log.deposits++;
        if(!active[SEGMENT])return;
        if(x.row>=floor){
            local.count++;
            for(int i:entries)local.freq[i]++;
        }else if(log!=null)log.old++;
        // Every merge visits two disjoint equal-sized blocks of actual
        // receipts. In total fewer than N merges for N deposits. The
        // exact most recent segment implies no retrospective reselection.
        carry.unit(entries,x.row);
        int level=0;
        while(ready[level]!=null&&ready[level].count!=0){
            Block previous=ready[level];
            require(previous.count==carry.count);
            if(carry.count>=2&&carry.first>floor){
                if(previous.last>=carry.first){
                    if(log!=null)log.ambiguous++;
                }else{
                    int axis=-1;
                    double gain=StrictMath.log((double)FIELDS*BINS);
                    for(int j=0;j<FIELDS;j++)if(active[SEGMENT+j]){
                        double score=carry.change(previous,j);
                        if(log!=null)log.comparisons++;
                        if(score>gain){gain=score;axis=j;}
                    }
                    if(axis>=0){
                        floor=carry.first;local.replace(carry);
                        resetAt=now;
                        if(log!=null)log.record(now,gain,axis);
                        // Start a fresh competition. Keep the cumulative
                        // counts and the older recurrence as challengers.
                        for(int i=0;i<MODELS;i++)posterior[i]=prior(i);
                        learned=0;
                    }
                }
            }
            carry.add(previous);
            previous.count=0;level++;
            require(level<BINS);
        }
        Block empty=ready[level];ready[level]=carry;
        carry=empty==null?new Block():empty;
    }
    private void push(Receipt x,Block b,int part){
        double factor=1./(K+b.count);
        double[] v=x.exact.vectors;
        for(int r=0;r<K;r++){
            int row=K*coord[r],left=K*x.context[coord[r]];
            for(int s=0;s<K;s++){
                int here=part*CELLS+r*K+s;
                int col=coord[s];
                v[here]=(1+b.freq[row+col])*factor;
                v[here+WIDTH]=(1+b.freq[WIDTH+left+col])*factor;
                v[here+2*WIDTH]=(1+b.freq[2*WIDTH+row+x.context[col]])*factor;
            }
        }
    }
    void predict(Receipt x){
        require(x.row>=last&&x.row>issued&&x.row>=0&&x.row<10000&&x.exact.created<0);
        issued=x.row;
        expire(x.row);
        orientation(x);
        Stamp stamp=x.exact;stamp.owner=this;
        stamp.created=x.row;
        push(x,all,0);
        if(active[SEGMENT])push(x,local,1);
        if(cycles!=null)cycles.predict(x,target,records);
        else if(records!=null)records.read(x);
        stamp.available=pool(x,stamp.mix);
        if(globalOnly!=null)globalAvailable=globalOnly.pool(x,globalVector);
        if(log!=null)log.started++;
    }
    private boolean pool(Receipt x,double[] output){
        Stamp stamp=x.exact;
        // Log score with a diminishing share gives each law another
        // opportunity after a change. Weight updates never count slots
        // as independent experiments and never use the current answer.
        double share=1./(2.+learned);
        for(int i=0;i<MODELS;i++){
            shares[i]=(1-share)*posterior[i]+share*prior(i);
            if(log!=null)log.mass[i]+=shares[i];
        }
        boolean changed=false;
        for(int j=0;j<WIDTH;j++){
            double q=shares[BASE]/K+shares[RAW]*x.p[j];
            for(int i=WHOLE;i<MODELS;i++)if(active[i])q+=shares[i]*stamp.vectors[(i-WHOLE)*WIDTH+j];
            require(q>0&&q<1&&Double.isFinite(q));
            output[j]=q;
            if(Math.abs(q-1./K)>1e-12)changed=true;
        }
        return changed;
    }

    private void weight(Receipt x,int[] outcome){
        // Earlier forecasts may still contribute exact counts after
        // a change. Their stale losses must not vote on a new regime.
        if(x.row<resetAt||cut==Cut.NO_FEEDBACK)return;
        Arrays.fill(update,0.);
        double scale=cut==Cut.TARGET_ONLY?1.:1./K;
        for(int r=0;r<K;r++){
            if(cut==Cut.TARGET_ONLY&&r!=target)continue;
            int j=r*K+outcome[r];
            update[RAW]+=StrictMath.log(K*x.p[j]);
            for(int i=WHOLE;i<MODELS;i++)if(active[i])
                update[i]+=StrictMath.log(K*x.exact.vectors[(i-WHOLE)*WIDTH+j]);
        }
        double influx=1./(2.+learned),z=0;
        for(int i=0;i<MODELS;i++)if(active[i]){
            // The ticket freezes the laws, not the market shares. Credit
            // its score to the current posterior exactly once on receipt.
            double factor=StrictMath.exp(scale*update[i]);
            posterior[i]=((1-influx)*posterior[i]+influx*prior(i))*factor;
            z+=posterior[i];
        }
        require(z>0&&Double.isFinite(z));
        for(int i=0;i<MODELS;i++)posterior[i]/=z;
        learned++;
    }
    void consume(Receipt x,int[] y,int now){
        require(now>=last&&now>=issued&&now>x.row&&now<=10000&&x.exact.created==x.row
                &&x.exact.owner==this&&y!=null&&y.length==K);
        int mask=0;
        for(int v:y){
            require(v>=0&&v<K);
            mask|=1<<v;
        }
        require(mask==(1<<K)-1);
        last=now;
        if(log!=null&&x.exact.available&&x.issued){
            double loss=0,base=0;
            for(int r=0;r<K;r++){
                int j=r*K+y[r];
                base-=StrictMath.log(x.p[j]);loss-=StrictMath.log(x.exact.mix[j]);
            }
            log.lossRows++;log.loss+=loss/K;log.rawLoss+=base/K;
        }
        if(globalOnly!=null)globalOnly.weight(x,y);
        weight(x,y);
        if(cycles!=null)cycles.learn(x,y);
        observe(x,y);add(x,now);
        x.exact.created=-1;x.exact.owner=null;
    }
    int samples(boolean latest){return (latest?local:all).count;}
    int since(){return floor;}
    double[] weights(){return posterior.clone();}
}
