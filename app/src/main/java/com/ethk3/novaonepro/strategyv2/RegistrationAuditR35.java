package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PromotionLedgerR35.*;

/** Fixed opportunity periods and the entire contiguous, paid prefix. No
 * slicing by actions, no new endpoint on re-open, no imputed abstentions.
 * The original R27 e-process is the sole sequential qualification test. */
final class RegistrationAuditR35 {
    static final String KEY="registrationAuditR35", STABLE="STABLE",
            SHORT="WAIT_COMPLETE_CALENDAR", LOST="PERIOD_DETERIORATION",
            RATE="COVERAGE_BELOW_15", GAP="MISSING_REGISTRATION";
    static final String LIMIT="PREDICTABLE_ACT_HOEFFDING_DYADIC_ONE_SIDED_R35_1";
    private static final int[] TARGETS={34,35,37,40};
    final String receipt;
    final long first,index;
    final Cell[] cells=new Cell[PARTS+1];

    RegistrationAuditR35(String receipt,long first,long index){
        need(ResearchDutyR24.hex(receipt)&&first>0&&index>0);
        this.receipt=receipt;this.first=first;this.index=index;
        for(int i=0;i<cells.length;i++)cells[i]=new Cell();
    }
    private static void need(boolean ok){if(!ok)throw new IllegalArgumentException("R35_BAD_REGISTRATION_PERIOD");}
    private static boolean meets(long k,long n,int percentage){
        return n>0&&k>=0&&k<=n&&k>=(n/100)*percentage+((n%100)*percentage+99)/100;
    }

