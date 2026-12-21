package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContextR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.MASK;
import static com.ethk3.novaonepro.strategyv2.SetReliabilityR24.mass;

/**
 * A learnt conditional transition law can be recalled when the same
 * cross-window geometry returns. Each leaf keeps a separate out-of-sample
 * comparison for removing each active scale and for the leaf's own law.
 * These are internal comparisons under ONE executable. They are not
 * registered assets, orders or certificates. No predicted digit, threshold
 * or target time is chosen after seeing its outcome.
 */
final class MatrixRecallR24 {
    static final int CONDITIONAL=MARKS.length,ARMS=CONDITIONAL+1;
    static final class Log {
        int historical,tickets,paid,matched,returns,forks,depth,removed;
        int used,settled,swaps,rescued,harmed;
        double gain,brier;
        final int[] tests=new int[ARMS],decisive=new int[ARMS],won=new int[ARMS],
                chosen=new int[ARMS],routed=new int[ARMS],earned=new int[ARMS],lost=new int[ARMS];
        final int[] fields=new int[FIELDS];
        int last=-1,latest=-1;
        Map<String,Object> record(){
            var r=new LinkedHashMap<String,Object>();
            r.put("version","DISJOINT_RESPONSE_1");
            r.put("context",Arrays.asList(historical,tickets,paid,matched,returns,forks,depth,removed,last,latest));
            r.put("actual",Arrays.asList(used,settled,swaps,rescued,harmed,gain,brier));
            var lanes=new ArrayList<Object>();
            for(int i=0;i<ARMS;i++)lanes.add(Arrays.asList(i,tests[i],decisive[i],won[i],chosen[i],routed[i],earned[i],lost[i]));
            r.put("arms",lanes);r.put("fields",fields.clone());
            return r;
        }
        void check(int issued,int closed){
            require(paid<=tickets&&tickets<=issued&&paid<=closed&&returns<=matched&&matched<=tickets
                &&used<=tickets&&settled<=used&&settled<=paid&&swaps<=settled&&rescued+harmed<=swaps
                &&depth<=forks&&forks*4*K<=historical+paid&&Double.isFinite(gain+brier));
            int selected=0,finished=0,good=0,bad=0,count=0;
            for(int i=0;i<ARMS;i++){
                require(won[i]<=decisive[i]&&decisive[i]<=tests[i]&&tests[i]<=paid
                    &&routed[i]<=chosen[i]&&routed[i]<=tests[i]&&earned[i]+lost[i]<=routed[i]);
                selected+=chosen[i];finished+=routed[i];good+=earned[i];bad+=lost[i];
            }
            for(int k:fields)count+=k;
            require(selected==used&&finished==settled&&good==rescued&&bad==harmed&&count==forks);
        }
    }
    static final class Trial {
        final RankDuelR24 votes=new RankDuelR24(10000,true);
        final double fee;
        int reset;
        boolean active;
        double gain,brier,peak;
        Trial(int birth){
            fee=StrictMath.log(ARMS*(birth+1.)*(birth+2.));
        }
        double score(){return active?edge():Double.NEGATIVE_INFINITY;}
        private double edge(){
            // An old win cannot cover unlimited subsequent loss. Require
            // both proper scores and favourable decisive disagreements.
            if(gain<=0.||brier<=0.||votes.size<2)return Double.NEGATIVE_INFINITY;
            double cost=fee+StrictMath.log((reset+1.)*(reset+2.));
            return Math.min(gain,votes.score(true))-cost;
        }
        void pay(int i,int baseline,int alt,int y,double log,double square,Log r){
            r.tests[i]++;gain+=log;brier+=square;peak=Math.max(peak,gain);
            boolean better=false;
            if(((baseline^alt)&(1<<y))!=0){
                better=(alt&(1<<y))!=0;
                r.decisive[i]++;if(better)r.won[i]++;
                votes.pay(baseline,alt,y,true);
            }
            if(peak-gain>fee+StrictMath.log((reset+1.)*(reset+2.))){
                active=false;gain=brier=peak=0.;votes.clear();reset++;r.removed++;
                return;
            }
            // A losing pair can roll a poor old sample out of a suffix.
            // A tied hit can improve the log score. Neither can activate
            // or revive a challenge without a fresh decisive victory.
            active=(active||better)&&edge()>0.;
        }
    }
    static final class Leaf {
        final int level,birth;
        int fork=-1,examples,visits;
        int[] response=new int[K];
        Probes probes;
        Trial[] trials=new Trial[ARMS];
        Leaf left,right;
        Leaf(int depth,int id,boolean split){level=depth;birth=id;if(split)probes=new Probes();}
        void split(int field,int serial){
            fork=field;
            left=new Leaf(level+1,2*serial-1,true);
            right=new Leaf(level+1,2*serial,true);
            probes=null;response=null;trials=null;
        }
        Trial trial(int i){
            if(trials[i]==null)trials[i]=new Trial(birth);
            return trials[i];
        }
        // The response is the slot occupied by the target's actual
        // predecessor in the last visible permutation. No digit marginal.
        void predict(double[] p){
            for(int k=0;k<K;k++)p[k]=(response[k]+.5)/(examples+.5*K);
        }
    }
    final Log audit;
    final MatrixContextR24 geometry;
    final boolean separate;
    final SetReliabilityR24 rank=new SetReliabilityR24(true);
    final byte[] frozen=new byte[FIELDS],retrospective=new byte[FIELDS];
    final double[] reference=new double[K];
    final double[][] rivals=new double[ARMS][K];
    final int[] masks=new int[ARMS];
    Leaf root,previous,pending;
    int refMask,pick,serial;
    MatrixRecallR24(Scale[] scales,int position,boolean split,Log record){
        audit=record;separate=split;
        geometry=new MatrixContextR24(scales,position);clear();
    }
    void clear(){
        root=new Leaf(0,0,separate);pending=previous=null;serial=0;
    }
    Leaf locate(byte[] observation){
        Leaf p=root;
        while(p.fork>=0){
            byte direction=observation[p.fork];
            if(direction==0)return null;
            p=direction>0?p.right:p.left;
        }
        return p;
    }
    private void observe(Leaf p,byte[] flags,int y){
        p.response[y]++;p.examples++;
        if(!separate)return;
        int chosen=p.probes.update(flags,y,serial);
        if(chosen<0)return;
        audit.fields[chosen]++;audit.forks++;audit.last=chosen;
        audit.depth=Math.max(audit.depth,p.level+1);
        // Never copy selected parent's labels or victories into children.
        p.split(chosen,++serial);
    }
    void backfill(Scale[] scales,LagWordR24.Coordinates path,int anchor,int length,
                  double[] expr,int y){
        if(!separate||geometry.encode(scales,path,anchor,length,expr,true,retrospective)==0)return;
        Leaf p=locate(retrospective);
        if(p==null)return;
        observe(p,retrospective,y);audit.historical++;
    }
    /**
     * Selection uses old credits only. One frozen copy survives until this
     * one-step answer is disclosed on time. Backfill uses different arrays.
     */
    void issue(Scale[] scales,LagWordR24.Coordinates path,int anchor,int length,
               double[] expr,double[] baseline,double[] weights,double total,double[] prediction){
        pending=null;pick=-1;audit.latest=-1;
        if(geometry.encode(scales,path,anchor,length,expr,false,frozen)==0)return;
        refMask=rank.seal(prediction,0)&MASK;
        if(refMask==0)return;
        Leaf p=locate(frozen);
        if(p==null)return;
        System.arraycopy(prediction,0,reference,0,K);
        pending=p;audit.tickets++;
        if(p!=root){
            audit.matched++;
            if(p!=previous&&p.visits!=0)audit.returns++;
        }
        p.visits++;previous=p;
        Arrays.fill(masks,0);
        for(int i=0;i<MARKS.length;i++)if(weights[i]>0.){
            require(scales[i]!=null&&scales[i].issue.ready&&total>weights[i]);
            double[] alt=rivals[i];
            // Use a positive sum. Subtracting a dominating component can
            // round a small but valid probability to zero.
            double norm=1.;
            for(int j=0;j<MARKS.length;j++)if(j!=i)norm+=weights[j];
            for(int k=0;k<K;k++){
                double v=baseline[k];
                for(int j=0;j<MARKS.length;j++)if(j!=i&&weights[j]>0.)v+=weights[j]*scales[j].issue.p[k];
                alt[k]=v/norm;
            }
            masks[i]=rank.seal(alt,0)&MASK;
        }
        if(p!=root&&p.examples>=2*K){
            p.predict(rivals[CONDITIONAL]);
            masks[CONDITIONAL]=rank.seal(rivals[CONDITIONAL],0)&MASK;
        }
        double best=0.;
        for(int i=0;i<ARMS;i++)if(masks[i]!=0){
            double net=p.trial(i).score();
            if(net>best){pick=i;best=net;}
        }
        if(pick>=0){
            System.arraycopy(rivals[pick],0,prediction,0,K);
            audit.chosen[pick]++;audit.used++;audit.latest=pick;
        }
    }
    void settle(int y){
        Leaf p=pending;
        if(p==null)return;
        require(y>=0&&y<K);
        pending=null;audit.paid++;
        int b=(refMask>>y)&1;
        double err=mass(refMask,reference,0)-b;
        for(int i=0;i<ARMS;i++){
            int alt=masks[i];if(alt==0)continue;
            int a=(alt>>y)&1;
            double gain=StrictMath.log(rivals[i][y]/reference[y]);
            double miss=mass(alt,rivals[i],0)-a;
            double delta=err*err-miss*miss;
            require(Double.isFinite(gain+delta));
            if(i==pick){
                audit.settled++;audit.routed[i]++;
                audit.gain+=gain;audit.brier+=delta;
                if(alt!=refMask)audit.swaps++;
                if(a>b){audit.rescued++;audit.earned[i]++;}
                if(a<b){audit.harmed++;audit.lost[i]++;}
            }
            // An intervening late batch can have split this leaf since
            // issue. Count the frozen pair without transferring a vote.
            if(p.fork<0)p.trial(i).pay(i,refMask,alt,y,gain,delta,audit);
            else{
                audit.tests[i]++;
                if(a!=b){audit.decisive[i]++;if(a>b)audit.won[i]++;}
            }
        }
        if(p.fork<0)observe(p,frozen,y);
    }
}
