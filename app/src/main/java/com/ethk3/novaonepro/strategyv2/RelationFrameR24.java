package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;

/** Last-edge decomposition of one executable. The new expression and
 * the projection of its genuinely additional component are both retained.
 * Affine copies of an input cannot create a new residual direction. */
final class RelationFrameR24 {
    static final int R=0,L=1,B=2,D=3,M=4,S=5,T=6,H=7,WIDTH=8;
    final double[][] work=new double[DEPTH][CELLS];
    final double[] atom=new double[CELLS],tmp=new double[CELLS],basis=new double[CELLS];
    final double[] detail=new double[CELLS],marginal=new double[CELLS];
    final int[] toSlot=new int[K];
    int lag,anchor,depth;
    double[] root,trunk;
    boolean extra;
    static boolean letter(Clock c,int a,int instruction,int[] toSlot,double[] dst){
        int h=(instruction&STRIDE)==0?1:c.time.t-a;
        int step=h*lag(instruction);
        int left=a-step,right=left-step;
        if(!c.time.visible(left)||!c.time.visible(right))return false;
        int[] l=c.time.d.draws[left],r=c.time.d.draws[right];
        boolean transpose=(instruction&REVERSE)!=0;
        Arrays.fill(dst,0.);
        for(int i=0;i<K;i++){
            int u=toSlot[l[i]-1],v=toSlot[r[i]-1];
            dst[transpose?u*K+i:i*K+u]+=1.;
            dst[transpose?v*K+i:i*K+v]-=1.;
        }
        return project(dst);
    }
    static double dot(double[] a,double[] b){
        double sum=0.;
        for(int i=0;i<CELLS;i++)sum+=a[i]*b[i];
        return sum;
    }
    static void remove(double[] a,double[] b){
        double d=dot(a,b)/(K-1.);
        for(int i=0;i<CELLS;i++)a[i]-=d*b[i];
    }
    boolean load(Clock c,long w,boolean immediate){
        anchor=c.anchor;
        lag=c.time.t-anchor;
        if(anchor<0||immediate&&lag!=1)return false;
        need(c.time.visible(anchor));
        MotionWordR24.order(c.time.d.draws[anchor],toSlot);
        depth=0;
        for(;w!=0;w>>>=BITS){
            int q=(int)w&PACK;
            if(!letter(c,anchor,q,toSlot,depth==0?work[0]:atom))return false;
            if(depth>0&&!join(work[depth-1],atom,tmp,work[depth],operation(q)))return false;
            depth++;
        }
        need(depth>=2);
        trunk=work[depth-2];root=work[depth-1];
        isolate();
        return true;
    }
    void isolate(){
        System.arraycopy(root,0,detail,0,CELLS);
        System.arraycopy(atom,0,basis,0,CELLS);
        remove(basis,trunk);
        boolean paired=project(basis);
        for(int k=0;k<2;k++){
            remove(detail,trunk);
            if(paired)remove(detail,basis);
        }
        extra=project(detail);
        // Edge support of a length-three alternating position/occupant
        // walk. Remove the direction already carried by the expression.
        product(root,root,tmp,true);
        product(root,tmp,marginal,false);
        remove(marginal,root);project(marginal);
    }
    void features(double[] x){
        need(x.length==CELLS*WIDTH);
        double age=1.-1./lag;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=K*i+j,u=WIDTH*k;
            x[u+R]=root[k];x[u+L]=trunk[k];x[u+B]=atom[k];
            x[u+D]=detail[k];x[u+M]=marginal[k];x[u+S]=root[j*K+i];
            x[u+T]=detail[k]*(root[i*K+i]-root[j*K+j]);
            x[u+H]=age*root[k];
        }
    }
    void answer(int[] draw,int[] y){
        int set=0;
        for(int i=0;i<K;i++){
            int j=toSlot[draw[i]-1];
            y[i]=j;set|=1<<j;
        }
        need(set==1023);
    }
}
