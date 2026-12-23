package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.Basis;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** One intervention only. Recover the entire incumbent (including any
 * fitted role selector) from the executable. The original score and not
 * the proposed substitute enters the ordinal ring. Both rows still have
 * to clear that ring. A changed result cannot perturb tomorrow's clock.
 */
final class BoardMatchedR24 {
    static final String ABI="SAME_ISSUE_EXCHANGE_1";
    // Disjoint two-bit opcode and two-bit indicator for a plain parent.
    // Existing preference codes occupy only the low 25 bits here.
    static final int MARK=0x60000000,PLAIN=0x18000000,RAW=0x01ffffff;
    static boolean marked(int g){return (g&MARK)==MARK;}
    static boolean plain(int g){return (g&PLAIN)==PLAIN;}
    static int parentGene(int g){return (g&RAW)&~PermutationCreditR24.FLAG;}
    static boolean valid(int g){
        if(!marked(g)||g<0)return false;
        if(PermutationCreditR24.tagged(g))g^=PermutationCreditR24.FLAG;
        if(SiteContrastR24.enabled(g))g^=SiteContrastR24.FLAG;
        if(plain(g))return g==(MARK|PLAIN|(g&255))&&BoardPreferenceR24.registered(g&255);
        return g==(MARK|(g&RAW))&&BoardPreferenceR24.validGene(g&RAW);
    }
    static boolean root(Node n){
        return n!=null&&BoardPreferenceR24.OP.equals(n.op)&&n.ints.length==3&&marked(n.ints[2]);
    }
    static boolean member(Node n){
        if(BoardBlendR24.blend(n))return root(BoardBlendR24.arm(n,0))||root(BoardBlendR24.arm(n,1));
        return root(n)&&valid(n.ints[2]);
    }
    static boolean supported(PolicySpecR27 p){
        return p!=null&&BoardProgramR24.root(p)&&BoardProgramR24.contract(p)&&
                p.rule==PolicySpecR27.Rule.SCORE_QUANTILE&&!BoardBlendR24.blend(p.ast)&&
                !root(p.ast)&&!BoardSignalR24.member(p.ast);
    }
    static Node offer(PolicySpecR27 p){return offer(p,false);}
    static Node offer(PolicySpecR27 p,boolean centered){return offer(p,centered,false);}
    static Node offer(PolicySpecR27 p,boolean centered,boolean permutations){
        if(permutations&&!centered)throw new IllegalArgumentException("R24_CREDIT_BASE");
        if(!supported(p))throw new IllegalArgumentException("R24_NOT_MATCHED_PARENT");
        Node n=p.ast;
        int g=BoardPreferenceR24.OP.equals(n.op)?n.ints[2]:PLAIN|BoardPreferenceR24.index(n.op);
        if(centered)g|=SiteContrastR24.FLAG;
        if(permutations)g|=PermutationCreditR24.FLAG;
        Node out=leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],MARK|g);
        if(!valid(MARK|g)||!restore(out).equals(n))throw new IllegalArgumentException("R24_MATCHED_PARENT");
        return out;
    }
    static Node restore(Node n){
        if(!root(n)||!valid(n.ints[2]))throw new IllegalArgumentException("R24_MATCHED_IDENTITY");
        int g=n.ints[2];
        return plain(g)?leaf(BoardPreferenceR24.provider(g&255),n.ints[0],n.ints[1]):
                leaf(BoardPreferenceR24.OP,n.ints[0],n.ints[1],parentGene(g));
    }
    static String formula(int g){
        if(!valid(g))throw new IllegalArgumentException("R24_MATCHED_GENE");
        String title=PermutationCreditR24.tagged(g)?"十位换位 · 三位置合法分配":SiteContrastR24.enabled(g)?"同日换位 · 四窗位置偏差与跨位交换":"同日换位 · 互换压力与两步传导";
        return title+(plain(g)?"":" · 保留"+BoardPreferenceR24.formula(parentGene(g)));
    }

    final SiteContrastR24 centered;
    BoardMatchedR24(){this(false);}
    BoardMatchedR24(boolean use){this(use,false);}
    BoardMatchedR24(boolean use,boolean permutations){
        centered=use?new SiteContrastR24():null;
        model=new BoardSignalR24(use,permutations);
    }
    final BoardSignalR24 model;
    final double[] edges=new double[CELL],next=new double[CELL],frontier=new double[K];
    // Probability that row i requests a value claimed by j, contrasted
    // with the reverse request. Compose that signed flow with itself
    // BEFORE comparing it with the parent's selected site. This uses
    // all 90 directed edges; equal single-row marginals do not imply
    // identical features. No physical position or value is a coefficient.
    void features(Ticket q,double[] p,int base,double[] x){
        Arrays.fill(x,0.);
        for(int i=0;i<K;i++){
            int row=i*K,mask=q.masks[i];
            double in=1.,out=0.;
            for(int k=0;k<K;k++){
                if(((mask>>>k)&1)==1)in=Math.min(in,p[row+k]);
                else out=Math.max(out,p[row+k]);
            }
            frontier[i]=in-out;
            for(int j=0;j<K;j++){
                if(i==j){edges[row+j]=0.;continue;}
                int shared=mask&q.masks[j];
                // Compare exclusive claims. Intersection pressure and the
                // degree of competition are recorded along different axes.
                double a=mass(p,row,q.masks[j]^shared),b=mass(p,K*j,mask^shared);
                edges[row+j]=a-b;
                x[2*K+i]+=a+b;
                x[3*K+i]+=Integer.bitCount(shared);
            }
        }
        for(int i=0;i<K;i++){
            for(int j=0;j<K;j++){
                double walk=0.;
                for(int k=0;k<K;k++)walk+=edges[i*K+k]*edges[k*K+j];
                next[i*K+j]=walk;
            }
            x[i]=q.mass[i];x[K+i]=frontier[i];
            // Exclude the trivial return walk. Reversing every edge flips
            // the direct term and preserves the two-step term.
            for(int j=0;j<K;j++)if(j!=i){
                x[4*K+i]+=edges[i*K+j]*(q.mass[j]-q.mass[base]);
                x[5*K+i]+=next[i*K+j]*(frontier[j]-frontier[base]);
            }
        }
        for(int a=0;a<BoardPreferenceR24.WIDTH;a++)Basis.normalize(x,K*a);
    }
    void predict(Ticket q,double[] p,double[] rank,long ordinal){
        if(q.signal==null)q.signal=new BoardSignalR24.Stamp();
        var s=q.signal;
        if(s.design==null)s.design=new double[BoardPreferenceR24.WIDTH*K];
        int i=best(rank);
        if(centered!=null)centered.features(ordinal,q.masks,p,q.mass,s.design);
        else if(i>=0)features(q,p,i,s.design);
        model.predict(q,ordinal,p,s.design,rank,true);
    }
    void settle(Ticket q,int[] y,int t){
        if(q.masks[0]==0||q.signal==null)return;
        int seen=0;
        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(y[i]-1)))!=0)seen|=1<<i;
        model.settle(q,seen,t,y);
    }
    static boolean choose(ReplayEvaluatorR27.SelectorStateR31 selector,long ordinal,double[] row,double mass,
                          double original){
        if(selector.spec.rule!=PolicySpecR27.Rule.SCORE_QUANTILE||selector.calendar==null||
                !Double.isFinite(original)||original<.3-1.e-12||original>1.+1.e-12||
                !Double.isFinite(mass)||mass<.3-1.e-12||mass>1.+1.e-12)
            throw new IllegalArgumentException("R24_MATCHED_SCORE");
        // Independent guard at the actual selector. This also applies on
        // cache hits and resumptions. A failed physical point-in-time check
        // cannot release a substitute by way of the diagnostic model.
        boolean own=selector.calendar.preview(ordinal,Math.min(1.,mass),
                selector.ring,selector.head,selector.filled,selector.spec.rate);
        boolean anchor=selector.step(ordinal,original,row);
        return anchor&&own;
    }
}
