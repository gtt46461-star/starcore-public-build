package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** A card can only read the preceding 24 visible permutations. Target
 * labels are passed separately, after every teacher has predicted. */
final class CardRowsR35 {
    static final int HISTORY=24,SIZE=100;
    final int[] past=new int[HISTORY*10],source=new int[HISTORY*10],age=new int[SIZE];
    final long target;
    final int repeats,swaps;
    private CardRowsR35(int[][] rows,int t,long target){
        require(t>=HISTORY&&t<=rows.length&&target>0);
        this.target=target;
        for(int lag=0;lag<HISTORY;lag++){
            int[] row=rows[t-1-lag];
            permutation(row);
            for(int p=0;p<10;p++){
                int d=row[p]-1;
                past[10*lag+p]=d;
                source[10*lag+d]=p;
                if(age[10*p+d]==0)age[10*p+d]=lag+1;
            }
        }
        int same=0,back=0;
        for(int p=0;p<10;p++){
            int old=source[10+past[p]];
            if(old==p)same++;
            else if(old>p&&source[10+past[old]]==p)back++;
        }
        repeats=same;swaps=back;
    }
    static CardRowsR35 visible(ReplayDatasetR27 d,int t,int start,int end){
        require(available(d,t,start,end));
        return new CardRowsR35(d.draws,t,d.ordinals[t]);
    }
    static boolean available(ReplayDatasetR27 d,int t,int start,int end){
        if(d.legacyIdentityR31||d.rejectedRows!=0||start<0||end> d.size()||t<start||t-start<HISTORY||t>=end
                ||d.causal.depth(t)<HISTORY||!d.consecutive(t,HISTORY))return false;
        long planned=d.openTimeR31[t-1];
        if(planned<=0||planned>Long.MAX_VALUE-60000||d.openTimeR31[t]!=planned+60000)return false;
        for(int i=t-HISTORY;i<t;i++){
            if(d.openTimeR31[i]!=planned-(t-1-i)*60000L||!d.recordedDrawKnownByR341(i,planned+4000)
                    ||d.knownAtR31[i]>=planned+4000)return false;
        }
        return true;
    }
    static void permutation(int[] row){
        require(row!=null&&row.length==10);
        int mask=0;
        for(int v:row){require(v>=1&&v<=10);mask|=1<<(v-1);}
        require(mask==1023);
    }
    static void require(boolean ok){if(!ok)throw new IllegalArgumentException("R35_CARD_INPUT");}
    int from(int d,int lag){return source[10*(lag-1)+d];}
    int at(int p,int lag){return past[10*(lag-1)+p];}
    static int mask(double[] row,int p){
        int taken=0;
        for(int k=0;k<3;k++){
            int index=-1;
            for(int d=0;d<10;d++)if((taken&(1<<d))==0&&(index<0||row[10*p+d]>row[10*p+index]))index=d;
            taken|=1<<index;
        }
        return taken;
    }
    static double mass(double[] row,int p,int bits){
        double sum=0;
        for(int d=0;d<10;d++)if((bits&(1<<d))!=0)sum+=row[10*p+d];
        return sum;
    }
    static boolean hit(int mask,int number){return (mask&(1<<(number-1)))!=0;}
    static double clip(double v,double low,double high){return Math.max(low,Math.min(v,high));}
    static double logistic(double x){return 1/(1+StrictMath.exp(-clip(x,-32,32)));}
    static double entropy(double[] a,int p){
        double h=0;
        for(int i=10*p;i<10*p+10;i++)if(a[i]>0)h-=a[i]*StrictMath.log(a[i]);
        return h;
    }
    static void normalize(double[] a,int from,boolean logits){
        double total=0,max=Double.NEGATIVE_INFINITY;
        for(int i=from;i<from+10;i++)max=Math.max(max,a[i]);
        for(int i=from;i<from+10;i++){
            if(logits)a[i]=StrictMath.exp(a[i]-max);
            require(a[i]>=0);
            total+=a[i];
        }
        require(total>0&&Double.isFinite(total));
        for(int i=from;i<from+10;i++)a[i]/=total;
    }
    static void normalize(double[] a,boolean logits){
        for(int i=0;i<SIZE;i+=10)normalize(a,i,logits);
    }
    static double brier(double[] a,int p,int digit){
        double loss=1-2*a[10*p+digit];
        for(int i=p*10;i<p*10+10;i++)loss+=a[i]*a[i];
        return loss;
    }
    static double[] mix(double[] first,double[] last,double weight){
        double[] out=new double[SIZE];
        for(int i=0;i<SIZE;i++)out[i]=weight*first[i]+(1-weight)*last[i];
        return out;
    }
}
