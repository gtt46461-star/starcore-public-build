package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Each supported parent is a unit vector over (position,issue,triple).
 * The first and second chronological halves each have squared norm 1/2.
 * An unobserved outcome has no coordinate. The vectors need never be
 * materialized. Their Gram matrix follows from the exact bit intersections.
 *
 * For already chosen columns X, remaining information for column a is
 * a' (I+XX')^-1 a. Incorporate one selection by a rank-one downdate.
 * log(1+information) is the actual marginal log determinant. This is a
 * geometry of experiments, independent of the result of every draw.
 * Selection is stochastic. It provides no quality or profit certificate.
 */
final class ProposalVolumeR24 {
    static final String KEY="conditionalSlots";
    private final double[][] residual;
    private final double[] gain,col;
    private final int n;
    private final List<Object> path=new ArrayList<>();
    final int[] summary=new int[4];
    ProposalVolumeR24(int n){
        this.n=n;residual=new double[n][n];gain=new double[n];col=new double[n];
    }
    void active(int i){residual[i][i]=1.;}
    void pair(int i,int j,int[] counts){
        double a=counts[4]/StrictMath.sqrt((double)counts[0]*counts[1]);
        double b=counts[9]/StrictMath.sqrt((double)counts[5]*counts[6]);
        double v=.5*(a+b);
        check(v>=0.&&v<=1.);
        residual[j][i]=residual[i][j]=v;
    }
    double remaining(int i){return residual[i][i];}
    double factor(int i){return gain[i];}
    void predict(double[] prior){
        // Keep precisely the same aggregate proposal mass on supported
        // histories. With no partner lock an unseen parent retains the
        // same sampling probability as in the original study.
        double total=0.,normal=0.;
        for(int i=0;i<n;i++){
            if(residual[i][i]==0.)continue;
            total+=prior[i];gain[i]=StrictMath.log1p(residual[i][i]);
            normal+=prior[i]*gain[i];
        }
        for(int i=0;i<n;i++)gain[i]=residual[i][i]==0.?1.:gain[i]*total/normal;
    }
    void include(int pick){
        double v=residual[pick][pick];
        if(v==0.)return;
        double scale=1./(1.+v);
        System.arraycopy(residual[pick],0,col,0,n);
        for(int i=0;i<n;i++){
            if(col[i]==0.)continue;
            if((i&63)==0)CooperativeContinuationR26.poll();
            double factor=col[i]*scale;
            for(int j=0;j<=i;j++){
                double a=residual[i][j]-factor*col[j];
                residual[i][j]=residual[j][i]=a;
            }
            check(residual[i][i]>0.&&residual[i][i]<=1.);
        }
    }
    void register(Map<String,Object> report){
        report.put(KEY,Arrays.asList(summary,path));
    }
    void record(int role,int partner,long draw,int old,int pick){
        double x=remaining(old),y=remaining(pick);
        path.add(Arrays.asList(role,partner,Long.toHexString(draw),old,pick,x,y));
        summary[0]++;
        if(old!=pick){
            summary[1]++;
            if(x!=0.&&y!=0.){
                if(y>x)summary[2]++;
                if(y<x)summary[3]++;
            }
        }
        include(pick);
    }
    static String inspect(Map<String,Object> report,int n,long[] totals){
        var data=list(report.get(KEY),2);var counts=list(data.get(0),4);
        int size=Math.toIntExact(totals[0]+totals[1]+totals[2]);
        var steps=list(data.get(1),size);
        int[][] seen=new int[3][n];
        int changed=0,more=0,less=0,pair=-1;
        for(Object raw:steps){
            var x=list(raw,7);
            int role=Math.toIntExact(ResearchSignalR24.number(x.get(0)));
            int partner=Math.toIntExact(ResearchSignalR24.number(x.get(1)));
            int base=Math.toIntExact(ResearchSignalR24.number(x.get(3)));
            int pick=Math.toIntExact(ResearchSignalR24.number(x.get(4)));
            double a=finite(x.get(5)),b=finite(x.get(6));
            check(role>=0&&role<3&&base>=0&&base<n&&pick>=0&&pick<n&&base!=partner&&pick!=partner
                    &&partner==pair&&(role==2)==(partner>=0)&&a>=0.&&b>=0.&&a<=1.&&b<=1.
                    &&(base!=pick||a==b)&&x.get(2) instanceof String&&((String)x.get(2)).matches("[0-9a-f]{1,16}"));
            if(base!=pick){
                changed++;
                if(a!=0.&&b!=0.){if(b>a)more++;if(b<a)less++;}
            }
            seen[role][pick]++;pair=role==1?pick:-1;
        }
        check(pair<0);
        int j=0;
        for(Object p:list(report.get("picks"),3)){
            var items=list(p,n);
            for(int k=0;k<n;k++)check(ResearchSignalR24.number(items.get(k))==seen[j][k]);
            j++;
        }
        int[] expected={size,changed,more,less};
        for(int k=0;k<4;k++)check(ResearchSignalR24.number(counts.get(k))==expected[k]);
        return "\n按已选父式重新分配 · 同次抽取改变 "+changed+"/"+size+
                " 次 · 新增信息较多 "+more+" 次 · 较少 "+less+" 次";
    }
}