    /** Simultaneous lower confidence sequence for the average conditional hit
     * probability of predictable ACTs. Hoeffding's exponential supermartingale
     * has log penalty lambda^2 n / 8. Ville at the fixed lambda for each
     * dyadic epoch costs 1/(j(j+1)); these weights sum to one. Split a single
     * trial allocation across the prefix and four periods. All thresholds
     * read the same bound. No iid claim, restart or new alpha for a tier. */
    static double lower(long hits,long acts,long index){
        if(acts==0&&hits==0)return Double.NaN;
        need(acts>0&&hits>=0&&hits<=acts&&index>0);
        int j=64-Long.numberOfLeadingZeros(acts);
        double budget=SequentialQualificationR27.alpha(index)/(PARTS+1)/(j*(j+1.0));
        double log=Math.log(1.0/budget);
        double lambda=Math.sqrt(8.0*log/Math.scalb(1.0,j));
        return Math.max(0,hits/(double)acts-log/(lambda*acts)-lambda/8);
    }
    static Map<String,Object> thresholds(long hits,long acts,double bound){
        Map<String,Object> out=new LinkedHashMap<>();
        boolean valid=acts>0&&hits>=0&&hits<=acts;
        for(int target:TARGETS){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("pointMet",valid?meets(hits,acts,target):null);
            row.put("lowerMet",valid&&Double.isFinite(bound)?bound>=target/100.0:null);
            out.put(""+target,row);
        }
        return out;
    }
    static final class Cell {
        long due,acts,hits;
        // For each of the two original controls retain ACT, HIT, common ACT,
        // child-only HIT and control-only HIT on those common actions.
        final long[] pairs=new long[10];
        void add(int act,int hit,int a0,int h0,int a1,int h1){
            need(valid(act,hit)&&valid(a0,h0)&&valid(a1,h1));
            due++;acts+=act;hits+=hit;
            pair(0,act,hit,a0,h0);pair(5,act,hit,a1,h1);
        }
        private static boolean valid(int act,int hit){return act>=0&&act<=1&&hit>=0&&hit<=act;}
        private void pair(int j,int act,int hit,int other,int win){
            pairs[j]+=other;pairs[j+1]+=win;
            if(act==1&&other==1){
                pairs[j+2]++;
                if(hit>win)pairs[j+3]++;
                if(win>hit)pairs[j+4]++;
            }
        }
        List<Object> save(){
            var counts=new ArrayList<Long>(pairs.length);
            for(long value:pairs)counts.add(value);
            return Arrays.asList(due,acts,hits,counts);
        }
        void restore(List<?> raw){
            need(raw.size()==4);
            due=number(raw,0);acts=number(raw,1);hits=number(raw,2);
            need(0<=hits&&hits<=acts&&acts<=due);
            var list=(List<?>)raw.get(3);need(list.size()==10);
            for(int i=0;i<10;i++){pairs[i]=number(list,i);need(pairs[i]>=0);}
            for(int j:new int[]{0,5})need(pairs[j+1]<=pairs[j]&&pairs[j]<=due
                    &&pairs[j+2]<=Math.min(acts,pairs[j])&&acts-pairs[j+2]<=due-pairs[j]
                    &&pairs[j+3]<=hits&&pairs[j+4]<=pairs[j+1]
                    &&pairs[j+3]<=pairs[j+2]-pairs[j+4]);
        }
        private double delta(int j){return due==0?Double.NaN:
                ((hits-pairs[j+1])-.30*(acts-pairs[j]))/due;}
        private Object pairReport(int j){
            var m=new LinkedHashMap<String,Object>();
            m.put("controlActs",pairs[j]);m.put("controlHits",pairs[j+1]);m.put("jointActs",pairs[j+2]);
            m.put("childOnlyActs",acts-pairs[j+2]);m.put("controlOnlyActs",pairs[j]-pairs[j+2]);
            m.put("rescued",pairs[j+3]);m.put("lost",pairs[j+4]);
            m.put("deltaPerOpportunity",PairedFoldR24.finite(delta(j)));
            return m;
        }
        boolean deteriorated(){
            return !meets(hits,acts,26)||delta(0)<=0||delta(5)<=0;
        }
        Map<String,Object> report(long index){
            var m=new LinkedHashMap<String,Object>();
            m.put("opportunities",due);m.put("acts",acts);m.put("hits",hits);
            m.put("coverage",due==0?null:acts/(double)due);
            m.put("coverageBand",due==0?"PENDING":meets(acts,due,30)?"TARGET":
                    meets(acts,due,15)?"MINIMUM_ONLY":"BELOW_MINIMUM");
            m.put("hitRate",acts==0?null:hits/(double)acts);
            double bound=lower(hits,acts,index);
            m.put("lower",PairedFoldR24.finite(bound));m.put("thresholds",thresholds(hits,acts,bound));
            m.put("I00",pairReport(0));m.put("SHUFFLED",pairReport(5));
            return m;
        }
    }
    void add(long ordinal,int act,int hit,int a0,int h0,int a1,int h1){
        long offset=cells[PARTS].due;
        need(ordinal==first+offset);
        if(offset<PARTS*PERIOD)cells[(int)(offset/PERIOD)].add(act,hit,a0,h0,a1,h1);
        cells[PARTS].add(act,hit,a0,h0,a1,h1);
    }
    Object save(){
        var list=new ArrayList<Object>();
        list.add(PLAN);list.add(receipt);list.add(first);list.add(index);
        for(Cell c:cells)list.add(c.save());
        return list;
    }
    private static long number(List<?> list,int i){return ((Number)list.get(i)).longValue();}
    void restore(List<?> list,SequentialQualificationR27.State paid){
        need(list.size()==4+cells.length&&PLAN.equals(list.get(0))&&receipt.equals(list.get(1))
                &&number(list,2)==first&&number(list,3)==index&&index==paid.globalIndex);
        long acts=0,hits=0;
        long[] pairs=new long[10];
        for(int i=0;i<cells.length;i++){
            var c=cells[i];c.restore((List<?>)list.get(4+i));
            if(i<PARTS){
                need(c.due==Math.min(PERIOD,Math.max(0,paid.n-i*PERIOD)));
                acts+=c.acts;hits+=c.hits;
                for(int j=0;j<10;j++)pairs[j]+=c.pairs[j];
            }else{
                need(c.due==paid.n&&c.acts==paid.acts&&c.hits==paid.hits&&acts<=c.acts&&hits<=c.hits);
                if(c.due<=PARTS*PERIOD)need(acts==c.acts&&hits==c.hits&&Arrays.equals(pairs,c.pairs));
                else for(int j=0;j<10;j++)need(pairs[j]<=c.pairs[j]);
            }
        }
    }
    String state(){
        var total=cells[PARTS];
        if(total.due<PARTS*PERIOD)return SHORT;
        for(Cell c:cells)if(!meets(c.acts,c.due,15))return RATE;
        for(Cell c:cells)if(c.deteriorated())return LOST;
        return STABLE;
    }
    Map<String,Object> report(boolean otherGates){
        var total=cells[PARTS];
        var m=total.report(index);
        m.put("state",state());m.put("registration",receipt);m.put("protocol",PLAN);
        m.put("globalIndex",index);m.put("prefixThrough",first+total.due-1);
        m.put("method",LIMIT);m.put("alphaPerSeries",SequentialQualificationR27.alpha(index)/(PARTS+1));
        var periods=new ArrayList<Object>();
        boolean point35=true;
        for(int i=0;i<PARTS;i++){
            var c=cells[i];
            var p=c.report(index);
            p.put("from",first+i*PERIOD);p.put("through",first+(i+1)*PERIOD-1);
            p.put("complete",c.due==PERIOD);
            periods.add(p);point35&=c.due==PERIOD&&meets(c.hits,c.acts,35);
        }
        m.put("periods",periods);
        m.put("allFourAt35",point35);
        m.put("passes35Conditions",otherGates&&STABLE.equals(state())&&point35&&lower(total.hits,total.acts,index)>=.35);
        m.put("scope","PAID_SHADOW_ONLY_NEVER_FORMAL");
        return m;
    }
}
