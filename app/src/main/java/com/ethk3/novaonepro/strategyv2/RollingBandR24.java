package com.ethk3.novaonepro.strategyv2;

import java.util.Locale;
import static com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.*;

/**
 * Walk every available endpoint in the retained tape, in chronological
 * order. At endpoint e use only the prefix ending at e. Evaluate the
 * cumulative floor and every complete adjacent pair available at that
 * endpoint. Overlapping endpoints are descriptive, not independent trials.
 */
final class RollingBandR24 {
    final String history;
    final int checks,passed,run,longest,maxSpread,minimum,deficient,wide,maxLoss;
    final double shortfall;
    final int[] last;
    final boolean limited;

    static RollingBandR24 suffix(int[] tail,int n,int hits){
        if(n<2*WIDTH)return null;
        int m=Math.min(n,CAP);
        if(tail.length!=m+1||tail[0]!=0)throw new IllegalArgumentException("R24_BAND_LENGTH");
        char[] chronological=new char[m];
        for(int i=0;i<m;i++){
            int h=tail[i+1]-tail[i];
            if(h<0||h>1)throw new IllegalArgumentException("R24_BAND_OUTCOME");
            chronological[m-i-1]=h==1?'H':'L';
        }
        return new RollingBandR24(new String(chronological),n,hits);
    }
    RollingBandR24(String tape,long acts,long hits){
        if(tape==null||acts<2*WIDTH||hits<0||hits>acts||tape.length()!=Math.min(CAP,acts))
            throw new IllegalArgumentException("R24_BAND_RANGE");
        history=tape;
        long prior=acts-tape.length();limited=prior>0;
        int[] sum=new int[tape.length()+1];
        int losses=0,peak=0;
        for(int i=1;i<sum.length;i++){
            char v=tape.charAt(i-1);
            if(v!='H'&&v!='L')throw new IllegalArgumentException("R24_BAND_SYMBOL");
            sum[i]=sum[i-1]+(v=='H'?1:0);
            losses=v=='H'?0:losses+1;peak=Math.max(peak,losses);
        }
        maxLoss=peak;
        long oldHits=hits-sum[tape.length()];
        if(oldHits<0||oldHits>prior)throw new IllegalArgumentException("R24_BAND_PREFIX");
        int fits=0,tail=0,best=0,largest=0,low=10000,below=0,erratic=0;
        int pairs=0;
        for(int k=WIDTH;2*k<=tape.length();k*=2)pairs++;
        last=new int[2*pairs];
        double loss=0.;
        for(int e=2*WIDTH;e<=tape.length();e++){
            long a=prior+e,h=oldHits+sum[e];
            boolean floor=tier(h,a)>=MIN,stable=true;
            double miss=floor?0.:Math.max(0.,MIN/100.-h/(double)a);
            int j=0;
            for(int k=WIDTH;2*k<=e;k*=2){
                int x=sum[e-k]-sum[e-2*k],y=sum[e]-sum[e-k];
                if(e==tape.length()){last[j++]=x;last[j++]=y;}
                int smaller=Math.min(x,y),difference=Math.abs(x-y);
                low=Math.min(low,10000*smaller/k);
                largest=Math.max(largest,(10000*difference+k-1)/k);
                int need=(MIN*k+99)/100,allowed=(3*k-1)/100;
                floor&=smaller>=need;
                stable&=difference<=allowed;
                // Maximum deficit at an endpoint, never a sum over
                // overlapping windows. One unit is one action per block.
                miss=Math.max(miss,Math.max(need-smaller,difference-allowed)/(double)k);
            }
            if(!floor)below++;
            if(!stable)erratic++;
            if(floor&&stable){fits++;best=Math.max(best,++tail);}else tail=0;
            loss+=miss;
        }
        checks=tape.length()-2*WIDTH+1;
        passed=fits;run=tail;longest=best;maxSpread=largest;minimum=low;
        deficient=below;wide=erratic;shortfall=loss/checks;
    }
    String describe(){
        return String.format(Locale.ROOT,
                "%s逐次检查 · 符合 %d/%d · 最近连续 %d 次 · 最长连续 %d 次\n最低分段胜率 %.2f%% · 最大段差 %.2f 个百分点\n可用分段逐次重算，时点重叠，不计独立样本",
                limited?"最近 "+CAP+" 次内":"",passed,checks,run,longest,minimum/100.,maxSpread/100.);
    }
}
