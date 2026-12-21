package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.AppConfig;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;

/**
 * An opportunity is paired on exactly the same set and the same issue.
 * An avoided miss is worth one loss, never one hit. In addition to the
 * app payoff we charge each extra decision the requested hit rate floor.
 * Both prices have to improve, including for a reduction in coverage.
 */
final class TimingCreditR24 {
    static final int PRICE=(int)Math.round(AppConfig.MISS_LOSS*10.);
    static final int PRIZE=(int)Math.round((AppConfig.WIN_NET_PROFIT+AppConfig.MISS_LOSS)*10.);
    static final class Counts {
        int paid,reference,hits,added,wrong,missed,saved;
        void compare(boolean base,boolean candidate,int hit){
            paid++;
            if(base){reference++;hits+=hit;}
            if(candidate==base)return;
            if(candidate){if(hit==1)added++;else wrong++;}
            else{if(hit==1)missed++;else saved++;}
        }
        int acts(){return reference+added+wrong-missed-saved;}
        int correct(){return hits+added-missed;}
        int changes(){return added+wrong+missed+saved;}
        int net(){return PRIZE*(added-missed)-PRICE*(acts()-reference);}
        int excess(){return 100*(added-missed)-WinEnvelopeR24.MIN*(acts()-reference);}
        List<Integer> values(){
            return Arrays.asList(paid,reference,hits,added,wrong,missed,saved,acts(),correct(),net(),excess());
        }
        void verify(){
            require(reference<=paid&&hits<=reference&&missed<=hits&&saved<=reference-hits
                    &&added+wrong<=paid-reference&&correct()>=0&&correct()<=acts()&&acts()<=paid);
        }
    }
    // One four-valued observation per actual disagreement. No duplicated
    // payoff for the overlapping horizons. Expired scores leave exactly.
    static final int[] WIDTH={8,32,128,512};
    static final int LIMIT=512;
    final byte[] ring=new byte[LIMIT];
    final int[] utility=new int[WIDTH.length],margin=new int[WIDTH.length];
    int start,count;
    double proper;
    void clear(){
        start=count=0;proper=0.;Arrays.fill(utility,0);Arrays.fill(margin,0);
    }
    private void add(int h,int code,int sign){
        int extra=(code>0?1:-1)*sign,gain=Math.abs(code)==2?extra:0;
        utility[h]+=PRIZE*gain-PRICE*extra;
        margin[h]+=100*gain-WinEnvelopeR24.MIN*extra;
    }
    void observe(boolean base,boolean candidate,int hit,double gain){
        require((hit==0||hit==1)&&Double.isFinite(gain));
        proper+=gain;
        if(base==candidate)return;
        int code=(candidate?1:-1)*(1+hit);
        for(int i=0;i<WIDTH.length;i++){
            if(count>=WIDTH[i])add(i,ring[(start+LIMIT-WIDTH[i])%LIMIT],-1);
            add(i,code,1);
        }
        ring[start]=(byte)code;start=(start+1)%LIMIT;count=Math.min(LIMIT,count+1);
    }
    double floor(){
        if(count<WIDTH[0]||proper<=0.)return 0.;
        double result=1.;
        for(int i=0;i<WIDTH.length;i++){
            int n=Math.min(count,WIDTH[i]);
            // Worst supported interval. A recently adverse sequence can
            // revoke a long-lived incumbent after eight disagreements.
            double u=Math.min(utility[i]/(double)PRIZE,margin[i]/100.)/n;
            if(u<=0.)return 0.;
            result=Math.min(result,u);
            if(n==count)break;
        }
        return result;
    }
}
