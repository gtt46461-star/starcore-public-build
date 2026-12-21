package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** A typed expression over signed assignment matrices. Each coefficient
 * is a displacement of an observed occupant between two exact issues,
 * expressed in the coordinate frame of the last disclosed assignment.
 * The age of that frame is retained. A missing endpoint never becomes
 * an adjacent observation by compacting the tape.
 *
 * An instruction names a time scale, an orientation, a time coordinate
 * and a binary matrix operation. The two words in the leaf are a packed
 * prefix and continuation, not parameters of a single ranking formula. */
final class RelationCircuitR24 {
    static final int K=10,CELLS=100,DEPTH=6,BITS=10,PACK=1023,SCALE=63;
    static final int REVERSE=64,STRIDE=128;
    static final int PATH=0,BRACKET=1,INTERSECT=2,TRANSPORT=3;
    static final String SWAP="graph_exchange",CYCLE="graph_rotation",ABI="R24_EXCHANGE_CIRCUIT_1";
    static boolean kind(String op){return SWAP.equals(op)||CYCLE.equals(op);}
    static boolean present(Node n){
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static void need(boolean ok){if(!ok)throw new IllegalArgumentException("R24_RELATION_CIRCUIT");}
    static int lag(int atom){
        int i=atom&SCALE;
        need(i>0);
        if(i<=16)return i;
        int v=i-17;
        return (5+(v&3))<<(2+(v>>>2));
    }
    static int operation(int code){return code>>>8;}
    static int count(long word){return (64-Long.numberOfLeadingZeros(word)+BITS-1)/BITS;}
    static long combine(int a,int b){return a|((long)b<<30);}
    static boolean valid(long word){
        if(word<0||count(word)<2||count(word)>DEPTH)return false;
        int last=0;
        for(int i=0;word!=0;i++,word>>>=BITS){
            int q=(int)word&PACK;
            if((q&SCALE)==0||lag(q)>4096||i==0&&operation(q)!=PATH)return false;
            if(i==1&&(last&SCALE)==(q&SCALE))return false;
            last=q;
        }
        return true;
    }
    static boolean valid(Node n){
        return n!=null&&kind(n.op)&&n.leaf()&&n.kids.length==0&&n.ints.length==2&&n.ints[0]>=1&&n.ints[1]>=0
                &&n.ints[0]>>>30==0&&n.ints[1]>>>30==0&&valid(combine(n.ints[0],n.ints[1]));
    }
    static long word(Node n){need(valid(n));return combine(n.ints[0],n.ints[1]);}
    static Node ast(String law,long w){
        need(kind(law)&&valid(w));
        return PolicyAstR27.leaf(law,(int)(w&0x3fffffff),(int)(w>>>30));
    }
    static long push(long w,int instruction){
        need(instruction>0&&instruction<=PACK&&count(w)<DEPTH);
        return w|((long)instruction<<(BITS*count(w)));
    }
    static String form(long w,boolean shape){
        int[] alias=new int[64];int index=0;
        String s="";
        for(;w!=0;w>>>=BITS){
            int a=(int)w&PACK,k=a&SCALE;
            if(alias[k]==0)alias[k]=++index;
            String atom=((a&REVERSE)==0?"D":"T")+((a&STRIDE)==0?"":"h")+(shape?alias[k]:lag(a));
            if(s.isEmpty())s=atom;
            else{
                String op=operation(a)==PATH?"product":operation(a)==BRACKET?"bracket":
                        operation(a)==INTERSECT?"intersection":"transport";
                s=op+"("+s+","+atom+")";
            }
        }
        return s;
    }
    static String describe(Node n){
        return (SWAP.equals(n.op)?"换位条件似然":"三位旋转条件似然")+"（"+form(word(n),false)+"）";
    }
    // A causal maximum, not a monotone first-seen assumption. Each row
    // enters the heap once. Bulk arrivals can neither open a later row
    // prematurely nor hide a newer, already visible observation.
    static final class Clock {
        final OrbitSpectrumR24.Clock time;
        final int[] heap;
        int size,anchor=-1;
        Clock(ReplayDatasetR27 d){
            time=new OrbitSpectrumR24.Clock(d);
            heap=new int[d.size()];
        }
        boolean earlier(int i,int j){
            long x=time.d.knownAtR31[i],y=time.d.knownAtR31[j];
            return x<y||x==y&&i<j;
        }
        void add(int row){
            int p=size++;
            while(p>0){
                int parent=(p-1)>>>1;
                if(!earlier(row,heap[parent]))break;
                heap[p]=heap[parent];p=parent;
            }
            heap[p]=row;
        }
        void remove(){
            int p=0,x=heap[--size];
            while(2*p+1<size){
                int a=2*p+1;
                if(a+1<size&&earlier(heap[a+1],heap[a]))a++;
                if(!earlier(heap[a],x))break;
                heap[p]=heap[a];p=a;
            }
            if(size>0)heap[p]=x;
        }
        boolean advance(int t){
            boolean reset=time.advance(t);
            if(reset||t==0){size=0;anchor=-1;return reset;}
            var d=time.d;
            if(d.legacyIdentityR31){anchor=t-1;return false;}
            // Only examine the release metadata of a strictly past row.
            if(d.recordedDrawKnownByR341(t-1,Long.MAX_VALUE))add(t-1);
            while(size>0&&d.knownAtR31[heap[0]]<=time.before){
                int r=heap[0];remove();
                need(time.visible(r));
                anchor=Math.max(anchor,r);
            }
            return false;
        }
    }

    // Orthogonal projection off row and column intercepts. These
    // contribute a common constant to every feasible assignment.
    static boolean project(double[] x){
        for(int i=0;i<K;i++){
            double m=0.;
            for(int j=0;j<K;j++)m+=x[K*i+j];
            m/=K;
            for(int j=0;j<K;j++)x[K*i+j]-=m;
        }
        double q=0.;
        for(int j=0;j<K;j++){
            double m=0.;
            for(int i=0;i<K;i++)m+=x[K*i+j];
            m/=K;
            for(int i=0;i<K;i++){
                double z=x[K*i+j]-m;x[K*i+j]=z;q+=z*z;
            }
        }
        need(Double.isFinite(q));
        if(q<=1.e-20){Arrays.fill(x,0.);return false;}
        double scale=StrictMath.sqrt((K-1.)/q);
        for(int i=0;i<CELLS;i++)x[i]*=scale;
        return true;
    }
    static void product(double[] a,double[] b,double[] out,boolean transposeA){
        need(out!=a&&out!=b);
        Arrays.fill(out,0.);
        for(int i=0;i<K;i++)for(int k=0;k<K;k++){
            double x=a[transposeA?K*k+i:K*i+k];
            if(x==0.)continue;
            for(int j=0;j<K;j++)out[K*i+j]+=x*b[K*k+j];
        }
    }
    static boolean join(double[] a,double[] b,double[] tmp,double[] out,int op){
        switch(op){
            case PATH:product(a,b,out,false);break;
            case BRACKET:
                product(a,b,out,false);product(b,a,tmp,false);
                for(int j=0;j<CELLS;j++)out[j]-=tmp[j];break;
            case INTERSECT:
                for(int j=0;j<CELLS;j++)out[j]=a[j]*b[j];
                break;
            case TRANSPORT:
                product(a,b,tmp,false);product(b,tmp,out,true);break;
            default:throw new IllegalArgumentException("R24_CIRCUIT_OP");
        }
        return project(out);
    }
    private RelationCircuitR24(){}
}
