package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Prequential kernel on permutation edges. Each column is a probability over
 * *previous slots*, transported back to numbers only when making a forecast.
 * A slot marginal, a transition conditional on an anchor edge, the inverse
 * image under the last permutation, and conditional departure after a run
 * of repeated edges are different hypotheses. Time constants
 * and change rates are latent inside ONE primitive, never separate policies.
 *
 * The score of an expert is frozen at issuance. Its log evidence can change
 * future weights only when that issue is visible. A late label cannot create a
 * forecast or rewrite an intervening one. A large discontinuity clears state.
 */
final class RegimeSwitchR24 {
    static final String OP="regime_transport";
    static final String ABI="R24_SETTLED_SLOT_TRANSPORT_1";
    static final int WORK_PER_ROW=4096;
    static final int STATE_BYTES=196608;
    static final int PENDING=64;
    private static final int MODES=4, SCALES=5, K=SCALES*MODES+1, TRACKERS=3;
    private static final int[] HALF_LIVES={4,24,128,512,2048};
    static java.util.List<Integer> horizons(){
        java.util.List<Integer> result=new java.util.ArrayList<>();
        for(int v:HALF_LIVES)result.add(v);
        return result;
    }
    private static final double[] SHARE={1./6,1./64,1./512};
    private static final double[] DECAY=new double[SCALES];
    static {for(int h=0;h<SCALES;h++)DECAY[h]=StrictMath.pow(.5,1./HALF_LIVES[h]);}

    /** Optional replay diagnostics. No identifiers or picks are exported. */
    static final class Audit {
        int frozen,settled,delayed,expired,skipped,resets,pending,usable;
        double motion;
        int scale=-1,method=-1;
        final double[] mass=new double[SCALES+1];
        final double[] byMethod=new double[MODES+1];
    }
    enum Cut { FULL, FROZEN, NO_SWITCH, NO_CONTEXT, NO_COMPOSITION, NO_DURATION, LONG_ONLY }
    private final int target,anchor;
    private final Cut cut;
    private final Audit audit;
    private final double[] weight=new double[TRACKERS*K], tracker=new double[TRACKERS];
    private final double[] marginal=new double[SCALES*10], residual=new double[SCALES*10];
    private final double[] table=new double[SCALES*100], total=new double[SCALES], seen=new double[SCALES*10];
    private final double[] mix=new double[K], losses=new double[K];
    private final double[] forecast=new double[PENDING*K*10], hedge=new double[PENDING*TRACKERS*K];
    private final int[] issue=new int[PENDING], context=new int[PENDING], inverse=new int[10], edge=new int[10];
    // Exact early ages, dyadic tail thereafter. The terminal bin is open.
    private static final int AGES=76;
    private final double[] exposure=new double[SCALES*AGES], exits=new double[SCALES*AGES];
    private final double[] jumps=new double[SCALES*100], origin=new double[SCALES*10];
    private final double[] atRisk=new double[SCALES], departures=new double[SCALES];
    private final int[] priorSlot=new int[PENDING], priorAge=new int[PENDING];
    private int runEnd,runSlot,age;
    private int revealed,queued;
    private static int bucket(int length){
        return length<=64?length-1:Math.min(AGES-1,64+31-Integer.numberOfLeadingZeros(length)-6);
    }

