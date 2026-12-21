package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** A formation score, never a forecast. The interaction must explain
 * residual categorical movements over BOTH operands. Ridge coefficients,
 * including the signed partial effect, are fitted once. Chunk two rates
 * the frozen contrasts; only the nominated target sees chunk three.
 * Gram matrices preserve within-position correlations. Each draw still
 * counts as exactly one observation. */
final class MatrixTransferR24 {
    final Node program;
    final MatrixExpressionR24 tree;
    final int kind;
    final double[][] z=new double[3][N];
    final int[] source;
    static final class Fold {
        int support,atIssue;
        final double[][] gram=new double[K][9];
        final double[][] xy=new double[K][3];
        void add(MatrixPanelR24 panel,int t,double[][] x){
            support++;
            for(int i=0;i<K;i++){
                int off=i*K;
                int y=off+panel.response(t,i);
                var g=gram[i];
                for(int j=0;j<3;j++){
                    xy[i][j]+=x[j][y];
                    for(int k=0;k<=j;k++){
                        double q=0.;
                        for(int a=off;a<off+K;a++)q+=x[j][a]*x[k][a];
                        g[j*3+k]+=q;g[k*3+j]=g[j*3+k];
                    }
                }
            }
        }
        double energy(int pos,double[] direction){
            double sum=0.;
            for(int i=0;i<3;i++)for(int j=0;j<3;j++)sum+=direction[i]*direction[j]*gram[pos][3*i+j];
            return Math.max(0.,sum);
        }
        double residual(int pos,double[] baseline,double[] direction){
            double sum=0.;
            for(int i=0;i<3;i++){
                double r=xy[pos][i];
                for(int j=0;j<2;j++)r-=gram[pos][i*3+j]*baseline[j];
                sum+=r*direction[i];
            }
            return sum;
        }
    }
    static final class Fit {
        final double[] base=new double[2],direction=new double[3];
        final double slope,information;
        final int pos;
        Fit(Fold train,int p){
            pos=p;
            var g=train.gram[p];var y=train.xy[p];
            double a=g[0]+1.,b=g[1],d=g[4]+1.,det=a*d-b*b;
            require(det>0.);
            base[0]=(d*y[0]-b*y[1])/det;base[1]=(a*y[1]-b*y[0])/det;
            direction[0]=(b*g[5]-d*g[2])/det;direction[1]=(b*g[2]-a*g[5])/det;
            direction[2]=1.;
            information=train.energy(p,direction);
            slope=information<1.e-9?0.:train.residual(p,base,direction)/(information+1.);
        }
        // Reduction in squared error relative to the frozen parent fit.
        double gain(Fold test){
            return 2.*slope*test.residual(pos,base,direction)-slope*slope*test.energy(pos,direction);
        }
    }
    int target=-1;
    double score=Double.NEGATIVE_INFINITY;
    final Fold[] fold={new Fold(),new Fold(),new Fold()};
    Fit selected;
    MatrixTransferR24(Node n){
        require(valid(n));program=n;
        tree=new MatrixExpressionR24(n.kids[0]);
        kind=LAWS.indexOf(n.op);
        source=new int[]{tree.left[tree.root],tree.right[tree.root],tree.root};
    }
    // Three tangent spaces for screening only. Retrain the actual
    // bijection, positive kernel or network independently on replay.
    void map(){
        for(int i=0;i<3;i++){
            double[] in=tree.values[source[i]],out=z[i];
            if(kind==0){System.arraycopy(in,0,out,0,N);continue;}
            for(int p=0;p<K;p++){
                double total=0.;
                for(int j=p*K;j<p*K+K;j++){
                    double x=in[j];
                    total+=out[j]=kind==1?x*x:x/(1.+Math.abs(x));
                }
                for(int j=p*K;j<p*K+K;j++)out[j]-=total/K;
            }
        }
    }
    void scan(MatrixPanelR24 panel,int block){
        Fold f=fold[block];
        for(int t=panel.cut[block];t<panel.cut[block+1];t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!panel.offer(t,tree))continue;
            map();f.add(panel,t,z);
            if(panel.timely[t]>tree.span)f.atIssue++;
        }
    }
    boolean form(MatrixPanelR24 panel){
        scan(panel,0);
        if(fold[0].support<48)return false;
        scan(panel,1);
        if(fold[1].support<24)return false;
        for(int i=0;i<K;i++){
            Fit fit=new Fit(fold[0],i);
            double a=fit.gain(fold[0])/fold[0].support,b=fit.gain(fold[1])/fold[1].support;
            double s=Math.min(a,b);
            if(s>0.&&s>score){
                score=s;target=i;selected=fit;
            }
        }
        return target>=0;
    }
    boolean confirm(MatrixPanelR24 panel){
        require(selected!=null&&target==selected.pos);
        scan(panel,2);
        require(fold[2].atIssue==fold[2].support);
        return fold[2].support>=24&&selected.gain(fold[2])>0.;
    }
    Map<String,Object> record(){
        var m=new LinkedHashMap<String,Object>();
        m.put("program",program.toString());m.put("position",target+1);
        m.put("broader",topology(program,true));m.put("specific",topology(program,false));
        m.put("effect",selected==null?null:selected.slope);m.put("score",selected==null?null:score);
        var stages=new ArrayList<Object>();
        for(Fold x:fold)stages.add(Arrays.asList(x.support,x.atIssue,
                x.support==0||selected==null?null:selected.gain(x)));
        m.put("folds",stages);return m;
    }
}
