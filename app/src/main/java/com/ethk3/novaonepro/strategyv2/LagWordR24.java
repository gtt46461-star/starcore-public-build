package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** An ordered word of observed cross-time permutations. A letter (u,v)
 * sends the occupant of a slot at a-u to its slot at a-v. The endpoint
 * a is an observed issue, never a rank in a compacted arrival list.
 * Adjacent letters whose middle dates coincide are a shorter word.
 * Reject those aliases before fitting, caching or paying for a formula. */
final class LagWordR24 {
    static final String SYMMETRIC="lag_incidence",ALTERNATING="lag_exterior";
    static final String ABI="R24_DISCLOSED_HORIZON_1";
    static final int K=10,N=6,BITS=10,HALF=(1<<30)-1;
    static final int[] OFFSETS={0,1,2,3,4,5,6,7,8,9,10,11,12,14,16,20,
            24,32,40,48,64,80,96,128,160,192,256,384,512,768,1024,2048};
    static void require(boolean ok){
        if(!ok)throw new IllegalArgumentException("R24_HORIZON_PATH");
    }
    static boolean kind(String law){return SYMMETRIC.equals(law)||ALTERNATING.equals(law);}
    static boolean present(Node n){
        if(n==null)return false;
        if(kind(n.op))return true;
        for(Node child:n.kids)if(present(child))return true;
        return false;
    }
    static int size(long w){return (64-Long.numberOfLeadingZeros(w)+BITS-1)/BITS;}
    static int letter(long w,int i){return (int)(w>>>(i*BITS))&1023;}
    static int left(int x){return x&31;}
    static int right(int x){return x>>>5;}
    static int edge(int a,int b){
        require(a>=0&&a<32&&b>=0&&b<32&&a!=b);
        return a|(b<<5);
    }
    static boolean valid(long w){
        int count=size(w);
        if(count<1||count>N)return false;
        int last=-1;boolean usesAnchor=false;
        for(int j=0;j<count;j++){
            int e=letter(w,j),u=left(e),v=right(e);
            if(u==v||last==u)return false;
            usesAnchor|=u==0||v==0;last=v;
        }
        return usesAnchor;
    }
    static long append(long w,int e){
        require(size(w)<N&&e>0&&e<=1023);
        return w|((long)e<<(BITS*size(w)));
    }
    static long compose(int... code){
        long w=0;
        for(int e:code)w=append(w,e);
        require(valid(w));return w;
    }
    static boolean valid(Node n){
        return n!=null&&kind(n.op)&&n.kids.length==0&&n.ints.length==2&&n.ints[0]>0&&n.ints[0]<=HALF
                &&n.ints[1]>=0&&n.ints[1]<=HALF&&n.param==0.&&valid(n.ints[0]|((long)n.ints[1]<<30));
    }
    static long word(Node n){require(valid(n));return n.ints[0]|((long)n.ints[1]<<30);}
    static Node ast(String law,long w){
        require(kind(law)&&valid(w));return PolicyAstR27.leaf(law,(int)w&HALF,(int)(w>>>30));
    }
    static String describe(Node n){
        var code=new LagWordR24(word(n));
        var v=new StringBuilder(ALTERNATING.equals(n.op)?"有向边外积":"无向边关联");
        v.append("（按真实间隔对齐，基准为最近可见期");
        for(int i=0;i<code.length;i++)v.append("，前").append(code.u[i]).append("期→前").append(code.v[i]).append("期");
        return v.append("）").toString();
    }
    static String topology(long w){
        require(valid(w));
        long used=0;
        for(int j=0;j<size(w);j++){
            int e=letter(w,j);used|=(1L<<left(e))|(1L<<right(e));
        }
        var s=new StringBuilder();
        for(int j=0;j<size(w);j++){
            int e=letter(w,j);
            s.append(Long.bitCount(used&((1L<<left(e))-1))).append('>')
                    .append(Long.bitCount(used&((1L<<right(e))-1))).append('/');
        }
        return s.toString();
    }
    final int[] u,v;
    final int length,span;
    LagWordR24(long w){
        require(valid(w));length=size(w);
        u=new int[length];v=new int[length];int depth=0;
        for(int i=0;i<length;i++){
            int e=letter(w,i);u[i]=OFFSETS[left(e)];v[i]=OFFSETS[right(e)];
            depth=Math.max(depth,Math.max(u[i],v[i]));
        }
        span=depth;
    }
    /** Two arrays per row, addressed only after release. Words are built
     * lazily, at most once per anchor; a failed materialization is not
     * final because one of the missing endpoints may still arrive. */
    final class Coordinates {
        final boolean[] disclosed,built;
        final byte[] inverse,permutation,back;
        final ReplayDatasetR27 data;
        int latest=-1,start;
        Coordinates(ReplayDatasetR27 d,int n){this(d,n,false);}
        Coordinates(ReplayDatasetR27 d,int n,boolean inverseOnly){
            data=d;disclosed=new boolean[n];inverse=new byte[n*K];
            int words=inverseOnly?0:n;
            built=new boolean[words];permutation=new byte[words*K];back=new byte[words*K];
        }
        // Read-only formation view. The inverse table is shared; the
        // word cache belongs to one expression and chronological reader.
        Coordinates(Coordinates c){
            data=c.data;disclosed=c.disclosed;inverse=c.inverse;
            int n=disclosed.length;
            built=new boolean[n];permutation=new byte[n*K];back=new byte[n*K];
        }
        void clear(int t){latest=-1;start=t;}
        void release(int i){
            require(i>=start&&!disclosed[i]);
            int[] row=data.draws[i];int seen=0;
            for(int k=0;k<K;k++){
                int digit=row[k]-1;
                require(digit>=0&&digit<K);seen|=1<<digit;inverse[K*i+digit]=(byte)k;
            }
            require(seen==(1<<K)-1);
            disclosed[i]=true;latest=Math.max(latest,i);
        }
        boolean prepare(int a){
            require(built.length==disclosed.length);
            if(a-start<span||!disclosed[a])return false;
            if(built[a])return true;
            for(int j=0;j<length;j++)if(!disclosed[a-u[j]]||!disclosed[a-v[j]])return false;
            int mask=0;
            for(int k=0;k<K;k++){
                int slot=k;
                for(int j=0;j<length;j++){
                    int digit=data.draws[a-u[j]][slot]-1;
                    slot=inverse[(a-v[j])*K+digit];
                }
                permutation[a*K+k]=(byte)slot;
                back[a*K+slot]=(byte)k;
                mask|=1<<slot;
            }
            require(mask==(1<<K)-1);return built[a]=true;
        }
    }
}
