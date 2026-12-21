package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24.*;

/**
 * Disjoint authorities for mass, ordering and the incumbent clock.
 * A reduction in Brier loss cannot buy a seat. An exchange cannot
 * alter the top-three mass of the incumbent forecast or break a boundary
 * tie. These accounts have no authority to issue a formal action.
 */
final class RemapExchangeR24 {
    static final int CAL=0,PAIR=1,N=2;
    static final double PRICE=StrictMath.log(2.*N);
    static final class Offer {
        int epoch,mask;
        double stake;
    }
    static final class Account {
        int epoch,w,l,trials,won,lost,revoked,late,changes;
        double credit,peak;
        void clear(){epoch++;w=l=0;credit=peak=0.;}
        void quote(Offer q,int mask){
            q.mask=mask;q.epoch=epoch;
            q.stake=Math.max(0.,(w-l)/(w+l+1.));
        }
        double accepted(Offer q,int base){
            if(q.mask==0||base==0||q.mask==base||q.epoch!=epoch||q.stake<=0.||w<=l)return 0.;
            return Math.max(0.,credit-PRICE);
        }
        boolean settle(Offer q,int base,int expected,boolean renew){
            if(q.mask==0||base==0||q.mask==base)return false;
            int d=((q.mask>>>expected)&1)-((base>>>expected)&1);
            trials++;
            if(d>0)won++;else if(d<0)lost++;
            if(q.epoch!=epoch){late++;return false;}
            if(d==0)return false;
            if(d>0)w++;else l++;
            credit+=StrictMath.log1p(q.stake*d);
            peak=Math.max(peak,credit);
            if(renew&&peak-credit>PRICE){clear();revoked++;return true;}
            return false;
        }
    }
    static final class Receipt {
        final RemapRankR24.Receipt pairs=new RemapRankR24.Receipt();
        final Offer[] offers={new Offer(),new Offer()};
        final double[] shape=new double[K];
        int epoch,base,route;
        boolean measured;
    }
    final Account[] accounts={new Account(),new Account()};
    final RemapRankR24 learner;
    private final int slot;
    private final Cut cut;
    private final double[] source=new double[K],shape=new double[K],trial=new double[K];
    private final int[] order=new int[K];
    int epoch,reshaped,shapeTrials,conserved,unchanged,stale;
    double shapeGain,shapeCredit;
    RemapExchangeR24(int slot,Cut mode){
        this.slot=slot;cut=mode;learner=new RemapRankR24(slot);
        clear();
    }
    void clear(){
        epoch++;shapeCredit=0.;learner.clear();
        for(Account a:accounts)a.clear();
    }
    private static int mask(double[] x){
        int set=0;
        for(int i=0;i<K;i++){
            int ahead=0;
            for(int j=0;j<K;j++)if(j!=i&&x[j]+1.e-13>=x[i])ahead++;
            if(ahead<3)set|=1<<i;
        }
        return Integer.bitCount(set)==3?set:0;
    }
    static int bit(int m,int k){return (m>>>k)&1;}
    // Keep every tie within a block tied. For a rank exchange the
    // values within one side of the cut may originally have been
    // equal. Giving arbitrarily chosen digits unequal masses would
    // introduce an unearned secondary signal.
    private void assign(int selected,double[] target){
        for(int j=0;j<K;j++){
            int k=j;
            while(k>0){
                int h=order[k-1];
                if(bit(selected,h)>bit(selected,j)
                        ||bit(selected,h)==bit(selected,j)&&source[h]>=source[j])break;
                order[k--]=h;
            }
            order[k]=j;
        }
        for(int a=0,b;a<K;a=b){
            b=a+1;
            double total=shape[K-1-a];
            while(b<K&&bit(selected,order[b])==bit(selected,order[a])&&source[order[b]]==source[order[a]])
                total+=shape[K-1-b++];
            for(int i=a;i<b;i++)target[order[i]]=total/(b-a);
        }
    }
    int issue(Receipt r,Frame frame,int read,double[] f,RemapBalanceR24.Receipt correction,
              boolean qualified,int choice,double[] target){
        r.route=-1;r.epoch=epoch;r.measured=false;
        if(choice!=0){conserved++;return -1;}
        System.arraycopy(f,K*slot,source,0,K);
        r.base=mask(source);
        if(r.base==0){unchanged++;return -1;}
        r.measured=true;
        System.arraycopy(correction.issued,K*slot,trial,0,K);
        accounts[CAL].quote(r.offers[CAL],mask(trial));
        int candidate=cut==Cut.NO_PAIR||cut==Cut.NO_RANK?0:
                learner.propose(r.pairs,read,f,correction.issued,frame);
        accounts[PAIR].quote(r.offers[PAIR],candidate);
        System.arraycopy(trial,0,shape,0,K);
        Arrays.sort(shape);assign(r.base,r.shape);
        boolean allowShape=qualified&&shapeCredit>0.&&mask(r.shape)==r.base&&cut!=Cut.NO_SHAPE;
        double lead=0.;
        for(int j=0;j<N&&cut!=Cut.NO_RANK;j++){
            if(j==CAL&&cut==Cut.NO_CAL_RANK)continue;
            double value=accounts[j].accepted(r.offers[j],r.base);
            if(value>lead){lead=value;r.route=j;}
        }
        if(r.route>=0){
            System.arraycopy(source,0,shape,0,K);Arrays.sort(shape);
            int selected=r.offers[r.route].mask;
            assign(selected,trial);
            if(mask(trial)!=selected)throw new IllegalStateException("R24_REMAP_SEATS");
            accounts[r.route].changes++;
        }else if(allowShape){
            System.arraycopy(r.shape,0,trial,0,K);r.route=N;reshaped++;
        }else{unchanged++;return -1;}
        for(int j=0;j<K;j++)target[j]=trial[frame.prior[j]];
        return r.route;
    }
    void settle(Receipt r,double[] f,int answer){
        if(!r.measured)return;
        if(r.epoch!=epoch){stale++;return;}
        boolean renew=cut!=Cut.STICKY;
        if(cut!=Cut.NO_RANK){
            accounts[CAL].settle(r.offers[CAL],r.base,answer,renew);
            if(cut!=Cut.NO_PAIR){
                boolean retire=accounts[PAIR].settle(r.offers[PAIR],r.base,answer,renew);
                if(retire)learner.clear();
                learner.learn(r.pairs,answer);
            }
        }
        double gain=0.;
        for(int j=0;j<K;j++){
            double y=answer==j?1.:0.,old=f[slot*K+j]-y,fresh=r.shape[j]-y;
            gain+=old*old-fresh*fresh;
        }
        shapeGain+=gain;shapeCredit+=gain;shapeTrials++;
    }
}
