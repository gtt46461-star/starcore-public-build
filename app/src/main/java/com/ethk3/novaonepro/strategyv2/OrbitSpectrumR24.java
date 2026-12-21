package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;

/**
 * Point-in-time coordinates of a ten-way assignment. Every historical
 * movement uses the actual endpoint permutations at the encoded issue
 * distances. Intermediate missing observations are never interpolated.
 * The two clocks are selected from the observed history by OrbitFitR24.
 */
final class OrbitSpectrumR24 {
    static final String KERNEL="orbit_memory",TRANSPORT="orbit_frame",ABI="R24_ORBIT_ASSIGNMENT_2";
    // The spelling of each executable is part of the policy hash. The
    // original two opcodes stay bound to the original recurrence forever.
    static final String PRIOR_ABI="R24_ORBIT_ASSIGNMENT_1";
    static final String MOMENTS="orbit_conditioned",MOVING="orbit_conjugate";
    static boolean enriched(String op){return MOMENTS.equals(op)||MOVING.equals(op);}
    static String channel(String op){
        if(MOMENTS.equals(op))return KERNEL;
        if(MOVING.equals(op))return TRANSPORT;
        return op;
    }
    static String opcode(String kind,boolean archived){
        require(KERNEL.equals(kind)||TRANSPORT.equals(kind));
        return archived?kind:KERNEL.equals(kind)?MOMENTS:MOVING;
    }
    static final int MAX_LAG=8,CHANNELS=8;
    static final int[] RANK={9,35,36,75,84,90,126,42};
    static boolean kind(String op){return KERNEL.equals(op)||TRANSPORT.equals(op)||enriched(op);}
    static boolean present(PolicyAstR27.Node n){
        if(kind(n.op))return true;
        for(var child:n.kids)if(present(child))return true;
        return false;
    }
    static void require(boolean ok){if(!ok)throw new IllegalArgumentException("R24_ORBIT_PROGRAM");}
    // Eight low bits encode each period distance. Codes up to 128 are
    // exact. The tail reaches 1144 issues without changing a policy hash
    // when the length of the recorded series changes.
    static int span(int code){
        require(code>=1&&code<=255);
        return code<=128?code:128+8*(code-128);
    }
    static int pair(int a,int b){require(a>0&&a<b&&b<=255);return a<<8|b;}
    static boolean valid(String kind,int clocks,int word){
        int a=clocks>>>8,b=clocks&255;
        if(!kind(kind)||a==0||a>=b||!PermutationWordR24.valid(PATH,1,word))return false;
        int seen=0;
        for(int w=word;w!=0;w>>>=3)seen|=1<<(((w&7)-1)/2);
        // Do not encode an unused distance, or count the inverse of a
        // memory word as a new program. Characters are invariant under
        // simultaneous inversion of the compared permutations.
        return Integer.bitCount(seen)>=2&&(!KERNEL.equals(channel(kind))||!PermutationWordR24.valid(PATH,1,reverse(word))||word<=reverse(word));
    }
    static boolean valid(PolicyAstR27.Node n){
        return n!=null&&n.ints.length==2&&n.kids.length==0&&valid(n.op,n.ints[0],n.ints[1]);
    }
    static String shape(String kind,int word){
        String s=PermutationWordR24.shape(PATH,word);
        if(KERNEL.equals(channel(kind))){
            int inverse=reverse(word);
            if(PermutationWordR24.valid(PATH,1,inverse)){
                String other=PermutationWordR24.shape(PATH,inverse);
                return s.compareTo(other)<0?s:other;
            }
        }
        return s;
    }
    static String explain(PolicyAstR27.Node n){
        require(valid(n));
        int a=span(n.ints[0]>>>8),b=span(n.ints[0]&255);
        StringBuilder s=new StringBuilder(KERNEL.equals(channel(n.op))?"整列复现学习":"共同坐标转移学习");
        if(enriched(n.op))s.append(" · 全列条件矩阵与变点反馈");
        s.append("（从最近可见期");
        for(int w=n.ints[1];w!=0;w>>>=3){
            int letter=w&7;
            s.append(" → ").append(letter<=2?a:letter<=4?b:a+b)
                    .append((letter&1)>0?"期映射":"期逆映射");
        }
        return s.append("）").toString();
    }
    static void invert(int[] p,int[] out){
        for(int i=0;i<K;i++)out[p[i]]=i;
    }
    // Current slot -> slot of the same symbol in the source observation.
    static void relative(int[] current,int[] source,int[] out,int[] inverse){
        int seen=0;
        for(int i=0;i<K;i++)inverse[source[i]-1]=i;
        for(int i=0;i<K;i++){
            int slot=inverse[current[i]-1];
            seen|=1<<slot;out[i]=slot;
        }
        require(seen==(1<<K)-1);
    }
    static void act(int[] out,int[] query,int[] stored){
        // q o (slot -> source) o q^-1, applied directly by scatter.
        for(int i=0;i<K;i++)out[query[i]]=query[stored[i]];
    }

