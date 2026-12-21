package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Program over earlier assignments. All labels are opaque. A positive
 * letter d follows the matching from t-d back to t-d-1. A negative
 * letter follows its inverse. The two words meet at a learned linear
 * transformation (INNER) or between two such transformations (OUTER).
 * The digits of the encoded word are instructions, never draw numbers.
 */
final class MotionWordR24 {
    static final String OUTER="remap_outer",INNER="remap_inner",ABI="R24_POSITION_REMAP_1";
    static final int K=10,CELLS=100,LETTERS=4,RADIX=128,MASK=63;
    static boolean kind(String op){return OUTER.equals(op)||INNER.equals(op);}
    static boolean present(Node node){
        if(kind(node.op))return true;
        for(Node kid:node.kids)if(present(kid))return true;
        return false;
    }
    static void check(boolean ok){if(!ok)throw new IllegalArgumentException("R24_MOTION_WORD");}
    static void identity(int[] a){for(int k=0;k<K;k++)a[k]=k;}
    static void invert(int[] a,int[] b){
        int mask=0;
        for(int k=0;k<K;k++){
            int j=a[k];
            check(j>=0&&j<K&&(mask&(1<<j))==0);
            mask|=1<<j;b[j]=k;
        }
    }
    // Unit resolution near the forecast. Farther from the origin
    // retain four distinct phases in every dyadic octave.
    static int lag(int letter){
        int i=letter&MASK;
        check(i>0&&letter>0&&letter<RADIX);
        if(i<=16)return i;
        int j=i-17;
        return (5+(j&3))<<(2+j/4);
    }
    static int length(int w){return (32-Integer.numberOfLeadingZeros(w)+6)/7;}
    static int last(int w){return w>>>((length(w)-1)*7);}
    static int push(int w,int letter){
        check(w>=0&&length(w)<LETTERS&&letter>0&&letter<RADIX&&(letter&MASK)!=0);
        return w|(letter<<(7*length(w)));
    }
    static boolean valid(int word){
        if(word<=0||length(word)>LETTERS)return false;
        int previous=0;
        for(;word!=0;word>>>=7){
            int c=word&127;
            if((c&MASK)==0||lag(c)>=10000||(previous^c)==64)return false;
            previous=c;
        }
        return true;
    }
    static boolean valid(String op,int left,int right){
        if(!kind(op)||!valid(left)||!valid(right))return false;
        // OUTER has no marked internal juncture. A unique balanced
        // encoding prevents aliases of the same executable sequence.
        if(OUTER.equals(op)){
            int extra=length(left)-length(right);
            if(extra<0||extra>1||(last(left)^(right&127))==64)return false;
        }
        return true;
    }
    static boolean valid(Node n){
        return n.leaf()&&n.ints.length==2&&valid(n.op,n.ints[0],n.ints[1]);
    }
    static String text(int a,int b,boolean shape){
        var s=new StringBuilder();
        int[] aliases=new int[64];int count=0;
        for(int word:new int[]{a,b}){
            if(s.length()>0)s.append('|');
            for(int w=word;w!=0;w>>>=7){
                int c=w&127,index=c&MASK;
                if(aliases[index]==0)aliases[index]=++count;
                if(w!=word)s.append(',');
                s.append((c&64)==0?'+':'-').append(shape?aliases[index]:lag(c));
            }
        }
        return s.toString();
    }
    static String describe(Node n){
        return (OUTER.equals(n.op)?"双端位置配准":"路径内位置配准")+"（"+text(n.ints[0],n.ints[1],false)+"）";
    }
    static void order(int[] draw,int[] inverse){
        int mask=0;
        check(draw.length==K);
        for(int k=0;k<K;k++){
            int x=draw[k]-1;
            check(x>=0&&x<K&&(mask&(1<<x))==0);
            mask|=1<<x;inverse[x]=k;
        }
    }
    static void move(int[] from,int[] to,int[] map,int[] temp){
        order(to,temp);
        for(int k=0;k<K;k++)map[k]=temp[from[k]-1];
    }
    static final class Scratch {
        final int[] x=new int[K],z=new int[K];
        private boolean run(OrbitSpectrumR24.Clock clock,int w,int[] out){
            identity(out);
            for(;w!=0;w>>>=7){
                int c=w&127,r=clock.t-lag(c);
                if(!clock.visible(r)||!clock.visible(r-1))return false;
                int[][] d=clock.d.draws;
                if((c&64)==0)move(d[r],d[r-1],x,z);
                else move(d[r-1],d[r],x,z);
                for(int k=0;k<K;k++)out[k]=x[out[k]];
            }
            return true;
        }
    }
    static final class Frame {
        final int[] prior=new int[K],a=new int[K],b=new int[K],inv=new int[K],chain=new int[K];
        boolean read(OrbitSpectrumR24.Clock clock,int first,int second,Scratch work){
            if(!clock.visible(clock.t-1)||!work.run(clock,first,a)||!work.run(clock,second,b))return false;
            order(clock.d.draws[clock.t-1],prior);
            complete();return true;
        }
        void complete(){
            invert(b,inv);
            for(int j=0;j<K;j++)chain[j]=b[a[j]];
        }
        void response(int[] draw,int[] out){
            int mask=0;
            if(draw.length!=K)throw new IllegalArgumentException("R24_DRAW_LENGTH");
            for(int j=0;j<K;j++){
                int x=draw[j]-1;
                check(x>=0&&x<K&&(mask&(1<<x))==0);
                mask|=1<<x;out[j]=prior[x];
            }
        }
    }
    private MotionWordR24(){}
}
