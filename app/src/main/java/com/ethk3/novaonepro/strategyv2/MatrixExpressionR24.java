package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** Compile once per replay. Every operand is a zero-margin K by K
 * matrix. No evidence is available from the current draw at evaluation.
 * The same calendar is used even for an omitted branch. */
final class MatrixExpressionR24 {
    final Node[] nodes;
    final MatrixWindowR24[] windows;
    int span;
    final int[] left,right;
    final double[][] values;
    final int[] walk=new int[K],cycles=new int[K];
    final double[] temp=new double[N],rows=new double[K],columns=new double[K];
    final int root;
    int cursor;
    MatrixExpressionR24(Node tree){
        require(term(tree.op)&&tree.size()<=BirthGateR27.MAX_NODES);
        int n=tree.size();
        windows=new MatrixWindowR24[n];nodes=new Node[n];left=new int[n];right=new int[n];values=new double[n][N];
        root=compile(tree);
    }
    private int compile(Node node){
        int a=-1,b=-1;
        if(!node.leaf()){a=compile(node.kids[0]);b=compile(node.kids[1]);}
        int i=cursor++;nodes[i]=node;left[i]=a;right[i]=b;
        if(node.leaf()){
            span=Math.max(span,node.ints[1]);
            if(ROLLING.contains(node.op))windows[i]=new MatrixWindowR24(node);
        }
        return i;
    }
    static double dot(double[] x,double[] y){
        double s=0.;for(int i=0;i<N;i++)s+=x[i]*y[i];
        return s;
    }
    // Project off both nuisance margins and normalize in Frobenius norm.
    boolean center(double[] x){
        Arrays.fill(rows,0.);Arrays.fill(columns,0.);
        double total=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double v=x[i*K+j];rows[i]+=v;columns[j]+=v;total+=v;
        }
        double sq=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double v=x[i*K+j]+=total/N-(rows[i]+columns[j])/K;sq+=v*v;
        }
        require(Double.isFinite(sq));
        if(sq<=1.e-20){Arrays.fill(x,0.);return false;}
        double scale=StrictMath.sqrt(K/sq);
        for(int i=0;i<N;i++)x[i]*=scale;
        return true;
    }
    void source(String op,int[] map,double[] x){
        Arrays.fill(x,0.);
        if(CYCLE.equals(op)){
            int remaining=(1<<K)-1;
            while(remaining!=0){
                int first=Integer.numberOfTrailingZeros(remaining),k=first,m=0;
                do{
                    require(m<K&&(remaining&(1<<k))!=0);
                    cycles[m++]=k;remaining^=1<<k;k=map[k];
                }while(k!=first);
                for(int i=0;i<m;i++)for(int j=0;j<m;j++)x[cycles[i]*K+cycles[j]]=1./m;
            }
        }else{
            double sign=CURRENT.equals(op)?-1.:1.;
            for(int i=0;i<K;i++){
                x[i*K+map[i]]+=1.;x[map[i]*K+i]+=sign;
            }
        }
        center(x);
    }
    private static void product(double[] x,double[] y,double[] out,boolean transpose){
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double s=0.;
            for(int k=0;k<K;k++)s+=x[i*K+k]*y[transpose?j*K+k:k*K+j];
            out[i*K+j]=s;
        }
    }
    // Lift the scalar relation between two response rows into the
    // interaction subspace via P diag(s) P, P=I-11'/K. The following
    // join or learned model decides what this contrast predicts.
    static void diagonal(double[] x,double[] y,double[] out,boolean angular){
        Arrays.fill(out,0.);
        for(int i=0;i<K;i++){
            double left=0.,right=0.,cross=0.;
            for(int j=0;j<K;j++){
                double a=x[i*K+j],b=y[i*K+j];
                left+=a*a;right+=b*b;cross+=a*b;
            }
            if(angular){
                if(left>1.e-24&&right>1.e-24)out[i*(K+1)]=cross/StrictMath.sqrt(left*right);
            }else if(left+right>1.e-24)out[i*(K+1)]=(left-right)/(left+right);
        }
    }
    void join(String op,double[] x,double[] y,double[] out){
        switch(op){
            case CHAIN:product(x,y,out,false);break;
            case COMMUTATOR:
                product(x,y,out,false);product(y,x,temp,false);
                for(int j=0;j<N;j++)out[j]-=temp[j];
                break;
            case LOCAL:
                for(int j=0;j<N;j++)out[j]=x[j]*y[j];
                break;
            case PROJECT:
                double n=dot(y,y),gain=n>1.e-12?dot(x,y)/n:0.;
                for(int j=0;j<N;j++)out[j]=x[j]-gain*y[j];
                break;
            case PULL:product(x,y,temp,false);product(temp,x,out,true);break;
            case ANGLE:diagonal(x,y,out,true);break;
            case ENERGY:diagonal(x,y,out,false);break;
            default:throw new IllegalArgumentException("R24_MATRIX_JOIN");
        }
        center(out);
    }
    boolean read(LagWordR24.Coordinates path,int anchor,int omit){
        if(anchor-span<path.start||!path.disclosed[anchor])return false;
        for(int j=anchor-span;j<anchor;j++)if(!path.disclosed[j])return false;
        return complete(path,anchor,omit);
    }
    // Caller has proved disclosure of every constituent up to the anchor.
    boolean complete(LagWordR24.Coordinates path,int anchor,int omit){
        require(anchor-span>=path.start&&path.disclosed[anchor]);
        for(int j=0;j<nodes.length;j++){
            Node n=nodes[j];
            if(windows[j]!=null){
                windows[j].read(path,anchor,values[j]);center(values[j]);
            }else if(left[j]<0){
                int a=anchor-n.ints[0],b=anchor-n.ints[1];
                if(b<path.start||!path.disclosed[a]||!path.disclosed[b])return false;
                int[] now=path.data.draws[a];
                for(int k=0;k<K;k++)walk[k]=path.inverse[b*K+now[k]-1];
                source(n.op,walk,values[j]);
            }else if(left[j]==omit||right[j]==omit){
                // Remove one whole operand and promote its sibling.
                int keep=left[j]==omit?right[j]:left[j];
                System.arraycopy(values[keep],0,values[j],0,N);
            }else join(n.op,values[left[j]],values[right[j]],values[j]);
        }
        return true;
    }
}
