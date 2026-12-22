package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Repair an existing score clock on subsets of its symmetric difference.
 * The outcomes for either decision (no action, or the frozen triple) are
 * observable here, including the issues on which the parent waited.
 *
 * First half: learn separate local x history interaction fields among
 * original waits and original issues. Later half: test each proposed
 * change with probabilities frozen in the first half. A total rate
 * measured on the union cannot pay for either change. None of these
 * observations belong to the following three TRAIN checks or SELECT.
 */
final class MaskRepairR24 {
    static final String KEY="localDecisionRepairR24";
    static final int MIN=24,QUESTIONS=2*RuleCouplingR24.DIM+8;
    static final long WORK=6144L,BYTES=192L<<10;
    private MaskRepairR24(){}

    // Rows in each leaf are ordered by the original mask then time.
    // Opening a held opportunity must clear the development hurdle.
    // Closing can only pay by removing negative reference utility.
    static double evidence(int n,int h,int later,int wins,boolean issued){
        check(h>=0&&h<=n&&wins>=0&&wins<=later);
        if(n<MIN||later<MIN)return 0.;
        double baseline=issued?StatsR27.BASE:.35;
        double forecast=(h+.5)/(n+1.);
        if(issued?forecast>=baseline:forecast<=baseline)return 0.;
        double[] interval=StatsR27.wilson(wins,later,StatsR27.Z95_ONE_SIDED);
        if(issued?interval[1]>=baseline:interval[0]<=baseline)return 0.;
        return wins*StrictMath.log(forecast/baseline)
                +(later-wins)*StrictMath.log((1.-forecast)/(1.-baseline));
    }
    private static int instruction(int[] v,double price){
        boolean add=evidence(v[0],v[1],v[2],v[3],false)>price;
        boolean drop=evidence(v[4],v[5],v[6],v[7],true)>price;
        // If the two directions conflict inside one cell, neither
        // constant action represents that cell. Keep the original.
        return add==drop?ORIGINAL:add?TAKE:WAIT;
    }
    private static int[] compose(int[] ops,int[] actions,int depth,int cell){
        if(depth==ops.length)return new int[]{actions[cell]};
        int[] yes=compose(ops,actions,depth+1,cell*2+1);
        int[] no=compose(ops,actions,depth+1,cell*2);
        if(Arrays.equals(yes,no))return yes;
        int[] out=new int[1+yes.length+no.length];out[0]=ops[depth];
        System.arraycopy(yes,0,out,1,yes.length);System.arraycopy(no,0,out,1+yes.length,no.length);
        return out;
    }
    private static int cell(Example row,int[] ops){
        int address=0;
        for(int k:ops){
            if(!supported(k,row.inputs))return -1;
            address=2*address+(test(k,row.inputs)?1:0);
        }
        return address;
    }
    private static int[] directions(List<Example> rows,int half,int avoid,List<Object> ledger){
        var axes=new LinkedHashSet<Integer>();
        for(int i=0;i<2;i++){
            var part=new ArrayList<Example>();
            for(int j=0;j<half;j++)if(rows.get(j).act==(i==1))part.add(rows.get(j));
            int k=RuleCouplingR24.nominate(part,ledger,i);
            if(k!=0&&k!=avoid)axes.add(k);
        }
        int j=0;int[] ops=new int[axes.size()];
        for(int op:axes)ops[j++]=op;
        return ops;
    }

    static RuleProgramR24 learn(List<Example> rows,int avoid,Map<String,Object> plan){
        var ledger=new LinkedHashMap<String,Object>();
        plan.put(KEY,ledger);
        ledger.put("formal",false);ledger.put("available",rows.size());
        int half=rows.size()/2;
        ledger.put("split",half);ledger.put("forbidden",avoid);
        if(half<MIN*2){ledger.put("state","NO_SUPPORT");return null;}
        plan.put("comparisons",Math.addExact(ResearchSignalR24.number(plan.get("comparisons")),QUESTIONS));
        var projections=new ArrayList<Object>();
        int[] ops=directions(rows,half,avoid,projections);
        ledger.put("projections",projections);
        if(ops.length==0){ledger.put("state","NO_DIRECTION");return null;}
        int[][] counts=new int[1<<ops.length][8];
        ledger.put("axes",ops);ledger.put("cells",Arrays.asList(counts));
        int unknown=0;
        for(int i=0;i<rows.size();i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            var r=rows.get(i);int k=cell(r,ops);
            if(k<0){unknown++;continue;}
            int offset=(r.act?4:0)+(i>=half?2:0);
            counts[k][offset]++;counts[k][offset+1]+=r.hit;
        }
        ledger.put("unknown",unknown);
        return decide(ledger,ops,counts,rows.size(),CalendarSplitR24.request(plan));
    }
    private static RuleProgramR24 decide(Map<String,Object> ledger,int[] ops,int[][] rows,int total,int scope){
        int[] actions=new int[rows.length];
        double price=StrictMath.log(2.*rows.length);
        int open=0,close=0,kept=0,early=0,late=0;
        for(int k=0;k<rows.length;k++){
            int[] r=rows[k];
            int change=instruction(r,price);
            if(scope!=0&&(change==TAKE&&(scope&CalendarSplitR24.ADD)==0||
                    change==WAIT&&(scope&CalendarSplitR24.DROP)==0))change=ORIGINAL;
            actions[k]=change;
            early+=r[0]+r[4];late+=r[2]+r[6];
            if(change==ORIGINAL)kept+=r[2]+r[6];
            if(change==TAKE)open+=r[2];
            if(change==WAIT)close+=r[6];
        }
        check(early<=total/2&&late<=total-total/2);
        ledger.put("instructions",actions);ledger.put("opened",open);
        ledger.put("closed",close);ledger.put("retained",kept);
        if(open+close==0||kept<MIN||2*early<total/2||2*late<total-total/2){
            ledger.put("state","NO_REPRODUCIBLE_CHANGE");return null;
        }
        var program=new RuleProgramR24(compose(ops,actions,0,0));
        check(program.anchored()&&program.usesTriples());
        ledger.put("state","LOCAL_CHANGE");ledger.put("program",program.code());
        return program;
    }