    static final class Clock {
        final ReplayDatasetR27 d;
        private int previous=-1;
        private long last;
        int first,source,t;
        long before;
        Clock(ReplayDatasetR27 data){d=data;}
        // The caller owns the full prefix equality and scope check. Copy
        // only cursor state. No array from the previous dataset is reused.
        Clock continuePath(ReplayDatasetR27 next,int done){
            require(done>0&&done==previous+1&&done<=d.size()&&next.size()==d.size()+2&&
                    t==previous&&last==next.causal.before(previous));
            var out=new Clock(next);
            out.previous=previous;out.last=last;out.t=t;out.before=before;out.first=first;out.source=source;
            return out;
        }
        boolean visible(int row){
            return row>=first&&row<t&&d.consecutive(t,t-row)
                    &&(d.legacyIdentityR31||before>0&&d.recordedDrawKnownByR341(row,before));
        }
        boolean advance(int index){
            require(index==previous+1&&index<d.size());
            t=index;previous=t;before=d.causal.before(t);
            boolean reset=t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(before<=0||last<=0||before<=last));
            if(reset)first=t;
            last=before;source=-1;
            for(int i=t-1;i>=first&&t-i<=MAX_LAG;i--)if(visible(i)){source=i;break;}
            return reset;
        }
    }
    static final class Frame {
        final int[][] moves=new int[ALPHABET][K];
        private final int[] inverse=new int[K];
        final int[] rows=new int[3];
        int available;
        boolean read(Clock c,int pair,int word){
            if(c.source<0)return false;
            int a=span(pair>>>8),b=span(pair&255);
            rows[0]=c.source-a;rows[1]=c.source-b;rows[2]=c.source-a-b;
            available=0;
            for(int w=word;w!=0;w>>>=3){
                int j=((w&7)-1)/2;
                if((available&1<<j)!=0)continue;
                if(!c.visible(rows[j]))return false;
                available|=1<<j;
                relative(c.d.draws[c.source],c.d.draws[rows[j]],moves[2*j],inverse);
                invert(moves[2*j],moves[2*j+1]);
            }
            return true;
        }
        void apply(int word,int[] out){
            for(int i=0;i<K;i++)out[i]=i;
            for(int w=word;w!=0;w>>>=3){
                int j=(w&7)-1;require((available&1<<(j/2))!=0);
                int[] step=moves[j];
                for(int s=0;s<K;s++)out[s]=step[out[s]];
            }
        }
    }

    /**
     * Exact traces of eight orthogonal subspaces under the relative
     * permutation. For k-subsets the character of only the new component
     * is fix(k)-fix(k-1). The alternating component is obtained from
     * det(I+zP)/(1+z), removing the constant line before exterior powers.
     * This is a 497-dimensional decomposition without dense tensors.
     * The eight characters have mean zero and identity covariance under
     * uniform relabelling. Do not count the sign-dual of a component twice.
     */
    private static final int[][] CHARACTER=characters();
    private static int[][] characters(){
        int[][] table=new int[11*6*4*3*3][];
        for(int a=0;a<=10;a++)for(int b=0;a+2*b<=10;b++)
        for(int c=0;a+2*b+3*c<=10;c++)for(int d=0;a+2*b+3*c+4*d<=10;d++)
        for(int e=0;a+2*b+3*c+4*d+5*e<=10;e++){
            int[] count={0,a,b,c,d,e},even={1,0,0,0,0,0},odd={1,0,0,0,0,0};
            for(int k=1;k<=5;k++)for(int j=0;j<count[k];j++)
            for(int i=5;i>=k;i--){
                even[i]+=even[i-k];
                odd[i]+=((k&1)==0?-1:1)*odd[i-k];
            }
            for(int i=1;i<=5;i++)odd[i]-=odd[i-1];
            table[a+11*b+66*c+264*d+792*e]=new int[]{even[1]-1,even[2]-even[1],odd[2],
                    even[3]-even[2],odd[3],even[4]-even[3],odd[4],even[5]-even[4]};
        }
        return table;
    }
    static final class Character {
        final int[] inverse=new int[K],diff=new int[K];
        private static final int[] FACTOR={0,1,11,66,264,792,0,0,0,0,0};
        void reference(int[] a){invert(a,inverse);}
        int[] compare(int[] b){
            for(int i=0;i<K;i++)diff[i]=inverse[b[i]];
            int code=0,unseen=(1<<K)-1;
            while(unseen!=0){
                int start=Integer.numberOfTrailingZeros(unseen),p=start,n=0;
                do{require((unseen&1<<p)!=0);unseen^=1<<p;p=diff[p];n++;}while(p!=start);
                code+=FACTOR[n];
            }
            return CHARACTER[code];
        }
    }
    private OrbitSpectrumR24(){}
}
