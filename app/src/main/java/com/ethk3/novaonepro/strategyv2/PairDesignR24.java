package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionStudyR24.mask;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** Experimental design for the NEXT question. The observations are
 * previous frozen triples, not labels or utility. Four models need four
 * different kinds of contrasts. A large disagreement count alone is a
 * poor design for a model that learns a joint term. */
final class PairDesignR24 {
    static final String KEY="pairedDesignR24",ABI="R24_TRIPLE_INFORMATION_1";
    static final int WIDTH=8;
    final int[] early=new int[WIDTH],late=new int[WIDTH];

    static PairDesignR24 read(EvalContextR27 c,Trace a,Trace b){
        var plan=new PairDesignR24();
        int first=c.split.selectFrom,middle=first+c.split.selectSize()/2;
        int last=-2,l=0,r=0;
        for(int t=first;t<c.split.selectTo;t++){
            if(a.skipped[t]||b.skipped[t])continue;
            int x=mask(a,t),y=mask(b,t);check(Integer.bitCount(x)==3&&Integer.bitCount(y)==3);
            int[] q=t<middle?plan.early:plan.late;
            q[Integer.bitCount(x&y)]++;
            if(t!=middle&&t==last+1&&c.data.consecutive(t,1)){
                q[4]+=Integer.bitCount(x^y);
                q[5]+=Integer.bitCount(l^r);
                q[6]+=Integer.bitCount(x&l)+Integer.bitCount(y&r)-Integer.bitCount(x&r)-Integer.bitCount(y&l);
                q[7]++;
            }
            l=x;r=y;last=t;
        }
        return plan;
    }
    static int size(int[] s){return s[0]+s[1]+s[2]+s[3];}
    int available(){return size(early)+size(late);}
    int changed(){return available()-early[3]-late[3];}

    /** Each issue contributes Cov(A,B,AB) over its ten slots. For overlap
     * k, the diagonals scaled by 100 are 21,21,k(10-k); the off-diagonals
     * are 10k-9,7k,7k. Factor the determinant along A-B, A+B, AB.
     * All counts fit a long under the ten-thousand-row bound. */
    static long joint(int[] s){
        long n=size(s),sum=s[1]+2L*s[2]+3L*s[3],square=s[1]+4L*s[2]+9L*s[3];
        return (30*n-10*sum)*((12*n+10*sum)*(10*sum-square)-98*sum*sum);
    }
    static long lag(int[] s){
        // Gram determinant of successive signed masks A-B. Distinguish
        // a genuine turn from a persistent contrast or a sign flip.
        return (long)s[4]*s[5]-(long)s[6]*s[6];
    }
    static double capacity(String role,int[] s){
        if(size(s)<ActionBasisR24.MIN)return 0;
        if(PARTITION.equals(role))return StrictMath.cbrt(joint(s));
        if(INNOVATION.equals(role))return StrictMath.sqrt(lag(s));
        // A temporal field needs both distinguishable simultaneous
        // assignments and movement between previous and current contrasts.
        if(RESPONSE.equals(role))return StrictMath.sqrt(StrictMath.cbrt(joint(s))*StrictMath.sqrt(lag(s)));
        // A joint assignment needs independent rank variation in both
        // halves and temporal movement, even if parent hits were identical.
        if(PAIRED.equals(role)){
            // The matched score test uses both exclusive ranks and a transported
            // parent contrast. Reject inputs without disagreement or lag variation.
            double exclusive=size(s)-s[3],path=StrictMath.sqrt(lag(s));
            return exclusive>0.&&path>0.?StrictMath.sqrt(exclusive*path):0.;
        }
        if(RELATION.equals(role)){
            // The two parent orders and a transported contrast must move.
            double ranks=StrictMath.cbrt(joint(s)),path=StrictMath.sqrt(lag(s));
            return ranks>0.&&path>0.?2.*ranks*path/(ranks+path):0.;
        }
        if(ASSIGN.equals(role))return Math.min(StrictMath.cbrt(joint(s)),StrictMath.sqrt(lag(s)));
        if(EXCHANGE.equals(role))return s[2];
        check(COVER.equals(role));return size(s)-s[3];
    }
    double score(String role){
        if(changed()==0)return 0.;
        return Math.min(capacity(role,early),capacity(role,late));
    }
    Map<String,Object> describe(String role){
        var m=new LinkedHashMap<String,Object>();
        m.put("abi",ABI);m.put("role",role);m.put("first",early);m.put("second",late);
        m.put("firstJoint",joint(early));m.put("secondJoint",joint(late));
        m.put("firstLag",lag(early));m.put("secondLag",lag(late));
        return m;
    }
    private static void interval(Object raw,int[] dst,int limit){
        if(raw instanceof int[]){
            int[] v=(int[])raw;
            check(v.length==WIDTH);System.arraycopy(v,0,dst,0,WIDTH);
        }else{
            check(raw instanceof List&&((List<?>)raw).size()==WIDTH);
            for(int k=0;k<WIDTH;k++)dst[k]=Math.toIntExact(number(((List<?>)raw).get(k)));
        }
        for(int k=0;k<WIDTH;k++)check(dst[k]>=-6L*limit&&dst[k]<=6L*limit&&(k==6||dst[k]>=0));
        int n=size(dst);
        int power=6*dst[0]+4*dst[1]+2*dst[2];
        check(n<=limit&&dst[7]<n&&dst[4]<=Math.min(power,6*dst[7])
                &&dst[5]<=Math.min(power,6*dst[7])&&(dst[4]&1)==0&&(dst[5]&1)==0
                &&joint(dst)>=0&&lag(dst)>=0);
    }
    static PairDesignR24 validate(Map<?,?> selected,String role,int width){
        check(width>=1&&width<=10000);
        var m=ResearchSignalR24.object(selected.get(KEY));
        check(ABI.equals(m.get("abi"))&&role.equals(m.get("role")));
        var result=new PairDesignR24();
        interval(m.get("first"),result.early,width/2);
        interval(m.get("second"),result.late,width-width/2);
        check(number(m.get("firstJoint"))==joint(result.early)&&number(m.get("secondJoint"))==joint(result.late)
                &&number(m.get("firstLag"))==lag(result.early)&&number(m.get("secondLag"))==lag(result.late));
        check(result.score(role)>0&&number(selected.get("disagreements"))==result.changed()
                &&number(selected.get("overlap"))==result.available());
        return result;
    }
}
