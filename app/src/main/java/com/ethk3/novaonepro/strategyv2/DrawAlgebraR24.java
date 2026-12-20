package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;

/**
 * Decompose the motion of ten distinct symbols, with the source order
 * as coordinate system. No numerical grouping of symbol IDs.
 *
 * Singles: P minus J/10. Unordered pairs: project the 45-edge action
 * away from its ten endpoint indicators. Ordered pairs: project the
 * oriented edge action away from the nine-dimensional gradient space.
 * These subspaces have dimensions 9, 35 and 36. Keeping the off-diagonal
 * convention is important: ordinary double centering would leave
 * spurious diagonal terms and could copy an endpoint into an interaction.
 */
final class DrawAlgebraR24 {
    static final int K=10,WIDTH=K*K,MAX_AGE=8,RAW=25,END=31;
    static final String ABI="R24_PERMUTATION_BONDS_1";
    static final String EVEN="bond_affinity",ODD="bond_flux";
    static boolean kind(String s){return EVEN.equals(s)||ODD.equals(s);}
    private DrawAlgebraR24(){}
    /**
     * Orthogonal projection of an arbitrary score/gradient in the ordinary
     * Euclidean norm. The skew part has zero row sums after removing the
     * potential (d_i-d_j)/10. For the symmetric part solve
     * (8 I + J)u=d and subtract the additive endpoint u_i+u_j.
     */
    static void project(double[] x,int offset,boolean odd,double[] row){
        if(offset<0||x.length-offset<WIDTH||row.length<K||x==row)throw new IllegalArgumentException("R24_BOND_SIZE");
        Arrays.fill(row,0);double sign=odd?-1:1;
        for(int i=0;i<K;i++){
            x[offset+i*K+i]=0;
            for(int j=i+1;j<K;j++){
                int a=offset+i*K+j,b=offset+j*K+i;
                double value=.5*(x[a]+sign*x[b]);
                x[a]=value;x[b]=sign*value;
                row[i]+=value;row[j]+=sign*value;
            }
        }
        if(odd){
            for(int i=0;i<K;i++)row[i]/=K;
        }else{
            double total=0;
            for(int i=0;i<K;i++)total+=row[i];
            double level=total/(2*(K-1));
            for(int i=0;i<K;i++)row[i]=(row[i]-level)/(K-2);
        }
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            int a=offset+i*K+j,b=offset+j*K+i;
            double value=x[a]-row[i]-sign*row[j];
            x[a]=value;x[b]=sign*value;
        }
    }
    static int[] identity(){
        int[] p=new int[K];for(int i=0;i<K;i++)p[i]=i;return p;
    }
    static void compose(int[] dest,int[] first,int[] second){
        if(dest==first||dest==second)throw new IllegalArgumentException("R24_BOND_ALIAS");
        for(int i=0;i<K;i++)dest[i]=second[first[i]];
    }
    // Squared-norm-normalised inner products of the three actions.
    // For the relative permutation only 1-cycles and 2-cycles can
    // fix a pair. A 2-cycle reverses the sign of an oriented edge.
    static final class Similarity {
        private final int[] inverse=new int[K],relative=new int[K];
        int singles,swaps;
        double linear,affinity,flux;
        void read(int[] a,int[] b){
            int f=0,g=0;
            for(int i=0;i<K;i++)inverse[a[i]]=i;
            for(int i=0;i<K;i++)if((relative[i]=inverse[b[i]])==i)f++;
            for(int i=0;i<K;i++)if(i<relative[i]&&relative[relative[i]]==i)g++;
            int pairs=f*(f-1)/2;
            singles=f;swaps=g;
            linear=(f-1)/9.;
            affinity=(pairs+g-f)/35.;
            flux=(pairs-g-f+1)/36.;
        }
    }
    /** Per-step scratch only. Never persist or reuse a path after a
     * different source or a gap. A late draw cannot stand in for a
     * different lag or be used before its recorded first sighting. */
    static final class Frame {
        final int[][] maps=new int[ALPHABET][K];
        private final int[] inverse=new int[K],a=new int[K],b=new int[K];
        private final Similarity same=new Similarity();
        int t,source,letters;
        long before;
        boolean load(ReplayDatasetR27 d,int t,int need){
            if(t<0||t>=d.size()||need<2||need>HISTORY)throw new IllegalArgumentException("R24_BOND_SCOPE");
            this.t=t;before=d.causal.before(t);source=-1;letters=0;
            if(t<need||!d.legacyIdentityR31&&before<=0)return false;
            int visible=0;
            long next=before;
            for(int i=t-1;i>=0&&t-i<MAX_AGE+need;i--){
                if(!d.consecutive(i+1,1))break;
                if(!d.legacyIdentityR31){
                    long at=d.causal.before(i);
                    if(at<=0||at>=next)break;
                    next=at;
                    if(!d.recordedDrawKnownByR341(i,before)){visible=0;continue;}
                }
                visible++;
                if(visible==need){source=i+need-1;break;}
            }
            if(source<0)return false;
            for(int j=0;j<need-1;j++){
                int[] x=d.draws[source-j],y=d.draws[source-j-1];
                for(int i=0;i<K;i++)inverse[y[i]-1]=i;
                int[] f=maps[letters++],r=maps[letters++];
                for(int i=0;i<K;i++){
                    int slot=inverse[x[i]-1];
                    f[i]=slot;r[slot]=i;
                }
            }
            return true;
        }
        boolean word(int code,int[] out){
            if(source<0||!valid(PATH,1,code))return false;
            for(int i=0;i<K;i++)out[i]=i;
            for(int c=code;c!=0;c>>>=3){
                int letter=c&7;
                if(letter>letters)return false;
                int[] m=maps[letter-1];
                for(int i=0;i<K;i++)out[i]=m[out[i]];
            }
            return true;
        }
        // Measures in the same range as the 0.10 reference of a single
        // slot. Expose signed agreement separately from predictive gain.
        private static double slot(double value){return (1+value)/K;}
        boolean coordinates(ReplayDatasetR27 d,int t,double[] result){
            if(!load(d,t,4))return false;
            same.read(maps[0],maps[2]);
            result[RAW]=slot(same.linear);
            result[RAW+1]=slot(same.affinity);
            result[RAW+2]=slot(same.flux);
            // A two-step movement vs. reversing the order (commutator)
            // and vs. the preceding two-step path (overlap).
            compose(a,maps[0],maps[2]);compose(b,maps[2],maps[0]);
            same.read(a,b);
            result[RAW+3]=slot(same.affinity);
            compose(b,maps[2],maps[4]);same.read(a,b);
            result[RAW+4]=slot(same.linear);
            result[RAW+5]=slot(same.flux);
            return true;
        }
        Map<String,Object> explain(ReplayDatasetR27 d){
            if(source<0)throw new IllegalStateException("R24_BOND_MISSING");
            var m=new LinkedHashMap<String,Object>();
            m.put("abi",ABI);m.put("issue",d.issues[t]);m.put("before",before);m.put("age",t-source);
            var rows=new java.util.ArrayList<Object>();var moves=new java.util.ArrayList<Object>();
            for(int j=0;j<=letters/2;j++){
                int i=source-j;
                rows.add(Arrays.asList(d.issues[i],d.ordinals[i],d.knownAtR31[i],d.draws[i].clone()));
                if(j>0)moves.add(maps[2*j-2].clone());
            }
            m.put("inputs",rows);m.put("newToOldZeroBased",moves);m.put("formal",false);
            return m;
        }
    }
}
