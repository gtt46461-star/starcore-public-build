package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;

/**
 * Online structural growth of a conditional trajectory. Nodes learn the
 * remaining error in a parent's forecast, not the frequency of a symbol.
 * Every extension changes the permutation used to compare slots. Only
 * further, frozen comparisons can activate the new correction. Internal
 * branches never get their own asset, certification or eligibility.
 *
 * One independent chain per source age. No learner receives a reference
 * to outcomes, row times, candidate identities or the database.
 */
final class ResidualPathsR24 {
    private static final int K=10,DEPTH=3,WIDTH=ALPHABET-1,SLOTS=DEPTH+WIDTH;
    private static final int WINDOW=128;
    private static final double ADVANCE=StrictMath.log(20*WIDTH),FALL=StrictMath.log(20);
    private static final double[] DECAY=new double[WINDOW+1];
    static {
        for(int i=0;i<=WINDOW;i++)DECAY[i]=StrictMath.pow(.5,i/(double)WINDOW);
    }
    private static double age(int gap){
        return gap<=WINDOW?DECAY[gap]:StrictMath.pow(.5,gap/(double)WINDOW);
    }
    static final class Audit {
        int grew,cut,proposed,regenerated,confirmed,revoked,refused,ignored;
        int depth,changed,compared,issue,withheld,alternative;
        final int[] layers=new int[DEPTH+1];
        // An audit sample records the last transition, never a new branch of evidence.
        int from,at,lag,first,second,role;
        void record(int t,int begin,int sourceAge,Extension selected){
            at=t;from=begin;lag=sourceAge;first=selected.first;second=selected.second;role=selected.role;
        }
        Map<String,Object> summary(){
            var row=new LinkedHashMap<String,Object>();
            row.put("extensions",proposed);row.put("freshComparisons",compared);
            row.put("nominated",confirmed);row.put("refused",refused);row.put("rewrites",regenerated);
            row.put("newCompositions",alternative);row.put("activated",grew);row.put("pruned",cut);
            row.put("rolledBack",revoked);row.put("staleBlocked",ignored);row.put("depth",depth);
            row.put("receipts",issue);row.put("withheld",withheld);row.put("changed",changed);
            row.put("layers",Arrays.asList(layers[0],layers[1],layers[2],layers[3]));
            row.put("lastStep",Arrays.asList(at,from,lag,first,second,role));row.put("formal",false);
            return row;
        }
    }
    // All vectors are indexed by source slot. Store the actual parent
    // offered at issue time, not a recalculation with today's weights.
    static final class Ticket {
        final double[] p=new double[(1+SLOTS)*K];
        final double[] shift=new double[SLOTS*K];
        final byte[] token=new byte[SLOTS*K];
        final int[] generation=new int[SLOTS];
        int t,terminal,reach;
        void clear(){
            Arrays.fill(generation,0);terminal=reach=0;
        }
    }
    private static final class Gain {
        int n;
        double log,brier,top,peak;
        void add(double update,double quadratic,double hit,double trust){
            n++;log+=trust*update;brier+=trust*quadratic;top+=trust*hit;
            peak=Math.max(peak,log);
        }
        boolean better(){return log>0&&brier>0&&top>0;}
        boolean harmful(){return peak-log>FALL;}
        void clear(){n=0;log=brier=top=peak=0;}
    }
    // Tie-neutral inclusion at a three-slot boundary. This internal
    // comparison doesn't choose an order or make a decision for the app.
    private static double credit(double[] p,int at,int y){
        int greater=0,same=0;
        double ref=p[at+y];
        for(int i=at;i<at+K;i++){
            if(p[i]>ref)greater++;else if(p[i]==ref)same++;
        }
        return greater>=3?0:Math.min(1.,(3.-greater)/same);
    }
    private static final class Extension {
        final double[] gradient=new double[K],information=new double[K],mass=new double[K];
        final Gain gain=new Gain();
        int id,first,second,role,born,touched;
        double replacement;
        void begin(int id,int now,int a,int b,int role,boolean reset){
            this.id=id;born=now;first=a;second=b;this.role=role;
            gain.clear();replacement=0;
            if(reset){
                touched=now;
                Arrays.fill(gradient,0);Arrays.fill(information,0);
            }
        }
        // Compare the forecast actually used with the forecast just
        // before this layer. A running likelihood ratio averaged over
        // all possible change times pays for looking every draw. A raw
        // drawdown from an all-time peak repeatedly tests the same null.
        // At most 10,000 steps can be offered to a trajectory per run.
        // These are predictive diagnostics, not eligibility statistics.
        boolean displaced(Ticket f,int parent,int y,int now){
            double ratio=f.p[parent*K+y]/f.p[f.reach*K+y];
            double trust=age(now-f.t-1);
            replacement=(1+replacement)*(trust==1?ratio:StrictMath.pow(ratio,trust));
            return replacement>=20.*DEPTH*10000;
        }
        int last(){return second==0?first:second;}
        int move(int[] motion,int s){
            int a=motion[(first-1)*K+s];
            return second==0?a:motion[(second-1)*K+a];
        }
        boolean project(int[] positions,int[] motion,int letters,int anchor,
                        int[] destination,Ticket f,int index,int parent){
            if(first>letters||second>letters)return false;
            int mark=move(motion,positions[anchor]);
            double scale=age(f.t-touched),sum=0;
            int base=K*parent,out=K*(index+1);
            // Quadratic approximation to the conditional categorical
            // log loss, shrunk to the identity with a unit Gaussian prior.
            // Never divide marginal win counts by marginal exposures:
            // normalization changes with the competing slots in each row.
            for(int z=0;z<K;z++){
                double shift=scale*gradient[z]/(1+scale*information[z]);
                f.shift[index*K+z]=Math.max(-9,Math.min(9,shift));
            }
            for(int s=0;s<K;s++){
                int old=positions[s],next=move(motion,old);
                int z;
                switch(role){
                    case 0:z=(next-mark+K)%K;break;
                    case 1:z=(next-old+K)%K;break;
                    case 2:z=TrajectoryTreeR24.token(false,anchor,s,old,next,mark,1<<old|1<<s);break;
                    case 3:z=(next-positions[anchor]+K)%K;break;
                    default:throw new IllegalStateException("TRAJECTORY_RELATION");
                }
                f.token[index*K+s]=(byte)z;
                if(destination!=null)destination[s]=next;
                double multiplier=StrictMath.exp(f.shift[index*K+z]);
                sum+=f.p[out+s]=f.p[base+s]*multiplier;
            }
            for(int s=out;s<out+K;s++)f.p[s]/=sum;
            f.generation[index]=id;
            return true;
        }
        void update(int now,int y,Ticket f,int index,int parent){
            if(f.t<born||f.t>=now||touched>now)throw new IllegalStateException("TRAJECTORY_CLOCK");
            int in=parent*K,out=(index+1)*K;
            double retain=age(now-touched),trust=age(now-f.t-1),brier=0;
            Arrays.fill(mass,0);
            for(int s=0;s<K;s++){
                int z=f.token[index*K+s];
                double q=f.p[in+s],r=f.p[out+s];
                mass[z]+=r;
                if(s==y){q--;r--;}
                brier+=(q-r)*(q+r);
            }
            // The sufficient statistics include the original expansion
            // point for late labels. No update is based on today's logits.
            int actual=f.token[index*K+y];
            for(int z=0;z<K;z++){
                double q=Math.min(1,mass[z]);
                double h=q*(1-q),residual=(z==actual?1:0)-q;
                gradient[z]=retain*gradient[z]+trust*(residual+h*f.shift[index*K+z]);
                information[z]=retain*information[z]+trust*h;
            }
            touched=now;
            gain.add(StrictMath.log(f.p[out+y]/f.p[in+y]),brier,credit(f.p,out,y)-credit(f.p,in,y),trust);
        }
    }
    private final int lag,anchor,initial;
    private final boolean offset;
    private final Audit audit;
    private final Extension[] branches=new Extension[DEPTH],trials=new Extension[WIDTH];
    private final int[][] routes={new int[K],new int[K]};
    private int serial,size,generation,shortlist=-1,pivot;

