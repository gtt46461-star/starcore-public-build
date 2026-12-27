package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.Law.*;
import com.ethk3.novaonepro.strategyv2.CardFieldR35.Frame;

/** Matched, target-forward comparisons. The gate, state filter, selected
 * action calibrator and prototype index consume their own past errors. */
final class CardCommitteeR35 {
    private static final int BINS=32,SPAN=128,STATES=6;
    private final double[] fast,slow,regret,covariance,change,local,conflict,route,tree,filter,
            histogram,tape,prototype,correction,calibrate;
    CardCommitteeR35(CardFieldR35 m){
        fast=m.allocate(SIZE);slow=m.allocate(SIZE);Arrays.fill(fast,.1);Arrays.fill(slow,.1);
        regret=m.allocate(10);covariance=m.allocate(30);
        change=m.allocate(30);local=m.allocate(SIZE);Arrays.fill(local,.1);
        conflict=m.allocate(4);route=m.allocate(40);tree=m.allocate(10);
        filter=m.allocate(30);
        for(int p=0;p<10;p++)filter[p]=.5;
        histogram=m.allocate(BINS*2);tape=m.allocate(SPAN*2);
        prototype=m.allocate(6*STATES);
        correction=m.allocate(5);calibrate=m.allocate(3);
    }
    private static double disagreement(double[] a,double[] b,int p){
        double v=0;
        for(int i=p*10;i<p*10+10;i++)v+=Math.abs(a[i]-b[i]);
        return v*.5;
    }
    private static double gate(double[] a,double[] b,int p,double[] weights,double[] inputs){
        inputs[0]=1;inputs[1]=disagreement(a,b,p);inputs[2]=entropy(a,p)-entropy(b,p);
        inputs[3]=inputs[1]*inputs[2];
        double dot=0;
        for(int j=0;j<inputs.length;j++)dot+=weights[j]*inputs[j];
        return logistic(dot);
    }
    private static double retarget(double[] a,double[] result,int p,double gain){
        int bits=mask(a,p);
        double raw=mass(a,p,bits);
        double q=clip(gain,.3,.97);
        // Rescale selected and remaining classes without introducing a
        // negative category or switching a member around the cut.
        double third=1,fourth=0;
        for(int d=0;d<10;d++){
            double v=a[10*p+d];
            if((bits&(1<<d))!=0)third=Math.min(third,v);
            else fourth=Math.max(fourth,v);
        }
        if(raw<1&&third>0){
            double ratio=fourth*raw/(third*(1-raw));
            q=Math.max(q,ratio/(1+ratio));
        }
        if(raw>=1||raw<=0)q=raw;
        for(int d=0;d<10;d++){
            int i=p*10+d;
            result[i]=q==raw?a[i]:a[i]*((bits&(1<<d))!=0?q/raw:(1-q)/(1-raw));
        }
        return q;
    }
    private double[] isotonic(){
        // Weighted pool-adjacent-violators over the last SPAN selected
        // triples. Empty bins contribute no observations.
        int[] start=new int[BINS];
        double[] sum=new double[BINS],count=new double[BINS],out=new double[BINS];
        int size=0;
        for(int j=0;j<BINS;j++){
            if(histogram[j]==0)continue;
            start[size]=j;count[size]=histogram[j]+8;
            sum[size]=histogram[BINS+j]+8*(j+.5)/BINS;
            size++;
            while(size>1&&sum[size-2]*count[size-1]>sum[size-1]*count[size-2]){
                size--;sum[size-1]+=sum[size];count[size-1]+=count[size];
            }
        }
        Arrays.fill(out,Double.NaN);
        for(int k=0;k<size;k++)Arrays.fill(out,k==0?0:start[k],k+1<size?start[k+1]:BINS,sum[k]/count[k]);
        return out;
    }
    private static int bin(double m){return Math.min(BINS-1,(int)(m*BINS));}
    private static int select(double[] a){
        int best=0;double top=-1;
        for(int p=0;p<10;p++){
            double mass=mass(a,p,mask(a,p));
            if(mass>top){best=p;top=mass;}
        }
        return best;
    }
    private static double[] features(double[] a,double[] b,int p){
        int selected=mask(a,p);
        double inside=1,outside=0;
        for(int d=0;d<10;d++){
            double q=a[10*p+d];
            if((selected&(1<<d))!=0)inside=Math.min(inside,q);
            else outside=Math.max(outside,q);
        }
        return new double[]{1,mass(a,p,selected)-.3,inside-outside,
                mass(a,p,selected)-mass(b,p,mask(b,p)),disagreement(a,b,p)};
    }
    private double paired(double[] features){
        double y=0;
        for(int i=0;i<features.length;i++)y+=correction[i]*features[i];
        return StrictMath.tanh(y);
    }
    private double selected(double m,double delta){
        return logistic(StrictMath.log(m/(1-m))+calibrate[0]+calibrate[1]*(m-.3)+calibrate[2]*delta);
    }
    private static void combine(double[] out,int p,double[] a,double[] b,double alpha){
        for(int i=p*10;i<p*10+10;i++)out[i]=alpha*a[i]+(1-alpha)*b[i];
    }
    private int find(CardRowsR35 x){
        int match=-1;double best=1.25;
        for(int k=0;k<prototype.length;k+=6)if(prototype[k]>0){
            double a=x.repeats-prototype[k+1],b=x.swaps-prototype[k+2];
            double loss=change[10]/Math.max(1,change[20])-prototype[k+3];
            double distance=a*a+b*b+16*loss*loss;
            if(distance<best){match=k;best=distance;}
        }
        return match;
    }
    private void remember(CardRowsR35 x,double pairedLoss,int count){
        int k=find(x);
        if(k<0){
            k=0;while(k<prototype.length&&prototype[k]>0)k+=6;
            if(k==prototype.length)return; // Never evict an unrecognized regime.
        }
        double rate=1/++prototype[k];
        prototype[k+1]+=rate*(x.repeats-prototype[k+1]);
        prototype[k+2]+=rate*(x.swaps-prototype[k+2]);
        prototype[k+3]+=rate*(change[10]/Math.max(1,change[20])-prototype[k+3]);
        prototype[k+4]=clip(.995*prototype[k+4]+pairedLoss,-12,12);
        prototype[k+5]=count;
    }
    private int leaf(Frame f){
        // Split only with overlap in both leaves and a gain over the
        // unsplit mean. Nodes 1,2 condition on repeats, 3,4 on swaps.
        int node=0;double best=1.0;
        for(int left=1;left<=3;left+=2){
            double a=tree[left],b=tree[left+1];
            if(a<16||b<16)continue;
            double difference=tree[left+5]/a-tree[left+6]/b;
            double gain=difference*difference*a*b/(a+b);
            if(gain>best){best=gain;node=left+((left==1?f.x.repeats:f.x.swaps)>0?1:0);}
        }
        return node;
    }
    private double prior(int p){
        // Filter persistence is estimated from earlier soft transition
        // counts only. No backward smoothing enters the forecast.
        double stay=(filter[10+p]+18)/(filter[20+p]+20);
        return stay*filter[p]+(1-stay)*(1-filter[p]);
    }
    void predict(Frame f,int n){
        double[] a=f.get(H01),b=f.get(H02),c=f.get(H04);
        double[] h9=f.row(H09),h10=f.row(H10),h13=f.row(H13),h15=f.row(H15),
                h17=f.row(H17),h18=f.row(H18),h24=f.row(H24),h29=f.row(H29),h31=f.row(H31);
        double[] iso=isotonic(),inputs=new double[4];
        int node=leaf(f);
        int chosen=select(b),correctionSite=select(c);
        for(int p=0;p<10;p++){
            combine(h9,p,a,b,clip(gate(a,b,p,conflict,inputs),.05,.95));
            combine(h10,p,local,a,logistic(2*(change[p]-.9)));
            combine(h13,p,fast,slow,logistic(regret[p]));
            double aa=covariance[p]+1,bb=covariance[p+10]+1,ab=.85*covariance[p+20];
            combine(h15,p,b,c,clip((bb-ab)/(aa+bb-2*ab),0,1));
            double m=mass(b,p,mask(b,p)),fit=iso[bin(m)];
            retarget(b,h17,p,p==chosen&&n>=24&&Double.isFinite(fit)?fit:m);
            int key=p+(entropy(b,p)<entropy(c,p)?10:0);
            double margin=route[key+20]/(route[key]+20);
            combine(h18,p,b,c,Math.abs(margin)<.02?.5:(margin>0?1:0));
            combine(h24,p,a,b,prior(p));
            combine(h29,p,b,c,logistic(5*tree[node+5]/(tree[node]+16)));
            double delta=paired(features(c,a,p));
            double q=clip(mass(c,p,mask(c,p))+.25*delta,.3,.95);
            retarget(c,h31,p,p==correctionSite?selected(q,delta):q);
        }
        int k=find(f.x);
        f.store(H30,k<0||n-prototype[k+5]>512?slow.clone():mix(b,c,logistic(prototype[k+4])));
    }
    void observe(Frame f,int[] y,int n){
        double[] a=f.get(H01),b=f.get(H02),c=f.get(H04),inputs=new double[4],g=new double[4],slope=new double[5];
        int site=select(b),correctionSite=select(c);
        int slot=n%SPAN;
        if(n>=SPAN){
            int old=(int)tape[slot];
            histogram[old]--;histogram[BINS+old]-=tape[SPAN+slot];
        }
        int bits=mask(b,site),bin=bin(mass(b,site,bits));
        double success=hit(bits,y[site])?1:0;
        histogram[bin]++;histogram[BINS+bin]+=success;tape[slot]=bin;tape[SPAN+slot]=success;
        double pairedLoss=0,pairedHit=0;
        // Index lookup and insertion use the same pre-label state features.
        for(int p=0;p<10;p++)pairedLoss+=brier(c,p,y[p]-1)-brier(b,p,y[p]-1);
        remember(f.x,pairedLoss,n);
        for(int p=0;p<10;p++){
            int d=y[p]-1,index=10*p+d;
            double alpha=gate(a,b,p,conflict,inputs);
            double z=(a[index]-b[index])*alpha*(1-alpha)/f.get(H09)[index];
            if(alpha>.05&&alpha<.95)for(int j=0;j<4;j++)g[j]+=z*inputs[j];
            double loss=brier(a,p,d);
            double previous=change[p+10]/Math.max(1,change[p+20]);
            change[p]=n<24?0:clip(change[p]+loss-previous-.01,0,6);
            change[p+10]+=loss;change[p+20]++;
            regret[p]=clip(.98*regret[p]+1.5*(brier(slow,p,d)-brier(fast,p,d)),-10,10);
            for(int j=0;j<10;j++){
                int i=p*10+j;
                double label=j==d?1:0;
                fast[i]+=.12*(label-fast[i]);slow[i]+=.008*(label-slow[i]);
                local[i]+=.05*(label-local[i]);
                covariance[p]+=(label-b[i])*(label-b[i]);
                covariance[p+10]+=(label-c[i])*(label-c[i]);
                covariance[p+20]+=(label-b[i])*(label-c[i]);
            }
            int key=p+(entropy(b,p)<entropy(c,p)?10:0);
            int delta=(hit(mask(b,p),y[p])?1:0)-(hit(mask(c,p),y[p])?1:0);
            route[key]++;route[key+20]+=delta+.25*(brier(c,p,d)-brier(b,p,d));
            pairedHit+=delta;
            double first=prior(p);
            double normalizer=first*a[index]+(1-first)*b[index];
            double stay=(filter[10+p]+18)/(filter[20+p]+20);
            filter[10+p]+=stay*(filter[p]*a[index]+(1-filter[p])*b[index])/normalizer;
            filter[20+p]++;filter[p]=first*a[index]/normalizer;
            double[] features=features(c,a,p);
            double prediction=paired(features),truth=hit(mask(c,p),y[p])?1:0;
            double residual=truth-(hit(mask(a,p),y[p])?1:0)-prediction;
            for(int j=0;j<slope.length;j++)slope[j]+=residual*(1-prediction*prediction)*features[j];
            if(p==correctionSite){
                double m=clip(mass(c,p,mask(c,p))+.25*prediction,.3,.95);
                double grad=.05*(truth-selected(m,prediction));
                calibrate[0]+=grad;calibrate[1]+=grad*(m-.3);calibrate[2]+=grad*prediction;
            }
        }
        for(int j=0;j<4;j++)conflict[j]=.999*conflict[j]+.025*g[j];
        for(int j=0;j<slope.length;j++)correction[j]=.998*correction[j]+.009*slope[j];
        for(int node:new int[]{0,f.x.repeats>0?2:1,f.x.swaps>0?4:3}){
            tree[node]++;tree[node+5]+=pairedHit/10;
        }
    }
}
