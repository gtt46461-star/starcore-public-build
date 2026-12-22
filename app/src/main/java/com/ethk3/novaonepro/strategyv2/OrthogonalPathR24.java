package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * An orientation, a conjugation and a quotient have different invariants.
 * The letters are movements in historical permutations, never the values
 * of the digits. Both words, including their order, are executable AST data.
 */
final class OrthogonalPathR24 {
    static final String ORDER="path_bracket",REWIRE="path_conjugacy",ORBIT="path_quotient";
    static final String[] TYPES={ORDER,REWIRE,ORBIT};
    static final String ROW_ORDER="transport_bracket",ROW_REWIRE="transport_conjugacy",ROW_ORBIT="transport_quotient";
    static final String[] ROUTED={ROW_ORDER,ROW_REWIRE,ROW_ORBIT};
    static final String VOTE_ORDER="contest_bracket",VOTE_REWIRE="contest_conjugacy",VOTE_ORBIT="contest_quotient";
    static final String[] CONTEST={VOTE_ORDER,VOTE_REWIRE,VOTE_ORBIT};
    static boolean contested(String name){return VOTE_ORDER.equals(name)||VOTE_REWIRE.equals(name)||VOTE_ORBIT.equals(name);}
    static boolean routed(String name){return contested(name)||ROW_ORDER.equals(name)||ROW_REWIRE.equals(name)||ROW_ORBIT.equals(name);}
    static String contrast(String law){
        if(ROW_ORDER.equals(law)||VOTE_ORDER.equals(law))return ORDER;
        if(ROW_REWIRE.equals(law)||VOTE_REWIRE.equals(law))return REWIRE;
        if(ROW_ORBIT.equals(law)||VOTE_ORBIT.equals(law))return ORBIT;
        return law;
    }
    static boolean accepts(String name){return ORDER.equals(name)||REWIRE.equals(name)||ORBIT.equals(name)||routed(name);}
    static boolean uses(Node n){
        if(accepts(n.op))return true;
        for(Node child:n.kids)if(uses(child))return true;
        return false;
    }
    static boolean legal(Node n){
        if(!accepts(n.op)||n.ints.length!=2||!n.leaf())return false;
        int l=n.ints[0],r=n.ints[1];
        if(l>=r||!valid(l)||!valid(r))return false;
        // Reject commuting powers and words which cancel under reversal.
        return combine(l,r)!=combine(r,l);
    }
    private static long combine(int x,int y){
        int n=length(x);long w=x;
        for(;y!=0;y>>>=7){
            int c=y&127;
            if(n>0&&(((int)(w>>>(7*(n-1))))^c)==64){
                n--;w&=(1L<<(7*n))-1;
            }else{w|=(long)c<<(7*n);n++;}
        }
        return w;
    }
    static String describe(Node n){
        String law=contrast(n.op);
        return (contested(n.op)?"跨窗口分歧学习 · ":"")+(routed(n.op)?"双向矩阵回归 · ":"")+(ORDER.equals(law)?"次序差":REWIRE.equals(law)?"路径共轭":"交换环商空间")+"（"+
                text(n.ints[0],n.ints[1],false)+"）";
    }
    static String family(Node n){
        String law=contrast(n.op);
        return (ORDER.equals(law)?"COMPOSITION_BRACKET":REWIRE.equals(law)?"CONJUGATE_DIFFERENCE":
                "COMMUTATOR_ORBIT_PROJECTION")+"("+(contested(n.op)?"EXCLUSIVE_RESPONSE,":"")+(routed(n.op)?"LEFT_RIGHT_TRANSFER,":"")+text(n.ints[0],n.ints[1],true)+")";
    }
    static final class Field {
        final double[] value=new double[CELLS];
        private final double[][] basis=new double[3][CELLS];
        private final int[] inverse=new int[K],end=new int[K],loop=new int[K],cycle=new int[K];
        int dimension;
        double energy;
        static double dot(double[] a,double[] b){
            double s=0;for(int i=0;i<CELLS;i++)s+=a[i]*b[i];return s;
        }
        private void remove(double[] v){
            for(int j=0;j<dimension;j++){
                double[] q=basis[j];double a=dot(v,q);
                for(int i=0;i<CELLS;i++)v[i]-=a*q[i];
            }
        }
        private void include(int[] map){
            double[] q=basis[dimension];
            Arrays.fill(q,-1./K);
            for(int i=0;i<K;i++)q[i*K+(map==null?i:map[i])]+=1.;
            remove(q);
            double n=StrictMath.sqrt(dot(q,q));
            if(n<1.e-9)return;
            for(int i=0;i<CELLS;i++)q[i]/=n;
            dimension++;
        }
        boolean form(String law,Frame f){
            law=contrast(law);
            int[] a=f.a,b=f.b;
            Arrays.fill(value,0.);dimension=0;energy=0.;
            if(ORDER.equals(law)){
                for(int i=0;i<K;i++){
                    value[i*K+b[a[i]]]++;
                    value[i*K+a[b[i]]]--;
                }
            }else if(REWIRE.equals(law)){
                invert(a,inverse);
                for(int i=0;i<K;i++){
                    value[i*K+inverse[b[a[i]]]]++;
                    value[i*K+f.inv[a[b[i]]]]--;
                }
            }else if(ORBIT.equals(law)){
                // Pull the two routes back to the same source. Average
                // over the connected components of the alternating cycles.
                for(int i=0;i<K;i++)end[a[b[i]]]=i;
                for(int i=0;i<K;i++)loop[i]=end[b[a[i]]];
                Arrays.fill(value,-1./K);
                for(int i=0;i<K;i++){
                    int m=0,p=i;
                    do{cycle[m++]=p;p=loop[p];}while(p!=i);
                    for(int j=0;j<m;j++)value[i*K+b[a[cycle[j]]]]+=1./m;
                }
            }else throw new IllegalArgumentException("R24_CONTRAST_OPERATOR");
            // Frobenius projection onto the complement of identity,
            // either single route and the uniform assignment. Collinear
            // legs have no second contribution, even if the words differ.
            include(null);include(a);include(b);remove(value);
            double peak=0.;
            for(double x:value)peak=Math.max(peak,Math.abs(x));
            if(peak<1.e-8){Arrays.fill(value,0.);return false;}
            for(int i=0;i<CELLS;i++)value[i]/=peak;
            energy=dot(value,value);
            return true;
        }
        double response(int[] matching){
            double sum=0.;
            for(int i=0;i<K;i++)sum+=value[i*K+matching[i]];
            return sum;
        }
        // Variance of the SUM under a uniform bijection. The ten
        // outcomes of a draw do not constitute ten independent trials.
        double variance(){return energy/(K-1);}
    }
    private OrthogonalPathR24(){}
}
