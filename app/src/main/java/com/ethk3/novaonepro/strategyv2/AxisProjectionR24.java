package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.*;

/**
 * Within the source-discovery prefix only. Freeze the conditional tables
 * on a seed interval. Project all three views into NUMBER order, so that
 * a cyclic relation and a digit relation can be recognised as redundant
 * even if their native indices have no entries in common. Two disjoint
 * subsequent blocks assess what remains after partialling out the peers.
 * This is a screening criterion, not probability or independent evidence.
 */
final class AxisProjectionR24 {
    static final int N=3*K,WORK=32768;
    static final class Block {
        final double[] gram=new double[N*N],gradient=new double[N];
        int size;
        void add(double[] x,int winner){
            size++;
            for(int i=0;i<N;i++){
                int u=i*K;
                gradient[i]+=x[u+winner];
                for(int j=0;j<=i;j++){
                    int v=j*K;
                    double d=0.;
                    for(int k=0;k<K;k++)d+=x[u+k]*x[v+k];
                    gram[i*N+j]+=d/K;
                }
            }
        }
        double dot(int i,int j){return i>=j?gram[i*N+j]:gram[j*N+i];}
        // Frisch-Waugh-Lovell projection using the 2 x 2 nuisance block.
        // Under a uniform draw, ||residual||^2/K is its conditional variance.
        boolean residual(int i,int j,int k,double[] score,double[] share,int index){
            double aa=dot(i,i),bb=dot(j,j),cc=dot(k,k),ab=dot(i,j),ac=dot(i,k),bc=dot(j,k);
            double det=bb*cc-bc*bc;
            if(!(det>1.e-10*bb*cc)||!(aa>0.))return false;
            double x=(cc*ab-bc*ac)/det,y=(bb*ac-bc*ab)/det;
            double variance=aa-x*ab-y*ac;
            if(!(variance>1.e-10*aa))return false;
            share[index]=Math.min(1.,variance/aa);
            score[index]=(gradient[i]-x*gradient[j]-y*gradient[k])/StrictMath.sqrt(variance);
            return Double.isFinite(score[index]);
        }
    }
    final Block first=new Block(),second=new Block();
    final double[] early=new double[3],late=new double[3],fraction=new double[3],a=new double[3],b=new double[3];
    final int[] selected=new int[N];
    int seed,split,used,singular,assessed;
    AxisProjectionR24(EvalContextR27 c,int target,int start,int end,int left,int[] third){
        if(start<c.split.trainFrom||start>=end||end>c.split.trainTo||target<1||target>K||
                third.length!=K||ReplayEvaluatorR27.allowedRowsR24(end)!=end)throw new IllegalArgumentException("AXIS_SCOPE");
        for(int j=0;j<K;j++){
            selected[j]=left*K+j;selected[K+j]=CYCLE*K+j;selected[K*2+j]=third[j]*K+j;
        }
        // Boundaries depend on availability of inputs, never on winners.
        var d=c.data;
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(inputsKnown(c,t))used++;
        }
        if(used<72)return;
        int n=0;
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!inputsKnown(c,t))continue;
            n++;
            if(n==used/3)seed=t+1;
            if(n==used*2/3){split=t+1;break;}
        }
        Table[] tables=new Table[SURFACES*K];
        for(int i=0;i<tables.length;i++)tables[i]=new Table();
        Frame f=new Frame();
        for(int t=start;t<seed;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!usable(c,t,seed))continue;
            f.read(d,target,t);f.learn(tables,c.labels[t][target-1]-1);
        }
        used=tables[0].count;
        if(used<24)return;
        var x=new double[N*K];
        for(int t=seed;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!usable(c,t,t<split?split:end))continue;
            f.read(d,target,t);
            for(int i=0;i<N;i++){
                int axis=selected[i],v=f.keys[axis];
                Table tbl=tables[axis];
                double scale=1./(tbl.row[v]+K);
                for(int digit=0;digit<K;digit++){
                    x[K*i+digit]=scale*tbl.centered(K*v+f.coordinate(axis,digit));
                }
            }
            (t<split?first:second).add(x,c.labels[t][target-1]-1);
        }
    }
    boolean ready(){return first.size>=24&&second.size>=24;}
    boolean project(int i,int j,int k){
        j+=K;k+=2*K;
        if(!first.residual(i,j,k,early,a,0)||!first.residual(j,k,i,early,a,1)
                ||!first.residual(k,i,j,early,a,2)||!second.residual(i,j,k,late,b,0)
                ||!second.residual(j,k,i,late,b,1)||!second.residual(k,i,j,late,b,2))return false;
        for(int q=0;q<3;q++)fraction[q]=Math.min(a[q],b[q]);
        return true;
    }
    double term(double prior,int q){
        return fraction[q]*(prior+early[q]*late[q]/StrictMath.sqrt((double)first.size*second.size));
    }
    double value(int i,int j,int k,double x,double y,double z){
        if(!ready())return x+y+z;
        assessed++;
        if(!project(i,j,k)){singular++;return Double.NEGATIVE_INFINITY;}
        return term(x,0)+term(y,1)+term(z,2);
    }
    private static List<Double> list(double[] x){return Arrays.asList(x[0],x[1],x[2]);}
    void record(Map<String,Object> trial,int key,int previous){
        var info=new LinkedHashMap<String,Object>();trial.put("conditionalSources",info);
        info.put("scope","H_TRAIN_DISCOVERY_ONLY");
        info.put("cut",Arrays.asList(seed,split));
        info.put("counts",Arrays.asList(seed==0?0:used,first.size,second.size));
        info.put("compared",assessed);info.put("singular",singular);
        if(!ready()){info.put("state","INSUFFICIENT_PREFIX");return;}
        if(key<0){info.put("state","NO_COMPLEMENT");return;}
        if(!project(key/100,(key/10)%10,key%10))throw new IllegalStateException("AXIS_SINGULAR");
        info.put("state","PROJECTED");info.put("changed",previous>=0&&key!=previous);
        info.put("earlier",list(early));info.put("later",list(late));info.put("unique",list(fraction));
    }
}
