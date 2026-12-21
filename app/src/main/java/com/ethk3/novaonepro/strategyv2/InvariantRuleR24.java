package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Propose a change to the action rule while holding the ten-way forecast
 * and its triple fixed. Across two separate TRAIN intervals, estimate the
 * partial effect of a predicate after projecting out competing, correlated
 * horizon/interaction columns and the old decision. Each estimate is on
 * the original predictor's residual, not on the raw tally of hits.
 * Use the weaker supported direction, build subtrees in the same two
 * intervals, then let the third interval reject the frozen tree. This
 * experiment can never promote a source, assign a stake or adjust a gate.
 */
final class InvariantRuleR24 {
    static final String KEY="conditionalSlopesR24";
    static final int BASE=ChoiceGeometryR24.BANDS,D=SetMotionR24.END-BASE;
    // The extra column is a nuisance regressor. It cannot become a test.
    static final int W=D+1,MIN=12;
    static final long WORK=131072L,BYTES=512L<<10;
    private final boolean[] inside=new boolean[D];
    private final List<Object> splits=new ArrayList<>();
    private int fitted;
    private static int op(int j){return compare(TEST,8,BASE+j,0);}
    private static int side(Example row,int j){
        if(j==D)return row.act?1:0;
        int q=op(j);
        return supported(q,row.inputs)?test(q,row.inputs)?1:0:-1;
    }
    static final class Design {
        final int[] n=new int[W],one=new int[W];
        final double[] mean=new double[W],cov=new double[W],partial=new double[W];
        final double[][] xx=new double[W][W];
        int rows,hits;
        // Center within each period. An unavailable column contributes
        // exactly zero around its own mean, never a false branch.
        Design(List<Example> examples,int part){
            for(Example row:examples)if(row.segment==part){
                if((rows&63)==0)CooperativeContinuationR26.poll();
                rows++;hits+=row.hit;
                for(int j=0;j<W;j++){
                    int a=side(row,j);
                    if(a<0)continue;
                    n[j]++;one[j]+=a;
                }
            }
            if(rows<2*MIN)return;
            for(int j=0;j<W;j++)if(n[j]!=0)mean[j]=one[j]/(double)n[j];
            double[] z=new double[W];int p=0;
            for(Example row:examples)if(row.segment==part){
                if((p++&31)==0)CooperativeContinuationR26.poll();
                double y=row.hit-3.*row.inputs[5];
                check(Double.isFinite(y)&&y>=-1.-1.e-10&&y<=1.);
                for(int j=0;j<W;j++){
                    int a=side(row,j);
                    z[j]=a<0?0.:a-mean[j];
                    if(z[j]==0.)continue;
                    cov[j]+=z[j]*y;
                    for(int i=0;i<=j;i++)xx[j][i]+=z[i]*z[j];
                }
            }
            solve();
        }
        // Positive diagonal 1/4 times the square root of the block
        // length. Even equal or exactly complementary windows yield a
        // unique solution. The relative penalty vanishes as support grows.
        private void solve(){
            double ridge=.25*StrictMath.sqrt(rows);
            for(int j=0;j<W;j++){
                if((j&7)==0)CooperativeContinuationR26.poll();
                xx[j][j]+=ridge;
                for(int i=0;i<=j;i++){
                    double a=xx[j][i];
                    for(int k=0;k<i;k++)a-=xx[j][k]*xx[i][k];
                    if(i==j){check(a>0.);xx[j][i]=StrictMath.sqrt(a);}
                    else xx[j][i]=a/xx[i][i];
                }
                double b=cov[j];
                for(int i=0;i<j;i++)b-=xx[j][i]*partial[i];
                partial[j]=b/xx[j][j];
            }
            for(int j=W-1;j>=0;j--){
                double b=partial[j];
                for(int i=j+1;i<W;i++)b-=xx[i][j]*partial[i];
                partial[j]=b/xx[j][j];
            }
        }
        // Convert back to an unscaled, single-predicate contrast because
        // the final deployment is a tree. Reject suppression reversals.
        double strength(int j){
            if(one[j]<MIN||n[j]-one[j]<MIN||2*n[j]<rows||partial[j]*cov[j]<=0.)return 0.;
            double spread=one[j]*(1.-mean[j]);
            return Math.copySign(Math.min(Math.abs(cov[j])/spread,Math.abs(partial[j]))*
                    StrictMath.sqrt(spread),partial[j]);
        }
        List<Object> details(int j){
            return Arrays.asList(rows,hits,n[j],one[j],cov[j],partial[j],strength(j));
        }
    }
    private int[] grow(List<Example> rows,int avoid,int level,int path){
        CooperativeContinuationR26.poll();
        int[] sizes=new int[2],wins=new int[2];
        for(Example r:rows){
            check(r.segment==0||r.segment==1);
            sizes[r.segment]++;wins[r.segment]+=r.hit;
        }
        int total=sizes[0]+sizes[1],positive=wins[0]+wins[1];
        int[] leaf={sizes[0]>=MIN&&sizes[1]>=MIN&&
                100L*wins[0]>=35L*sizes[0]&&100L*wins[1]>=35L*sizes[1]&&
                StatsR27.wilson(positive,total,StatsR27.Z95_ONE_SIDED)[0]>StatsR27.BASE?TAKE:WAIT};
        if(level==MAX_DEPTH||sizes[0]<2*MIN||sizes[1]<2*MIN||positive==0||positive==total)return leaf;
        var a=new Design(rows,0);var b=new Design(rows,1);
        fitted++;
        // The fixed floor is one residual standard deviation at the
        // maximum Bernoulli variance. This is only a proposal cutoff.
        int best=-1;double common=.5;
        for(int j=0;j<D;j++){
            if(inside[j]||op(j)==avoid)continue;
            double u=a.strength(j),v=b.strength(j);
            if(u*v<=0.)continue;
            double lower=Math.min(Math.abs(u),Math.abs(v));
            if(lower>common){common=lower;best=j;}
        }
        if(best<0)return leaf;
        var yes=new ArrayList<Example>();var no=new ArrayList<Example>();
        for(Example r:rows){
            int value=side(r,best);
            if(value>=0)(value==1?yes:no).add(r);
        }
        int q=op(best);inside[best]=true;
        int[] high=grow(yes,0,level+1,2*path),low=grow(no,0,level+1,2*path+1);
        inside[best]=false;
        boolean distinct=!Arrays.equals(high,low);
        splits.add(Arrays.asList(path,q,a.details(best),b.details(best),distinct));
        if(!distinct)return high;
        int[] out=new int[high.length+low.length+1];out[0]=q;
        System.arraycopy(high,0,out,1,high.length);
        System.arraycopy(low,0,out,1+high.length,low.length);
        return out;
    }
    private static boolean gain(int n,int a,int h,int before,int hits,int changes){
        return n>=60&&a>=MIN&&100L*a>=15L*n&&100L*h>=35L*a&&changes>=8&&
                99L*(h-hits)>30L*(a-before)&&100L*(h-hits)>35L*(a-before);
    }
    // Always log a rejected tree. The last interval cannot rewrite a
    // split or nominate a substitute. This entire prefix is TRAIN.
    static RuleProgramR24 learn(List<Example> examples,int exclude,Map<String,Object> plan){
        var discovery=new ArrayList<Example>();
        int left=0,right=0;
        for(Example row:examples)if(row.segment==0||row.segment==1){
            if(row.segment==0)left++;else right++;
            discovery.add(row);
        }
        var fit=new InvariantRuleR24();
        int[] tree=fit.grow(discovery,exclude,0,1);
        var receipt=new LinkedHashMap<String,Object>();
        receipt.put("formal",false);receipt.put("parts",Arrays.asList(left,right));
        receipt.put("fits",fit.fitted);receipt.put("dimension",D);
        receipt.put("splits",fit.splits);
        RuleProgramR24 proposal=tree.length==1?null:new RuleProgramR24(tree);
        boolean pass=false;
        if(proposal!=null){
            int n=0,a=0,h=0,old=0,k=0,changes=0;
            for(Example r:examples)if(r.segment==2){
                if((n++&127)==0)CooperativeContinuationR26.poll();
                boolean now=proposal.choose(r.inputs,r.act);
                if(now!=r.act)changes++;
                if(now){a++;h+=r.hit;}
                if(r.act){old++;k+=r.hit;}
            }
            pass=gain(n,a,h,old,k,changes);
            receipt.put("frozen",proposal.code());
            receipt.put("veto",Arrays.asList(n,a,h,old,k,changes));
        }
        receipt.put("supported",pass);
        receipt.put("seal",ResearchSignalR24.hash(receipt));plan.put(KEY,receipt);
        int prior=plan.containsKey("comparisons")?count(plan,"comparisons",Integer.MAX_VALUE):0;
        plan.put("comparisons",Math.addExact(prior,fit.fitted*D));
        if(!pass)return null;
        plan.put("code",proposal.code());plan.put("depth",proposal.depth());
        return proposal;
    }
    private static int integer(List<?> v,int j,int top){
        long x=ResearchSignalR24.number(v.get(j));check(x>=0&&x<=top);return (int)x;
    }
    private static double validate(Object raw,int maximum){
        var src=list(raw,7);int m=integer(src,0,maximum);integer(src,1,m);
        int n=integer(src,2,m),ones=integer(src,3,n);
        check(ones>=MIN&&n-ones>=MIN&&2*n>=m);
        double xy=finite(src.get(4)),slope=finite(src.get(5)),z=finite(src.get(6));
        double spread=ones*(1.-ones/(double)n);
        check(slope*xy>0.&&Math.abs(xy)<=2.*spread+1.e-8&&Math.abs(z)>.5&&
                close(z,Math.copySign(Math.min(Math.abs(xy)/spread,Math.abs(slope))*StrictMath.sqrt(spread),slope)));
        return z;
    }
    static void describe(StringBuilder out,Map<String,Object> plan){
        if(!plan.containsKey(KEY))return;
        var r=new LinkedHashMap<>(row(plan.get(KEY)));
        Object seal=r.remove("seal");
        check(ResearchSignalR24.hash(r).equals(seal)&&Boolean.FALSE.equals(r.get("formal"))&&count(r,"dimension",D)==D);
        int fits=count(r,"fits",MAX_NODES/2);
        check(count(plan,"comparisons",Integer.MAX_VALUE)>=fits*D);
        var parts=list(r.get("parts"),2);
        int a=integer(parts,0,10000),b=integer(parts,1,10000);
        List<?> clock=plan.containsKey(SetRegimeR24.CALENDAR)?list(plan.get(SetRegimeR24.CALENDAR),10):null;
        if(clock!=null)check(a==integer(clock,7,10000)&&b==integer(clock,8,10000));
        var splits=(List<?>)r.get("splits");check(splits!=null&&splits.size()<=fits);
        Set<Integer> all=new HashSet<>(),retained=new HashSet<>();
        for(Object raw:splits){
            var v=list(raw,5);int path=integer(v,0,MAX_NODES/2),q=integer(v,1,Integer.MAX_VALUE);
            check(path>=1&&all.add(path)&&b(q)>=BASE&&b(q)<N&&q==op(b(q)-BASE)&&v.get(4) instanceof Boolean);
            check(validate(v.get(2),a)*validate(v.get(3),b)>0.);
            if(Boolean.TRUE.equals(v.get(4)))retained.add(q);
        }
        out.append("\n跨窗口偏回归 · 两段训练各 ").append(a).append("、").append(b)
                .append(" 期，联合校正 ").append(D).append(" 项，复核前分支 ").append(splits.size());
        boolean valid=false;
        if(r.containsKey("frozen")){
            var rule=RuleProgramR24.parse(r.get("frozen"));
            check(rule.usesTriples()&&!rule.anchored());
            for(int q:rule.code())if(q>0)check(retained.contains(q));
            var v=list(r.get("veto"),6);
            int n=integer(v,0,10000),acts=integer(v,1,n),hits=integer(v,2,acts);
            int old=integer(v,3,n),k=integer(v,4,old),changes=integer(v,5,n);
            if(clock!=null)check(n==integer(clock,9,10000));
            check(changes>=Math.abs(acts-old)&&changes<=Math.min(acts+old,2*n-acts-old)&&((acts+old-changes)&1)==0);
            int added=(changes+acts-old)/2,dropped=changes-added;
            check(Math.max(0,Math.max(hits-added,k-dropped))<=Math.min(Math.min(hits,k),acts-added));
            valid=gain(n,acts,hits,old,k,changes);
            out.append("，第三段改动 ").append(changes).append(" 期，新旧分别命中 ")
                    .append(hits).append('/').append(acts).append("、").append(k).append('/').append(old);
        }else check(!r.containsKey("veto")&&retained.isEmpty());
        same(valid,r.get("supported"));
        if(valid)same(r.get("frozen"),plan.get("code"));
        out.append(valid?"，进入后续对照":"，未获支持");
    }
}
