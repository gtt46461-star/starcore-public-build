package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.AppConfig;
import static com.ethk3.novaonepro.strategyv2.StablePoolR24.Entry;
import static com.ethk3.novaonepro.strategyv2.StateMatchR24.*;

/**
 * Only compare replacements which already beat the incumbent on the
 * complete common tape. A match cannot grant eligibility. A hold always
 * remains on the calendar, with zero payoff for that formula.
 */
final class MatchedReturnR24 {
    static final String KEY="matchedReturnR24";
    final int periods,groups,acts,hits;
    final double lower,upper;
    final String decision;
    final boolean positive,veto;
    private static int unit(char symbol){
        switch(symbol){
            case 'H':return (int)StrictMath.round(10*AppConfig.WIN_NET_PROFIT);
            case 'L':return -(int)StrictMath.round(10*AppConfig.MISS_LOSS);
            case '_':return 0;
            default:throw new IllegalStateException("R24_MATCHED_RETURN_SYMBOL");
        }
    }
    MatchedReturnR24(StateMatchR24 map,Entry contender,Entry anchor,int length){
        if(map.through!=contender.through||anchor.through!=contender.through||
                length>anchor.tape.length()||length>contender.tape.length()||length%BLOCK!=0||length<MIN)
            throw new IllegalStateException("R24_MATCHED_RETURN_ALIGNMENT");
        int blocks=0,n=0,a=0,h=0,total=0;
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        int[] moves=new int[length/BLOCK],rows=new int[moves.length];
        for(int age=1;age<=length;age++){
            if(!map.applies(age))continue;
            char action=contender.tape.charAt(contender.tape.length()-age);
            char prior=anchor.tape.charAt(anchor.tape.length()-age);
            int k=(age-1)/BLOCK;
            if(rows[k]++==0)blocks++;
            n++;if(action!='_')a++;if(action=='H')h++;
            int delta=unit(action)-unit(prior);
            total+=delta;moves[k]+=delta;
        }
        // Do not let a single matching 24-issue episode decide the
        // comparison. These envelopes are deletion diagnostics, not
        // independent confidence intervals on overlapping windows.
        if(blocks>=2)for(int i=0;i<rows.length;i++)if(rows[i]>0){
            double value=(total-moves[i])/(10.*(n-rows[i]));
            min=Math.min(min,value);max=Math.max(max,value);
        }
        periods=n;groups=blocks;acts=a;hits=h;lower=min;upper=max;
        boolean signal=map.score>0.;
        boolean enough=signal&&n>=4*BLOCK&&blocks>=4&&a>=ScoreCalendarR24.MIN&&a*100>=15*n;
        veto=enough&&(100*h<WinEnvelopeR24.MIN*a||upper<0.);
        positive=enough&&!veto&&lower>0.;
        decision=!signal?"NO_ASSIGNMENT_EDGE":!enough?"TOO_FEW_MATCHES":
                veto?"WEAK_IN_CURRENT_PATTERN":positive?"SUPPORTED_IN_CURRENT_PATTERN":"INCONCLUSIVE";
    }
    Map<String,Object> describe(){
        var m=new LinkedHashMap<String,Object>();
        m.put("periods",periods);m.put("groups",groups);m.put("actions",acts);m.put("hits",hits);
        m.put("withoutOneLow",Double.isFinite(lower)?lower:null);
        m.put("withoutOneHigh",Double.isFinite(upper)?upper:null);
        m.put("finding",decision);return m;
    }
}