    ResidualPathsR24(int lag,int anchor,int word,boolean offset,Audit audit){
        this.lag=lag;this.anchor=anchor;this.offset=offset;this.audit=audit;
        this.initial=word>>>((length(word)-1)*3);
        Arrays.setAll(branches,i->new Extension());Arrays.setAll(trials,i->new Extension());
    }
    void reset(){size=generation=pivot=0;shortlist=-1;}
    // When a wave loses, its best error projection may seed a composed
    // path. The old fit and gains are discarded. Alternating with a
    // single step prevents a negative first experiment blocking recovery.
    private void propose(int now,int ref){
        int previous=size==0?initial:branches[size-1].last();
        pivot=ref==0||inverse(ref)==previous?0:ref;
        int role=(generation/2+(offset?0:2))%4;
        int n=0;
        for(int move=1;move<=ALPHABET;move++){
            if(inverse(move)==(pivot==0?previous:pivot))continue;
            var x=trials[n++];
            x.begin(++serial,now,pivot==0?move:pivot,pivot==0?0:move,role,true);
        }
        if(audit!=null){
            audit.proposed+=n;
            if(generation>0)audit.regenerated++;
            if(pivot!=0)audit.alternative+=n;
        }
        generation++;shortlist=-1;
    }
    void predict(Ticket f,int t,int[] source,int[] path,int[] motion,int letters,double[] out){
        f.clear();f.t=t;
        if(audit!=null)audit.issue++;
        if(generation==0)propose(t,0);
        for(int i=0;i<K;i++)f.p[i]=out[t*K+source[i]-1];
        int[] current=path;
        for(int i=0;i<size;i++){
            if(!branches[i].project(current,motion,letters,anchor,routes[i&1],f,i,i))break;
            current=routes[i&1];
            f.reach++;
        }
        if(f.reach==size&&size<DEPTH){
            for(int j=0;j<WIDTH;j++){
                if(shortlist>=0&&shortlist!=j)continue;
                trials[j].project(current,motion,letters,anchor,null,f,DEPTH+j,size);
            }
        }
        f.terminal=size;
        if(audit!=null){
            audit.layers[f.reach]++;
            if(f.reach<size)audit.withheld++;
        }
        if(f.reach==0)return;
        boolean changed=false;
        for(int i=0;i<K;i++){
            double q=f.p[f.reach*K+i];
            if(!(q>0&&q<1))throw new IllegalStateException("TRAJECTORY_RESIDUAL");
            changed|=Math.abs(q-f.p[i])>1.e-12;
            out[t*K+source[i]-1]=q;
        }
        if(audit!=null&&changed)audit.changed++;
    }
    private void prune(int layer,int now){
        if(audit!=null){
            audit.record(now,branches[layer].born,lag,branches[layer]);
            audit.revoked+=size-layer;audit.cut++;
        }
        size=layer;
        for(int i=0;i<size;i++)branches[i].replacement=0;
        generation=0;propose(now,0);
    }
    private void accept(int now){
        var x=trials[shortlist];
        trials[shortlist]=branches[size];branches[size++]=x;
        if(audit!=null){
            audit.record(now,x.born,lag,x);
            audit.grew++;audit.depth=Math.max(audit.depth,size);
        }
        x.begin(++serial,now,x.first,x.second,x.role,false);
        for(int i=0;i<size-1;i++)branches[i].replacement=0;
        generation=0;shortlist=-1;
        if(size<DEPTH)propose(now,0);
    }
    private void review(int now){
        if(shortlist>=0){
            var x=trials[shortlist];var g=x.gain;
            // These data begin after nomination, including for a slow
            // feed. The confirmatory comparison excludes delayed scouts.
            if(g.n>=24&&g.better()&&g.log>=StrictMath.log(2.)){
                accept(now);
            }else if(g.harmful()||g.n>=WINDOW){
                if(audit!=null)audit.refused++;
                propose(now,pivot==0?x.first:0);
            }
            return;
        }
        int lead=-1,runner=-1,n=0;
        for(int j=0;j<WIDTH;j++){
            var g=trials[j].gain;
            n=Math.max(g.n,n);
            if(g.n<24)continue;
            if(runner<0||g.log>trials[runner].gain.log)runner=j;
            if(g.better()&&g.log>=ADVANCE&&(lead<0||g.log>trials[lead].gain.log))lead=j;
        }
        if(lead>=0){
            var x=trials[lead];
            x.begin(++serial,now,x.first,x.second,x.role,false);
            shortlist=lead;
            if(audit!=null)audit.confirmed++;
        }else if(n>=WINDOW){
            if(audit!=null)audit.refused++;
            propose(now,pivot==0&&runner>=0?trials[runner].first:0);
        }
    }
    void settle(Ticket f,int now,int y){
        if(y<0||y>=K||now<=f.t||now-f.t>WINDOW)throw new IllegalArgumentException("TRAJECTORY_SETTLE");
        for(int i=0;i<f.reach;i++){
            if(i>=size||branches[i].id!=f.generation[i]){
                if(audit!=null)audit.ignored++;
                return;
            }
            var x=branches[i];
            x.update(now,y,f,i,i);

        }
        if(f.reach<f.terminal)return;
        if(f.terminal!=size){
            if(audit!=null)audit.ignored++;
            return;
        }
        // Try the most local repair first. Only a complete forecast
        // from this very chain can be used as a structural comparator.
        for(int i=size-1;i>=0;i--)if(branches[i].displaced(f,i,y,now)){
            prune(i,now);return;
        }
        if(size==DEPTH)return;
        boolean seen=false;
        for(int i=0;i<WIDTH;i++){
            int id=f.generation[DEPTH+i];
            if(id==0)continue;
            if(trials[i].id!=id||shortlist>=0&&shortlist!=i){
                if(audit!=null)audit.ignored++;
                continue;
            }
            trials[i].update(now,y,f,DEPTH+i,size);
            seen=true;
            if(audit!=null)audit.compared++;
        }
        if(seen)review(now);
    }
}
