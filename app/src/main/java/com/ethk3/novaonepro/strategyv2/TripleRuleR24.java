package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A program has three structural predicates on observed movement matrices.
 * Each operand encodes a 3-subset of the ten slots and two physical lags.
 * The endpoints are never digit values. Sorting the codes fixes the order
 * of the noncommuting rotations and removes the six order aliases.
 *
 * For an input triangle (i,j,k), M = P_(a-v)^(-1) P_(a-u) supplies the
 * ordered image (x,y,z). Test 0 is the alternating sign of its orientation.
 * Test 1 asks whether the image triangle shares a vertex with its source.
 * Test 2 asks whether the oriented cycle i->j->k has any mapped edge.
 * Test 3 compares the two image gaps, assigning a tie to the first edge.
 * The fourth test uses distances between slots, never digit magnitudes.
 *
 * SLOT models where the label sat at a. TURN models the pullback through
 * the ordered product (x2 y2 z2)(x1 y1 z1)(x0 y0 z0). No current-issue
 * number enters either coordinate system.
 */
final class TripleRuleR24 {
    static final int K=10,N=3,WIDTH=19,MASK=(1<<WIDTH)-1,HALF=(1<<30)-1;
    static final String SLOT="triple_slot",TURN="triple_turn",ABI="R24_TRIPLE_TRANSFER_2";
    static final int[] LAG=LagWordR24.OFFSETS;
    static final int[][] VERTICES=triangles();
    static final int[] SUPPORT=support();
    static int[][] triangles(){
        int[][] r=new int[120][];int z=0;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++)for(int k=j+1;k<K;k++)r[z++]=new int[]{i,j,k};
        require(z==r.length);return r;
    }
    private static int[] support(){
        int[] r=new int[120];int i=0;
        for(var v:VERTICES)r[i++]=(1<<v[0])|(1<<v[1])|(1<<v[2]);
        return r;
    }
    static void require(boolean check){if(!check)throw new IllegalArgumentException("R24_TRIPLE");}
    static boolean kind(String op){return SLOT.equals(op)||TURN.equals(op);}
    static boolean present(Node n){
        if(n==null)return false;
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static int atom(int type,int slot,int left,int right){
        require(slot>=0&&slot<VERTICES.length&&type>=0&&type<4&&left>=0&&left<32&&right>=0&&right<32
                &&left!=right);
        if(type==1&&left>right){int x=left;left=right;right=x;}
        return (slot+1)|(left<<7)|(right<<12)|(type<<17);
    }
    static int first(int atom){return (atom>>>7)&31;}
    static int second(int atom){return (atom>>>12)&31;}
    static int slot(int atom){return (atom&127)-1;}
    static int type(int atom){return atom>>>17;}
    static boolean atomValid(int atom){
        return atom>0&&atom<=MASK&&slot(atom)>=0&&slot(atom)<120&&first(atom)!=second(atom)
                &&(type(atom)!=1||first(atom)<second(atom));
    }
    static int part(long r,int j){return (int)(r>>>(j*WIDTH))&MASK;}
    static boolean valid(long v){
        if((v>>>(N*WIDTH))!=0)return false;
        int prev=0,vertices=0;
        boolean focal=false;
        for(int j=0;j<N;j++){
            int x=part(v,j);
            if(!atomValid(x)||x<=prev)return false;
            focal|=first(x)==0||second(x)==0;vertices|=SUPPORT[slot(x)];prev=x;
        }
        return focal&&Integer.bitCount(vertices)>=5;
    }
    static long compose(int a,int b,int c){
        if(a>b){int t=a;a=b;b=t;}
        if(b>c){int t=b;b=c;c=t;}
        if(a>b){int t=a;a=b;b=t;}
        require(atomValid(a)&&atomValid(b)&&atomValid(c));
        return a|((long)b<<WIDTH)|((long)c<<(2*WIDTH));
    }
    static boolean valid(Node n){
        return n!=null&&kind(n.op)&&n.kids.length==0&&n.ints.length==2&&n.ints[0]>0&&n.ints[0]<=HALF
                &&n.ints[1]>0&&n.ints[1]<=HALF&&n.param==0.&&valid(n.ints[0]|((long)n.ints[1]<<30));
    }
    static long rule(Node n){require(valid(n));return n.ints[0]|((long)n.ints[1]<<30);}
    static Node ast(String op,long r){
        require(kind(op)&&valid(r));return PolicyAstR27.leaf(op,(int)r&HALF,(int)(r>>>30));
    }
    static String describe(Node n){
        long r=rule(n);
        var b=new StringBuilder(SLOT.equals(n.op)?"原位置条件转移":"三角环换位转移");
        for(int j=0;j<N;j++){
            int x=part(r,j);var v=VERTICES[slot(x)];
            b.append(j==0?"（":"，").append(new String[]{"方向","重合顶点","有向边","边长次序"}[type(x)])
                    .append(" ").append(v[0]+1).append('/').append(v[1]+1).append('/').append(v[2]+1)
                    .append(" 前").append(LAG[first(x)]).append("期→前").append(LAG[second(x)]).append("期");
        }
        return b.append("）").toString();
    }
    static int rotate(int k,int x,int y,int z){return k==x?y:k==y?z:k==z?x:k;}
    static int bit(int op,int source,int x,int y,int z){
        int[] s=VERTICES[source];
        switch(op){
            case 0:return (x-y)*(y-z)*(z-x)>0?1:0;
            case 1:return (SUPPORT[source]&((1<<x)|(1<<y)|(1<<z)))==0?0:1;
            case 2:return x==s[1]||y==s[2]||z==s[0]?1:0;
            case 3:return Math.abs(x-y)<=Math.abs(y-z)?1:0;
            default:throw new IllegalArgumentException();
        }
    }
    final long id;
    final int[] sites=new int[N],op=new int[N],u=new int[N],v=new int[N];
    final int[] offsets=new int[2*N+1];
    final int count,span;
    TripleRuleR24(long r){
        require(valid(r));id=r;
        int used=1;
        for(int j=0;j<N;j++){
            int x=part(r,j);sites[j]=slot(x);op[j]=type(x);
            u[j]=LAG[first(x)];v[j]=LAG[second(x)];
            used|=(1<<first(x))|(1<<second(x));
        }
        int n=0;
        for(int i=0;i<LAG.length;i++)if((used&(1<<i))!=0)offsets[n++]=LAG[i];
        count=n;span=offsets[count-1];
    }
    boolean ready(LagWordR24.Coordinates path,int a){
        if(a-path.start<span)return false;
        for(int i=0;i<count;i++)if(!path.disclosed[a-offsets[i]])return false;
        return true;
    }
    static final class Frame {
        final int[] slot=new int[K];
        final int[] digit=new int[K];
        int cell,moved;
        // Caller checks that a and ALL lag operands have been disclosed.
        void read(TripleRuleR24 query,LagWordR24.Coordinates path,int a,boolean turn){
            read(query,path,a,turn,-1);
        }
        void read(TripleRuleR24 query,LagWordR24.Coordinates path,int a,boolean turn,int omitted){
            for(int k=0;k<K;k++)slot[k]=k;
            cell=moved=0;
            int[][] row=path.data.draws;
            for(int j=0;j<N;j++){
                // Keep the readiness calendar but remove BOTH paths of
                // a dropped sensor, including its noncommuting rotation.
                if(j==omitted)continue;
                int[] old=row[a-query.u[j]],s=VERTICES[query.sites[j]];
                int p=(a-query.v[j])*K-1;
                int x=path.inverse[p+old[s[0]]],y=path.inverse[p+old[s[1]]],z=path.inverse[p+old[s[2]]];
                cell|=bit(query.op[j],query.sites[j],x,y,z)<<j;
                if(turn)for(int k=0;k<K;k++)slot[k]=rotate(slot[k],x,y,z);
            }
            for(int k=0;k<K;k++){
                if(slot[k]!=k)moved++;
                slot[k]=row[a][slot[k]]-1;
                digit[slot[k]]=k;
            }
        }
    }
    /** Which sensors interact is part of the formulation. Lag magnitudes
     * alone cannot establish a distinct mechanism. */
    static String topology(long r){
        require(valid(r));int used=0;
        for(int j=0;j<N;j++)used|=(1<<first(part(r,j)))|(1<<second(part(r,j)));
        var x=new String[N];
        for(int j=0;j<N;j++){
            int v=part(r,j);
            x[j]=type(v)+"."+slot(v)+"."+Integer.bitCount(used&((1<<first(v))-1))
                    +">"+Integer.bitCount(used&((1<<second(v))-1));
        }
        Arrays.sort(x);
        return String.join("/",x);
    }
}
