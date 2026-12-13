package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** R04 original K3 replay. Aligned targets in ordinal order; 8-byte
 * ordinal + ten 4-byte cells (A10, B10, result4, actual ACT, usable).
 * No padding of small intersections, no expansion of paper stakes. */
public final class IntersectionRowsR24 {
    public static final String DATA="intersectionRowsR24",DIGEST="intersectionHashR24";
    private static final int WIDTH=48,MAX=3500,ACT=1<<24,VALID=1<<25;
    private static int at(int index,int p){return WIDTH*index+8+4*(p-1);}
    static void produce(Map<String,Object> f,EvalContextR27 c){
        int from=c.split.selectFrom,to=c.split.selectTo,n=to-from;
        if(n<1||n>MAX)throw new IllegalArgumentException("R04_INPUT_CAP");
        ByteBuffer all=ByteBuffer.allocate(n*WIDTH);
        for(int i=0;i<n;i++)all.putLong(WIDTH*i,c.data.ordinals[from+i]);
        for(int pos=1;pos<=10;pos++){
            PolicySpecR27 p=SetIntersectionPolicyR30.spec(pos,32,128,IdeaFamilyR27.meta("I14","RESEARCH",0,0,"FIXED_SET_RESEARCH"));
            ReplayEvaluatorR27.Trace tr=FusionStudyR30R1.trace(p,c);
            List<Object> support=new ArrayList<>();
            for(int t=from;t<to;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                Map<String,Object> s=SetIntersectionPolicyR30.support(c.cache,t,pos,32,128);
                if(t>=to-3)support.add(s);
                int a=((Number)s.get("sourceAMask")).intValue(),b=((Number)s.get("sourceBMask")).intValue();
                boolean observed=c.data.causal.label(t);
                int y=observed?c.data.draws[t][pos-1]:0;
                boolean valid=observed&&a!=0&&b!=0&&c.data.causal.consecutive(t,128);
                boolean take=!tr.skipped[t]&&tr.act[t];
                if(take){
                    int mask=0;for(int j=0;j<3;j++)mask|=1<<tr.k3[3*t+j];
                    if(!valid||mask!=a||mask!=b||tr.hit[t]!=hit(mask,y))throw new IllegalArgumentException("R04_ACT_NOT_COMMON");
                }
                all.putInt(at(t-from,pos),a|(b<<10)|(y<<20)|(take?ACT:0)|(valid?VALID:0));
            }
            Map<String,Object> row=aggregate(all,n,pos);
            row.put("lastSupport",support);row.put("policy",p.policyHash());points(f).add(row);
        }
        String encoded=Base64.getEncoder().encodeToString(all.array());
        f.put(DATA,encoded);f.put(DIGEST,digest(c.data.datasetHash,encoded));
        f.put("series",Arrays.asList("实际K3出手期数","未出手的可用期数"));
        f.put("completeSourceControl","SAME_TARGET_POSITION_K3; COMMON_MASK_IS_IDENTICAL; UNION_CARDINALITY_ONLY");
    }
    private static String digest(String dataset,String text){return StatsR27.sha256("R04|32|128|"+dataset+"|"+text);}
    private static int hit(int mask,int y){return y>0&&(mask&(1<<(y-1)))!=0?1:0;}
    private static Double rate(long x,long n){return n<=0?null:x/(double)n;}
    private static Map<String,Object> aggregate(ByteBuffer data,int n,int pos){
        int valid=0,both=0,common=0,wins=0,ha=0,hb=0,hu=0,width=0;
        long calendar=data.getLong(WIDTH*(n-1))-data.getLong(0)+1;
        for(int t=0;t<n;t++){
            int cell=data.getInt(at(t,pos));if((cell&VALID)==0)continue;
            int a=cell&1023,b=(cell>>>10)&1023,y=(cell>>>20)&15;
            valid++;ha+=hit(a,y);hb+=hit(b,y);hu+=hit(a|b,y);width+=Integer.bitCount(a|b);
            if(a==b)common++;
            if((cell&ACT)!=0){both++;wins+=hit(a,y);}
        }
        Map<String,Object> row=point("P"+pos,rate(both,valid),valid,"两路同位三数一致才可能出手。共同出手号码相同，仅研究筛期作用。");
        row.put("position",pos);row.put("shortWindow",32);row.put("longWindow",128);
        row.put("singleSetHits",ha);row.put("singleBHits",hb);row.put("intersectionActs",both);
        row.put("intersectionHits",wins);row.put("hitRate",rate(wins,both));row.put("abstentions",valid-both);
        row.put("missedSingleSetHits",ha-wins);row.put("missedSingleBHits",hb-wins);
        row.put("equalMasks",common);row.put("bothAvailable",valid);row.put("calendar",calendar);
        row.put("absentOrdinals",calendar-n);row.put("missingSourcesOrLabel",n-valid);
        row.put("stack",valid==0?null:Arrays.asList(both,valid-both));
        row.put("randomK3ExpectedHits",.3*both);
        row.put("jointDenominator",both);row.put("jointHitsABC",Arrays.asList(wins,wins,wins));
        row.put("unionDenominator",valid);row.put("unionHits",hu);row.put("unionWidthSum",width);
        row.put("expectedUnionHitsAtSameSize",width/10.0);row.put("calendarCoverage",rate(both,calendar));
        row.put("calendarHitsABC",Arrays.asList(ha,hb,wins));
        row.put("utilityABCPerCalendar",Arrays.asList(rate(10L*ha-3L*valid,10*calendar),
                rate(10L*hb-3L*valid,10*calendar),rate(10L*wins-3L*both,10*calendar)));
        row.put("calendarUnit","K3_HIT_MINUS_0_30_IF_ACT_ELSE_ZERO_NO_MONEY");
        return row;
    }

