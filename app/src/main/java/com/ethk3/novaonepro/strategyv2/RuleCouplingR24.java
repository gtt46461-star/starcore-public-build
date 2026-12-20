package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;

/**
 * Nominate a local movement × longer-horizon condition even if neither
 * direction has a useful marginal. In each supported 2 by 2 table the
 * contrast of cell rates cancels every additive row and column effect.
 * Missing, tied and unsupported observations supply no contrast. A
 * leading singular direction proposes one conjunction; it does not
 * choose thresholds by replaying candidate hit rates.
 */
final class RuleCouplingR24 {
    private static final int LEFT=DrawAlgebraR24.RAW,RIGHT=ChoiceGeometryR24.BANDS;
    private static final int M=RIGHT-LEFT,L=ChoiceGeometryR24.END-RIGHT;
    static final int DIM=M*L;
    private final int[] n=new int[DIM*4],hits=new int[DIM*4];
    private final double[] matrix=new double[DIM];
    private final int[] sign=new int[M+L];
    private void update(Example row){
        double ref=row.inputs[8];
        for(int i=0;i<M+L;i++){
            double q=row.inputs[LEFT+i];
            sign[i]=q>ref?1:q<ref?0:-1;
        }
        for(int i=0;i<M;i++)if(sign[i]>=0){
            int base=4*i*L+2*sign[i];
            for(int j=0;j<L;j++)if(sign[M+j]>=0){
                int at=base+4*j+sign[M+j];n[at]++;hits[at]+=row.hit;
            }
        }
    }
    private int fit(){
        int supported=0;
        for(int k=0;k<DIM;k++){
            int pos=4*k;
            int minimum=Integer.MAX_VALUE;
            double contrast=0,variance=0;
            for(int i=0;i<4;i++){
                int count=n[pos+i];
                minimum=Math.min(minimum,count);
                if(count==0)break;
                contrast+=(i==1||i==2?-1.:1.)*hits[pos+i]/count;
                variance+=1./count;
            }
            if(minimum<6)continue;
            matrix[k]=contrast/StrictMath.sqrt(variance);supported++;
        }
        return supported;
    }
    private static int largest(double[] x){
        int k=0;
        for(int i=1;i<x.length;i++)if(Math.abs(x[i])>Math.abs(x[k]))k=i;
        return k;
    }
    private static boolean normalize(double[] x){
        double sum=0;for(double q:x)sum+=q*q;
        if(!(sum>1.e-18))return false;
        double length=StrictMath.sqrt(sum);
        for(int i=0;i<x.length;i++)x[i]/=length;
        return true;
    }
    private int joint(){
        double[] a=new double[M],b=new double[L];
        for(int i=0;i<M;i++)for(int j=0;j<L;j++){
            double v=matrix[i*L+j];b[j]+=v*v;
        }
        int seed=largest(b);
        Arrays.fill(b,0.);b[seed]=1.;
        for(int pass=0;pass<10;pass++){
            CooperativeContinuationR26.poll();
            Arrays.fill(a,0.);
            for(int i=0;i<M;i++)for(int j=0;j<L;j++)a[i]+=matrix[i*L+j]*b[j];
            if(!normalize(a))return 0;
            Arrays.fill(b,0.);
            for(int i=0;i<M;i++)for(int j=0;j<L;j++)b[j]+=matrix[i*L+j]*a[i];
            if(!normalize(b))return 0;
        }
        int i=largest(a),j=largest(b);
        if(matrix[i*L+j]==0)return 0;
        return compare(SAME_SIDE,LEFT+i,RIGHT+j,8);
    }
    static int nominate(List<Example> rows,List<Object> ledger,int path){
        var p=new RuleCouplingR24();
        int counter=0;
        for(var row:rows){
            if((counter++&31)==0)CooperativeContinuationR26.poll();
            p.update(row);
        }
        int checked=p.fit(),chosen=checked==0?0:p.joint();
        Map<String,Object> stat=new LinkedHashMap<>();
        stat.put("path",path);stat.put("tables",DIM);stat.put("supported",checked);
        stat.put("contrastHash",ResearchSignalR24.hash(p.matrix));stat.put("op",chosen);
        if(chosen>0){
            int cell=(a(chosen)-LEFT)*L+b(chosen)-RIGHT;
            stat.put("effect",p.matrix[cell]);
            stat.put("counts",Arrays.copyOfRange(p.n,4*cell,4*cell+4));
            stat.put("hits",Arrays.copyOfRange(p.hits,4*cell,4*cell+4));
        }
        ledger.add(stat);return chosen;
    }
    private RuleCouplingR24(){}
}
