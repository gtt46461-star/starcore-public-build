package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;

/**
 * A third-order contingency tensor. Contrast each cell against its
 * opposite along three independent axes: score movement, instantaneous
 * assignment and longer horizon geometry. The alternating sum cancels
 * any collection of effects involving at most two axes. No fixed digit
 * set, hand-fitted cut or enumerated strategy is part of this projection.
 */
final class RuleTensorR24 {
    static final String KEY="thirdOrderStudyR24";
    private static final int[] SCORE=deviations();
    private static final int LOCAL=DrawAlgebraR24.RAW,BAND=ChoiceGeometryR24.BANDS;
    private static final int A=SCORE.length,B=BAND-LOCAL,C=ChoiceGeometryR24.END-BAND;
    static final int DIM=A*B*C,MIN=24;
    static final long WORK=6L*DIM+4096,BYTES=640L<<10;
    private final int[] count=new int[8*DIM],wins=new int[8*DIM],sign=new int[A+B+C];
    private final double[] tensor=new double[DIM];
    private final int[] moves=new int[B+C];
    private static int[] deviations(){
        var inputs=new ArrayList<Integer>();
        for(int i=0;i<DrawAlgebraR24.RAW;i++){
            int ref=i>=10&&i<=14||i>=18?18:15;
            if(i!=ref&&i!=8)inputs.add(compare(TEST,Math.min(i,ref),Math.max(i,ref),0));
        }
        int[] dst=new int[inputs.size()];for(int j=0;j<dst.length;j++)dst[j]=inputs.get(j);return dst;
    }
    private RuleTensorR24(){
        for(int i=0;i<B+C;i++)moves[i]=compare(TEST,8,LOCAL+i,0);
    }
    private void observe(Example row){
        for(int i=0;i<sign.length;i++){
            int op=i<A?SCORE[i]:moves[i-A];
            sign[i]=!supported(op,row.inputs)?-1:test(op,row.inputs)?1:0;
        }
        for(int i=0;i<A;i++)if(sign[i]>=0)
            for(int j=0;j<B;j++)if(sign[A+j]>=0){
                int p=8*(i*B+j)*C+sign[i]*4+sign[A+j]*2;
                for(int k=0;k<C;k++)if(sign[A+B+k]>=0){
                    int v=p+8*k+sign[A+B+k];count[v]++;wins[v]+=row.hit;
                }
            }
    }
    static double alternating(int[] n,int[] h,int start){
        double third=0,variance=0;
        for(int j=0;j<8;j++){
            int k=start+j;
            if(n[k]<MIN)return 0;
            third+=(Integer.bitCount(j)%2==0?1.:-1.)*h[k]/n[k];
            variance+=1./n[k];
        }
        return third/Math.sqrt(variance);
    }
    private int initialize(int total){
        int ready=0;
        for(int i=0;i<DIM;i++){
            int n=0,min=Integer.MAX_VALUE;
            for(int j=i*8;j<i*8+8;j++){n+=count[j];min=Math.min(min,count[j]);}
            if(n*2<total||min<MIN)continue;
            tensor[i]=alternating(count,wins,8*i);ready++;
        }
        return ready;
    }
    private static int largest(double[] values){
        int k=0;
        for(int i=1;i<values.length;i++)if(Math.abs(values[i])>Math.abs(values[k]))k=i;
        return k;
    }
    private static boolean normalize(double[] v){
        double size=0;for(double x:v)size+=x*x;
        if(!(size>1.e-20))return false;
        size=Math.sqrt(size);for(int i=0;i<v.length;i++)v[i]/=size;return true;
    }
    // One deterministic rank-one multilinear projection. The contraction
    // selects axes, never a rate, threshold or top historical return.
    private int project(){
        int idx=largest(tensor);
        if(Math.abs(tensor[idx])<1.e-12)return -1;
        double[] x=new double[A],y=new double[B],z=new double[C];
        y[(idx/C)%B]=1;z[idx%C]=1;
        for(int pass=0;pass<10;pass++){
            CooperativeContinuationR26.poll();
            Arrays.fill(x,0);
            for(int i=0;i<A;i++)for(int j=0;j<B;j++)for(int k=0;k<C;k++)
                x[i]+=tensor[(i*B+j)*C+k]*y[j]*z[k];
            if(!normalize(x))return -1;
            Arrays.fill(y,0);
            for(int i=0;i<A;i++)for(int j=0;j<B;j++)for(int k=0;k<C;k++)
                y[j]+=tensor[(i*B+j)*C+k]*x[i]*z[k];
            if(!normalize(y))return -1;
            Arrays.fill(z,0);
            for(int i=0;i<A;i++)for(int j=0;j<B;j++)for(int k=0;k<C;k++)
                z[k]+=tensor[(i*B+j)*C+k]*x[i]*y[j];
            if(!normalize(z))return -1;
        }
        int result=(largest(x)*B+largest(y))*C+largest(z);
        return Math.abs(tensor[result])>1.e-12?result:-1;
    }
    private static double entropy(int n,int h){
        return h==0||h==n?0:h*StrictMath.log(n/(double)h)+(n-h)*StrictMath.log(n/(double)(n-h));
    }
    // Compare a saturated binary response to the maximum-likelihood
    // model retaining every main and two-factor log-odds term. Its score
    // equations leave just one free contrast: n_i p_i=h_i+(-1)^|i| u.
    // The third log-odds coefficient is monotone in u. Matching all the
    // lower-order margins exactly prevents a main effect from earning
    // credit as an interaction.
    static double remaining(int[] n,int[] h){
        double lo=-Double.MAX_VALUE,hi=Double.MAX_VALUE;
        for(int i=0;i<8;i++){
            check(n[i]>=MIN&&h[i]>=0&&h[i]<=n[i]);
            boolean plus=(Integer.bitCount(i)&1)==0;
            lo=Math.max(lo,plus?-h[i]:h[i]-n[i]);hi=Math.min(hi,plus?n[i]-h[i]:h[i]);
        }
        if(!(lo<hi))return 0;
        for(int step=0;step<72;step++){
            double mid=(lo+hi)*.5,value=0;
            if(mid==lo||mid==hi)break;
            for(int i=0;i<8;i++){
                double sign=(Integer.bitCount(i)&1)==0?1:-1;
                double x=h[i]+mid*sign,other=n[i]-h[i]-mid*sign;
                value+=sign*(StrictMath.log(x)-StrictMath.log(other));
            }
            if(value>0)hi=mid;else lo=mid;
        }
        double u=(lo+hi)*.5,gain=0;
        for(int i=0;i<8;i++){
            double diff=(Integer.bitCount(i)&1)==0?u:-u;
            if(h[i]!=0)gain+=h[i]*StrictMath.log(h[i]/(h[i]+diff));
            if(h[i]<n[i])gain+=(n[i]-h[i])*StrictMath.log((n[i]-h[i])/(n[i]-h[i]-diff));
        }
        check(Double.isFinite(gain));
        return Math.max(0,gain);
    }
    private static int[] graph(int[] ops,int[] n,int[] h,int depth,int cell){
        if(depth==3){
            boolean take=StatsR27.wilson(h[cell],n[cell],StatsR27.Z95_ONE_SIDED)[0]>StatsR27.BASE;
            return new int[]{take?TAKE:WAIT};
        }
        var high=graph(ops,n,h,depth+1,cell*2+1);
        var low=graph(ops,n,h,depth+1,cell*2);
        if(Arrays.equals(high,low))return high;
        int[] out=new int[1+high.length+low.length];out[0]=ops[depth];
        System.arraycopy(high,0,out,1,high.length);System.arraycopy(low,0,out,1+high.length,low.length);return out;
    }
    static String describe(Map<String,Object> plan){
        var m=InductionReadbackR24.row(plan.get(KEY));
        check(Boolean.FALSE.equals(m.get("formal")));
        InductionReadbackR24.same(m.get("dimensions"),Arrays.asList(A,B,C));
        int available=InductionReadbackR24.count(m,"available",10000);
        check(available==InductionReadbackR24.count(plan,"available",10000));
        String prefix="\n三方联动 · 排序变化 × 当期置换 × 跨期结构";
        String state=String.valueOf(m.get("state"));
        int supported=0;
        long queries=ResearchSignalR24.number(plan.get("comparisons"));
        if(plan.containsKey("withoutGeometry"))
            queries-=ResearchSignalR24.number(InductionReadbackR24.row(plan.get("withoutGeometry")).get("comparisons"));
        if(available>=8*MIN){
            check(queries>=DIM);
            supported=InductionReadbackR24.count(m,"supported",DIM);
        }
        check("FORMED".equals(state)==plan.containsKey("code"));
        if(supported==0){
            check("NO_FULL_TABLE".equals(state)&&!m.containsKey("counts"));
            return prefix+" · 没有足够的分组样本";
        }
        prefix+=" · 有效组合 "+supported+"/"+DIM;
        if("NO_RESIDUAL".equals(state)){
            check(!m.containsKey("counts"));return prefix+" · 未检出剩余差异";
        }
        var rows=InductionReadbackR24.list(m.get("counts"),8);
        var success=InductionReadbackR24.list(m.get("hits"),8);
        var keys=InductionReadbackR24.list(m.get("axes"),3);
        int[] n=new int[8],h=new int[8],ops=new int[3];
        for(int i=0;i<3;i++){
            ops[i]=Math.toIntExact(ResearchSignalR24.number(keys.get(i)));
            boolean found=false;
            if(i==0){for(int v:SCORE)if(v==ops[i])found=true;}
            else for(int j=i==1?LOCAL:BAND;j<(i==1?BAND:BAND+C);j++)if(ops[i]==compare(TEST,8,j,0))found=true;
            check(found);
        }
        int known=0,hits=0;double loss=0;
        for(int i=0;i<8;i++){
            n[i]=Math.toIntExact(ResearchSignalR24.number(rows.get(i)));
            h[i]=Math.toIntExact(ResearchSignalR24.number(success.get(i)));
            check(n[i]>=MIN&&n[i]<=available&&h[i]>=0&&h[i]<=n[i]);
            known+=n[i];hits+=h[i];loss+=entropy(n[i],h[i]);
        }
        check(known*2>=available&&known==InductionReadbackR24.count(m,"support",available));
        double gain=(entropy(known,hits)-loss)*known/available;
        double extra=remaining(n,h)*known/available;
        double floor=.5*StrictMath.log(known),cost=StrictMath.log(queries);
        check(InductionReadbackR24.close(gain,InductionReadbackR24.finite(m.get("gain"))));
        check(InductionReadbackR24.close(extra,InductionReadbackR24.finite(m.get("conditionalGain"))));
        check(InductionReadbackR24.close(cost+7*floor,InductionReadbackR24.finite(m.get("cost"))));
        check(InductionReadbackR24.close(cost+floor,InductionReadbackR24.finite(m.get("conditionalCost"))));
        prefix+=String.format(Locale.ROOT," · 覆盖 %d/%d 期\n扣除单项与两两作用后增益 %.2f · 代价 %.2f",known,available,extra,cost+floor);
        if(!(gain>cost+7*floor&&extra>cost+floor)){
            check("INSUFFICIENT_INFORMATION".equals(state));return prefix+" · 证据不足";
        }
        if("NO_DISTINCT_RULE".equals(state))return prefix+" · 未形成不同条件";
        check("FORMED".equals(state));
        InductionReadbackR24.same(plan.get("code"),new RuleProgramR24(graph(ops,n,h,0,0)).code());
        return prefix+" · 已生成条件";
    }
    static RuleProgramR24 learn(List<Example> rows,int excluded,Map<String,Object> plan){
        var ledger=new LinkedHashMap<String,Object>();plan.put(KEY,ledger);
        int total=rows.size();
        ledger.put("available",total);ledger.put("formal",false);ledger.put("dimensions",Arrays.asList(A,B,C));
        if(total<8*MIN){ledger.put("state","NO_FULL_TABLE");return null;}
        var t=new RuleTensorR24();
        for(int i=0;i<rows.size();i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            t.observe(rows.get(i));
        }
        long queries=ResearchSignalR24.number(plan.get("comparisons"))+DIM;
        plan.put("comparisons",queries);
        int ready=t.initialize(total);ledger.put("supported",ready);
        ledger.put("contrast",ResearchSignalR24.hash(t.tensor));
        if(ready==0){ledger.put("state","NO_FULL_TABLE");return null;}
        int j=t.project();
        if(j<0){ledger.put("state","NO_RESIDUAL");return null;}
        int[] ops={SCORE[j/(B*C)],t.moves[(j/C)%B],t.moves[B+j%C]};
        int[] n=Arrays.copyOfRange(t.count,8*j,8*j+8),h=Arrays.copyOfRange(t.wins,8*j,8*j+8);
        int known=0,hits=0;double loss=0;
        for(int i=0;i<8;i++){known+=n[i];hits+=h[i];loss+=entropy(n[i],h[i]);}
        double all=(entropy(known,hits)-loss)*known/total;
        double information=remaining(n,h)*known/total;
        double search=StrictMath.log(queries);
        double floor=.5*StrictMath.log(known);
        ledger.put("axes",ops);ledger.put("counts",n);ledger.put("hits",h);ledger.put("support",known);
        ledger.put("gain",all);ledger.put("conditionalGain",information);
        ledger.put("cost",search+7*floor);ledger.put("conditionalCost",search+floor);
        if(!(all>search+7*floor&&information>search+floor)){
            ledger.put("state","INSUFFICIENT_INFORMATION");return null;
        }
        int[] graph=graph(ops,n,h,0,0);
        int live=0;
        for(int v:graph)for(int i=0;i<3;i++)if(v==ops[i])live|=1<<i;
        if(live!=7||ops[0]==excluded){ledger.put("state","NO_DISTINCT_RULE");return null;}
        var result=new RuleProgramR24(graph);
        ledger.put("state","FORMED");plan.put("code",result.code());plan.put("depth",result.depth());
        return result;
    }
}