    // Measured on two different sets of observable outcomes, never
    // trading deterioration on one set for an improvement on the other.
    static List<Object> changes(ReplayDatasetR27 data,ReplayEvaluatorR27.Trace base,
                                ReplayEvaluatorR27.Trace next,int from,int stop){
        int added=0,extra=0,removed=0,avoided=0;
        for(int i=from;i<stop;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(!RankRepairR24.known(data,i,stop)||base.skipped[i]||next.skipped[i])continue;
            check(base.hit[i]==next.hit[i]);
            if(!base.act[i]&&next.act[i]){added++;extra+=next.hit[i];}
            if(base.act[i]&&!next.act[i]){removed++;avoided+=base.hit[i];}
        }
        return changeRow(added,extra,removed,avoided);
    }
    static List<Object> changeRow(int added,int extra,int removed,int avoided){
        check(added>=extra&&extra>=0&&removed>=avoided&&avoided>=0);
        boolean pass=added+removed>0&&100L*extra>=35L*added&&
                (removed==0||100L*avoided<30L*removed);
        return Arrays.asList(added,extra,removed,avoided,pass);
    }
    static String detail(Object raw,boolean passed){
        var fields=list(raw,5);
        int[] v=new int[4];
        for(int i=0;i<4;i++){
            v[i]=Math.toIntExact(ResearchSignalR24.number(fields.get(i)));
            check(v[i]>=0&&v[i]<=10000);
        }
        same(fields,changeRow(v[0],v[1],v[2],v[3]));
        if(passed)check(Boolean.TRUE.equals(fields.get(4)));
        String opening=v[0]==0?"无新增":"新增命中 "+v[1]+"/"+v[0];
        String closing=v[2]==0?"无放弃":"放弃中原可命中 "+v[3]+"/"+v[2];
        return opening+" · "+closing;
    }

    // Reopen even negative receipts. A modified direction, changed
    // subgroup or forged number of openings cannot be rendered as gain.
    static String describe(Map<String,Object> plan){
        var m=row(plan.get(KEY));
        String state=String.valueOf(m.get("state"));
        int total=count(m,"available",10000);
        check(Boolean.FALSE.equals(m.get("formal"))&&total==count(plan,"available",10000)
                &&count(m,"split",10000)==total/2);
        String prefix="\n原式局部调整 · ";
        if(total/2<MIN*2){
            check("NO_SUPPORT".equals(state)&&!m.containsKey("program")&&!m.containsKey("cells"));
            return prefix+"训练前段不足";
        }
        check(ResearchSignalR24.number(plan.get("comparisons"))>=QUESTIONS);
        int avoid=count(m,"forbidden",Integer.MAX_VALUE);
        var axes=new LinkedHashSet<Integer>();
        int j=0;
        for(Object r:list(m.get("projections"),2)){
            var projection=row(r);
            check(count(projection,"path",1)==j++&&count(projection,"tables",QUESTIONS)==RuleCouplingR24.DIM);
            int op=count(projection,"op",Integer.MAX_VALUE);
            if(op==0)continue;
            check(a(op)>=DrawAlgebraR24.RAW&&a(op)<ChoiceGeometryR24.BANDS
                    &&b(op)>=ChoiceGeometryR24.BANDS&&b(op)<ChoiceGeometryR24.END
                    &&op==compare(SAME_SIDE,a(op),b(op),8));
            if(op!=avoid)axes.add(op);
        }
        if(axes.isEmpty()){
            check("NO_DIRECTION".equals(state)&&!m.containsKey("program")&&!m.containsKey("cells"));
            return prefix+"未找到可比较的结构";
        }
        same(m.get("axes"),new ArrayList<>(axes));
        int[] ops=new int[axes.size()];int k=0;
        for(int op:axes)ops[k++]=op;
        int[][] counts=new int[1<<ops.length][8];int available=0;k=0;
        for(Object r:list(m.get("cells"),counts.length)){
            j=0;
            for(Object v:list(r,8)){
                int n=Math.toIntExact(ResearchSignalR24.number(v));
                check(n>=0&&n<=total);
                if((j&1)==0)available+=n;
                counts[k][j++]=n;
            }
            k++;
        }
        check(available+count(m,"unknown",total)==total);
        var calculated=new LinkedHashMap<String,Object>();
        var program=decide(calculated,ops,counts,total,CalendarSplitR24.request(plan));
        for(String field:calculated.keySet())same(m.get(field),calculated.get(field));
        if(program==null){
            check(!m.containsKey("program"));return prefix+"未通过分段复核，整树条件另验";
        }
        same(plan.get("code"),program.code());
        return prefix+"训练复核段新增 "+m.get("opened")+" 次，减少 "+m.get("closed")
                +" 次，沿用原判断 "+m.get("retained")+" 期";
    }
}