    public final int size;
    public final String owner;
    private final ByteBuffer data;
    public IntersectionRowsR24(Map<?,?> f,String hash,String owner){
        this.owner=owner;
        Object encoded=f.get(DATA);
        if(!(encoded instanceof String)||!digest(String.valueOf(f.get("datasetHash")),(String)encoded).equals(hash)
                ||!hash.equals(f.get(DIGEST))||((String)encoded).length()>MAX*WIDTH*4/3)throw new IllegalArgumentException("R04_DIGEST");
        data=ByteBuffer.wrap(Base64.getDecoder().decode((String)encoded)).asReadOnlyBuffer();
        size=data.limit()/WIDTH;
        if(size==0||size*WIDTH!=data.limit())throw new IllegalArgumentException("R04_PAGE_LENGTH");
        for(int t=0;t<size;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(t>0&&ordinal(t)<=ordinal(t-1))throw new IllegalArgumentException("R04_SEQUENCE");
            int results=0;
            for(int p=1;p<=10;p++){
                int cell=data.getInt(at(t,p)),a=cell&1023,b=(cell>>>10)&1023,y=(cell>>>20)&15;
                if((a!=0&&Integer.bitCount(a)!=3)||(b!=0&&Integer.bitCount(b)!=3)||(cell>>>26)!=0||y>10||
                        ((cell&VALID)!=0&&(a==0||b==0||y==0))||((cell&ACT)!=0&&((cell&VALID)==0||a!=b)))
                    throw new IllegalArgumentException("R04_MASK_CONTRACT");
                if(y>0)results|=1<<(y-1);
            }
            if(results!=0&&results!=1023)throw new IllegalArgumentException("R04_LABELS");
        }
    }
    void validate(Map<?,?> f,EvalContextR27 c){
        if(size!=c.split.selectSize()||!(f.get("points") instanceof List)||((List<?>)f.get("points")).size()!=10)
            throw new IllegalArgumentException("R04_OWNER");
        for(int t=0;t<size;t++){
            int key=c.split.selectFrom+t;
            if(ordinal(t)!=c.data.ordinals[key])throw new IllegalArgumentException("R04_ORDINAL");
            for(int p=1;p<=10;p++){
                int y=(data.getInt(at(t,p))>>>20)&15;
                if(y!=(c.data.causal.label(key)?c.data.draws[key][p-1]:0))throw new IllegalArgumentException("R04_REVEAL");
            }
        }
        for(int p=1;p<=10;p++){
            Object raw=((List<?>)f.get("points")).get(p-1);
            if(!(raw instanceof Map))throw new IllegalArgumentException("R04_POINT");
            for(Map.Entry<String,Object> v:summary(p).entrySet())
                if(!JsonR27.write(v.getValue()).equals(JsonR27.write(((Map<?,?>)raw).get(v.getKey()))))
                    throw new IllegalArgumentException("R04_REPLAY_DIFFERENCE");
        }
    }
    public long ordinal(int i){return data.getLong(WIDTH*i);}
    public Map<String,Object> summary(int pos){
        if(pos<1||pos>10)throw new IllegalArgumentException("R04_POSITION");return aggregate(data,size,pos);
    }
    private static String digits(int mask){
        StringBuilder b=new StringBuilder();for(int i=0;i<10;i++)if((mask&(1<<i))!=0){if(b.length()>0)b.append(' ');b.append(i+1);}
        return b.length()==0?"—":b.toString();
    }
    public List<String> page(int pos,int offset){
        if(pos<1||pos>10||offset<0||offset>=size)throw new IllegalArgumentException("R04_BOUNDS");
        List<String> out=new ArrayList<>();
        for(int i=offset;i<Math.min(size,offset+8);i++){
            int cell=data.getInt(at(i,pos)),a=cell&1023,b=(cell>>>10)&1023,y=(cell>>>20)&15;
            long o=ordinal(i);
            String state=(cell&VALID)==0?"不可用":(cell&ACT)==0?"未出手":hit(a,y)==1?"出手命中":"出手未中";
            out.add("序号 "+o+"  ·  第 "+pos+" 位  ·  开 "+(y==0?"—":y)+"  ·  "+state+
                    "\nA  "+digits(a)+"     B  "+digits(b)+"\n交集  "+digits(a&b)+"     并集  "+digits(a|b));
        }
        return out;
    }
}