    private RegimeSwitchR24(int target,int anchor,Cut cut,Audit audit){
        this.target=target-1;this.anchor=anchor-1;this.cut=cut;this.audit=audit;
        reset();
    }
    private void reset(){
        if(audit!=null){audit.expired+=queued;audit.pending=0;}
        Arrays.fill(issue,-1);
        Arrays.fill(marginal,0);Arrays.fill(table,0);Arrays.fill(seen,0);
        Arrays.fill(residual,0);Arrays.fill(total,0);
        for(int r=0;r<TRACKERS;r++){
            tracker[r]=1./TRACKERS;
            for(int k=0;k<K;k++)weight[r*K+k]=prior(k);
        }
        Arrays.fill(exposure,0);Arrays.fill(exits,0);Arrays.fill(jumps,0);Arrays.fill(origin,0);
        Arrays.fill(atRisk,0);Arrays.fill(departures,0);
        revealed=queued=age=0;runEnd=runSlot=-1;
    }
    private double prior(int k){
        if(cut==Cut.FROZEN)return k==K-1?1:0;
        if(k==K-1)return .25;
        if(cut==Cut.LONG_ONLY&&k/MODES!=SCALES-1)return 0;
        if(k%MODES==1&&cut==Cut.NO_CONTEXT||k%MODES==2&&cut==Cut.NO_COMPOSITION
                ||k%MODES==3&&cut==Cut.NO_DURATION)return 0;
        int m=(cut==Cut.NO_CONTEXT||cut==Cut.NO_COMPOSITION||cut==Cut.NO_DURATION)?MODES-1:MODES;
        return .75/((cut==Cut.LONG_ONLY?1:SCALES)*m);
    }
    private void decay(){
        for(int h=0;h<SCALES;h++){
            double factor=DECAY[h];
            total[h]*=factor;atRisk[h]*=factor;departures[h]*=factor;
            for(int i=h*AGES;i<(h+1)*AGES;i++){exposure[i]*=factor;exits[i]*=factor;}
            for(int i=h*10;i<(h+1)*10;i++){
                origin[i]*=factor;seen[i]*=factor;marginal[i]*=factor;residual[i]*=factor;
            }
            for(int i=h*100;i<(h+1)*100;i++){table[i]*=factor;jumps[i]*=factor;}
        }
    }
    private void edges(int[][] data,int i){
        // edge[s] = the slot one step earlier which supplied slot s.
        for(int j=0;j<10;j++)inverse[data[i-2][j]-1]=j;
        for(int j=0;j<10;j++)edge[j]=inverse[data[i-1][j]-1];
        for(int s=0;s<10;s++)inverse[edge[s]]=s;
    }
    private void prepare(int b,int[][] draws,int i,double[] output){
        edges(draws,i);
        int previous=edge[anchor];
        int last=priorSlot[b]=runEnd==i-1?runSlot:-1;
        int band=priorAge[b]=last<0?-1:bucket(age);
        int start=b*K*10;
        // Whenever the mapping repeats, inverse[next slot] concentrates
        // around the target. Learn its whole distribution including failures.
        for(int h=0;h<SCALES;h++){
            int row=h*10+previous;
            double norm=total[h]+5.,shrink=StrictMath.sqrt(1+seen[row]);
            int dst=start+10*h*MODES;
            // Empirical Bayes discrete hazard. The age-specific exit
            // probability backs off to all preceding settled transitions.
            int rowLast=h*10+last,risk=h*AGES+band;
            double change=last<0?0:(exits[risk]+(departures[h]+.5)/(atRisk[h]+1))/(exposure[risk]+1);
            double rest=last<0?1:norm-marginal[rowLast]-.5;
            for(int j=0;j<10;j++){
                double base=(marginal[h*10+j]+.5)/norm;
                forecast[dst+j]=base;
                forecast[dst+10+j]=(table[10*row+j]+shrink*base)/(seen[row]+shrink);
                forecast[dst+20+j]=(residual[h*10+inverse[j]]+.5)/norm;
                forecast[dst+30+j]=last<0?base:j==last?1-change:change*
                        (jumps[10*rowLast+j]+(marginal[h*10+j]+.5)/rest)/(origin[rowLast]+1);
            }
        }
        Arrays.fill(forecast,start+(K-1)*10,start+K*10,.1);
        System.arraycopy(weight,0,hedge,b*TRACKERS*K,TRACKERS*K);
        Arrays.fill(mix,0);
        for(int r=0;r<TRACKERS;r++)for(int k=0;k<K;k++)mix[k]+=tracker[r]*weight[r*K+k];
        if(revealed>=PermutationLearnerR24.WARM){
            for(int j=0;j<10;j++){
                double p=0;
                for(int k=0;k<K;k++)p+=mix[k]*forecast[start+k*10+j];
                output[i*10+draws[i-1][j]-1]=p;
            }
            if(audit!=null)audit.usable++;
        }
        issue[b]=i;context[b]=previous;queued++;
        if(audit!=null){
            audit.frozen++;audit.pending=queued;
            Arrays.fill(audit.mass,0);Arrays.fill(audit.byMethod,0);
            for(int k=0;k<K;k++){
                audit.mass[k/MODES]+=mix[k];
                audit.byMethod[k==K-1?MODES:k%MODES]+=mix[k];
            }
            audit.scale=largest(audit.mass);audit.method=largest(audit.byMethod);
        }
    }
    private static int largest(double[] v){
        int top=0;
        for(int i=1;i<v.length;i++)if(v[i]>v[top])top=i;
        return top;
    }
    private void update(int b,int winner,int delay){
        for(int k=0;k<K;k++)losses[k]=forecast[(b*K+k)*10+winner];
        double sum=0;
        for(int r=0;r<TRACKERS;r++){
            int base=r*K;
            double issued=0,current=0;
            for(int k=0;k<K;k++){
                issued+=hedge[b*TRACKERS*K+base+k]*losses[k];
                current+=weight[base+k]*losses[k];
            }
            // Compare the distributions actually issued. Assimilate
            // delayed evidence in arrival order, discounting stale scores.
            double relevance=1./(1.+delay);
            tracker[r]*=(1-relevance)*.1+relevance*issued;
            sum+=tracker[r];
            if(cut==Cut.NO_SWITCH)continue;
            for(int k=0;k<K;k++){
                double old=weight[base+k];
                double learned=(1-SHARE[r])*old*losses[k]/current+SHARE[r]*prior(k);
                weight[base+k]=old*(1-relevance)+learned*relevance;
                if(audit!=null)audit.motion+=Math.abs(old-weight[base+k]);
            }
        }
        for(int r=0;r<TRACKERS;r++)tracker[r]=.995*tracker[r]/sum+.005/TRACKERS;
    }
    private void accept(int[][] draws,int[][] labels,int b,int index){
        int t=issue[b],delay=index-t-1;
        int label=labels[t][target],winner=0;
        while(winner<10&&draws[t-1][winner]!=label)winner++;
        if(winner==10)throw new IllegalArgumentException("R24_REGIME_INVALID_OUTCOME");
        if(cut!=Cut.FROZEN){
            update(b,winner,delay);
            edges(draws,t);
            for(int h=0;h<SCALES;h++){
                int row=h*10+context[b];
                double m=delay==0?1:StrictMath.pow(DECAY[h],delay);
                total[h]+=m;marginal[h*10+winner]+=m;
                residual[h*10+inverse[winner]]+=m;
                table[row*10+winner]+=m;seen[row]+=m;
                int from=priorSlot[b];
                if(from>=0){
                    int bin=h*AGES+priorAge[b];
                    exposure[bin]+=m;atRisk[h]+=m;
                    if(from!=winner){
                        exits[bin]+=m;departures[h]+=m;
                        jumps[(h*10+from)*10+winner]+=m;origin[h*10+from]+=m;
                    }
                }
            }
        }
        // A late observation updates the frozen exposure above, but must
        // never extend a run through missing or intervening forecasts.
        if(delay==0){
            age=runEnd==t-1&&runSlot==winner?age+1:1;
            runEnd=t;runSlot=winner;
        }
        revealed++;queued--;issue[b]=-1;
        if(audit!=null){
            audit.settled++;
            if(delay>0)audit.delayed++;
            audit.pending=queued;
        }
    }
    private static boolean visible(ReplayDatasetR27 d,int row,long cut){
        return d.legacyIdentityR31||d.recordedDrawKnownByR341(row,cut);
    }
    private void step(ReplayDatasetR27 d,int[][] labels,int i,long cutoff,double[] output){
        decay();
        if(queued!=0){
            // Each queued item belongs to an earlier prediction made with
            // then-available inputs. Order simultaneous arrivals by issue.
            for(int t=Math.max(0,i-PENDING);t<i&&queued>0;t++){
                int slot=t%PENDING;
                if(issue[slot]==t&&visible(d,t,cutoff))accept(d.draws,labels,slot,i);
            }
        }
        int b=i%PENDING;
        if(issue[b]>=0){
            queued--;issue[b]=-1;
            if(audit!=null){audit.expired++;audit.pending=queued;}
        }
        if(i<2||!d.consecutive(i,2)||!visible(d,i-1,cutoff)||!visible(d,i-2,cutoff)){
            if(audit!=null)audit.skipped++;
            return;
        }
        prepare(b,d.draws,i,output);
    }
    static void fill(ReplayDatasetR27 d,int target,int anchor,Cut cut,double[] scores,
                     int[][] labels,int end,Audit audit){
        if(target<1||target>10||anchor<1||anchor>10||cut==null||scores.length!=10*d.size()
                ||end<0||end>d.size()||labels.length<end)
            throw new IllegalArgumentException("R24_REGIME_SHAPE");
        Arrays.fill(scores,Double.NaN);
        RegimeSwitchR24 model=new RegimeSwitchR24(target,anchor,cut,audit);
        long last=-1;
        for(int i=0;i<end;i++){
            CooperativeContinuationR26.poll();
            long at=d.causal.before(i);
            if(i!=0&&(!d.consecutive(i,1)||(!d.legacyIdentityR31&&(at<=0||at<=last||last<=0)))){
                model.reset();
                if(audit!=null)audit.resets++;
            }
            last=at;
            if(at>0||d.legacyIdentityR31)model.step(d,labels,i,at,scores);
            else if(audit!=null)audit.skipped++;
        }
    }
}
