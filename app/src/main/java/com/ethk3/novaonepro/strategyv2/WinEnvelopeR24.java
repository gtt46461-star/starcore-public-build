package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Adjacent non-overlapping windows of verified actions of ONE experiment.
 * Holds have no outcome and never fill either block. Compare integer
 * numerators before rounding. This is a descriptive operating requirement,
 * not a confidence bound or a substitute for the sequential comparison.
 */
public final class WinEnvelopeR24 {
    public static final int MIN=35;
    static final int WIDTH=125,CAP=2000;
    private final char[] history=new char[CAP];
    private int end,size;
    public void add(boolean success){
        history[end]=success?'H':'L';end=(end+1)%CAP;if(size<CAP)size++;
    }
    String tape(){
        return size<CAP?new String(history,0,size):new String(history,end,CAP-end)+new String(history,0,end);
    }
    void restore(String s,long acts,long hits){
        if(acts<0||hits<0||hits>acts||s==null||s.length()!=Math.min(CAP,acts))
            throw new IllegalArgumentException("R24_ACTION_HISTORY_SIZE");
        end=size=0;int h=0;
        for(int i=0;i<s.length();i++){
            char v=s.charAt(i);
            if(v!='L'&&v!='H')throw new IllegalArgumentException("R24_ACTION_HISTORY_SYMBOL");
            add(v=='H');if(v=='H')h++;
        }
        if(h>hits||s.length()-h>acts-hits)throw new IllegalArgumentException("R24_ACTION_HISTORY_TOTAL");
    }
    private int count(int skip,int length){
        int result=0;
        for(int i=skip+1;i<=skip+length;i++)if(history[(end+CAP-i)%CAP]=='H')result++;
        return result;
    }
    static int tier(long hits,long count){
        if(hits<0||hits>count||count<1)return -1;
        for(int threshold:new int[]{50,40,MIN}){
            long whole=(count/100)*threshold,rest=((count%100)*threshold+99)/100;
            if(hits>=whole+rest)return threshold;
        }
        return 0;
    }
    static int spread(int a,int b,int width){
        int diff=Math.abs(a-b);
        for(int band=1;band<=3;band++)if(100L*diff<(long)band*width)return band;
        return 0;
    }
    static final class Evidence {
        final Map<String,Object> facts=new LinkedHashMap<>();
        String reason;
        boolean passed(){return "WITHIN_BAND".equals(reason);}
    }
    Evidence review(long acts,long hits){
        if(size!=Math.min(CAP,acts)||hits<0||hits>acts)throw new IllegalArgumentException("R24_ACTION_HISTORY");
        int base=tier(hits,acts),minimum=base,widest=1;
        var out=new Evidence();var m=out.facts;
        m.put("acts",acts);m.put("hits",hits);m.put("totalTier",base);m.put("floorPercent",MIN);
        m.put("exclusiveSpreadPoints",3);m.put("smallestPair",WIDTH);
        var rows=new ArrayList<Object>();
        for(int k=WIDTH;2*k<=size;k*=2){
            int a=count(k,k),b=count(0,k),band=spread(a,b,k);
            int level=tier(Math.min(a,b),k);
            minimum=Math.min(minimum,level);
            widest=Math.max(widest,band==0?4:band);
            var v=new LinkedHashMap<String,Object>();
            v.put("perBlock",k);v.put("priorHits",a);v.put("latestHits",b);
            v.put("points",100.*(b-a)/k);v.put("strictBand",band);v.put("lowerTier",level);
            rows.add(v);
        }
        out.reason=rows.isEmpty()?"NEED_250_VERIFIED_ACTS":base<MIN?"OVERALL_BELOW_35":
                minimum<MIN?"WINDOW_BELOW_35":widest>3?"SPREAD_AT_LEAST_3":"WITHIN_BAND";
        m.put("pairs",rows);m.put("sustainedTier",out.passed()?minimum:0);
        m.put("state",out.reason);return out;
    }
    /** Same integer tests as the operating envelope, scoped to the supplied
     * series. This text is not a certificate and carries no action authority. */
    public String progress(long acts,long hits){
        var result=review(acts,hits);
        if(size<2*WIDTH)return "分窗样本 "+acts+" / "+(2*WIDTH)+"，还需 "+(2*WIDTH-acts)+" 次有效出号";
        String reason;
        switch(result.reason){
            case "OVERALL_BELOW_35":reason="总体不足 35%";break;
            case "WINDOW_BELOW_35":reason="有一段不足 35%";break;
            case "SPREAD_AT_LEAST_3":reason="波动达到或超过 3 个百分点";break;
            case "WITHIN_BAND":reason="各段达到 "+result.facts.get("sustainedTier")+"% 档，波动小于 3 个百分点";break;
            default:throw new IllegalStateException("R24_ACTION_BAND_LABEL");
        }
        int prior=count(WIDTH,WIDTH),recent=count(0,WIDTH);
        var path=new RollingBandR24(tape(),acts,hits);
        return reason+String.format(Locale.ROOT,"\n相邻两段各 %d 次    %.2f%% → %.2f%%    %+.2f 个百分点",
                WIDTH,100.*prior/WIDTH,100.*recent/WIDTH,100.*(recent-prior)/WIDTH)+"\n"+path.describe();
    }
    /** Read-only chart text, subject to that chart's evidence limit. */
    public String description(){
        if(size<2*WIDTH)return "已核出号 "+size+" 次，比较相邻两段至少需 250 次";
        var b=new StringBuilder("按当前记录中已核出号比较，未出号和待结不计入分母");
        for(int k=WIDTH;2*k<=size;k*=2){
            int early=count(k,k),late=count(0,k),band=spread(early,late,k);
            b.append(String.format(Locale.ROOT,"\n每段 %d 次　%d/%d → %d/%d　%+.2f 个百分点",
                    k,early,k,late,k,100.*(late-early)/k));
            b.append(tier(Math.min(early,late),k)<MIN?"　有一段低于 35%":band==0?"　波动达到或超过 3 点":"　波动小于 "+band+" 点");
        }
        return b.toString();
    }
}
