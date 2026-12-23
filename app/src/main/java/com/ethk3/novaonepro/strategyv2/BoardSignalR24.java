package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.WIDTH;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/** Which rows succeed conditional on how difficult the whole date was?
 * At prediction no success count is available. Rank by relative utilities.
 * At receipt condition on the size of the successful subset to eliminate
 * an arbitrary additive date effect. No fully successful or fully failed
 * board can train a row preference. This discriminative conditional model
 * is a readout of the original assignment, never a second probability map.
 */
final class BoardSignalR24 {
    static final String ABI="CONDITIONAL_SIGNAL_SET_1";
    static final int MARK=0x0a000000,H=4,WORK=12288;
    static boolean tagged(int gene){
        return (gene&MARK)==MARK&&BoardRoutingR24.enabled(gene);
    }
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return n!=null&&BoardPreferenceR24.OP.equals(n.op)&&n.ints.length==3&&tagged(n.ints[2])
                &&BoardPreferenceR24.validGene(n.ints[2]);
    }

    /** The same ordinal clock and the same top-three order as the serving
     * selector. Keep a standalone reference ring, unaltered by any swaps.
     * A second ring follows the actual submitted masses. A recommendation
     * never admits a row solely because the original cleared its threshold.
     */
    static final class Clock {
        final ScoreCalendarR24 dates=new ScoreCalendarR24();
        final double[] ring=new double[ReplayEvaluatorR27.QUANTILE_WINDOW],row=new double[K];
        final int[] order=new int[K];
        int head,n;
        boolean preview(long ordinal,double m){
            return dates.preview(ordinal,Math.min(1.,m),ring,head,n,.30);
        }
        boolean take(long ordinal,double m){
            m=Math.min(1.,m);
            boolean a=dates.decide(ordinal,m,ring,head,n,.30);
            ring[head]=m;head=(head+1)%ring.length;n=Math.min(n+1,ring.length);
            return a;
        }
        double mass(double[] map,int i){
            System.arraycopy(map,i*K,row,0,K);
            ReplayEvaluatorR27.top3(row,order);
            return row[order[0]]+row[order[1]]+row[order[2]];
        }
    }
    static final class Stamp {
        final double[] logits=new double[H*K];
        final int[] picks=new int[H];
        int time=-1,anchor,alternative,chosen,eligible;
        boolean reference,submitted;
        double[] design,siteBelief;
        double originalMass;
        byte reason;
    }

    /** Coefficient of u^k in product_j (1+u*exp(z_j)). Reverse the triangular
     * recursion to obtain all inclusion marginals at once. The count k
     * refers ONLY to the already opened receipt. No physical identifiers.
     */
    static final class Conditional {
        static final int D=K+1;
        final double[] left=new double[D*D],reverse=new double[D],exp=new double[K];
        final double[] marginal=new double[K];
        double score(double[] z,int off,int hits){
            return score(z,off,hits,(1<<K)-1);
        }
        double score(double[] z,int off,int hits,int scope){
            if(hits<0||hits>=(1<<K)||scope<0||scope>=(1<<K))throw new IllegalArgumentException("R24_SIGNAL_SET");
            // The scope is sealed before the draw. A structurally useful
            // row may contextualize a decision without being selectable.
            hits&=scope;
            int k=Integer.bitCount(hits),n=Integer.bitCount(scope);
            if(k==0||k==n){
                for(int i=0;i<K;i++)marginal[i]=(hits>>>i)&1;
                return 0.;
            }
            double win=0.,uniform=1.;
            for(int i=1;i<=k;i++)uniform*=((double)(n+1-i))/i;
            left[0]=1.;
            for(int i=0;i<K;i++){
                double v=z[off+i];
                if(!Double.isFinite(v)||Math.abs(v)>8.)throw new IllegalArgumentException("R24_SIGNAL_LOGIT");
                double e=exp[i]=((scope>>>i)&1)==0?0.:StrictMath.exp(v);
                if(((hits>>>i)&1)!=0)win+=v;
                int r=D*i;
                left[r+D]=1.;
                for(int j=1;j<=k;j++)left[r+D+j]=left[r+j]+e*left[r+j-1];
            }
            double normal=left[D*K+k];
            Arrays.fill(reverse,0.);reverse[k]=1./normal;
            for(int i=K-1;i>=0;i--){
                double g=0.;
                for(int j=1;j<=k;j++){
                    // Low to high: reverse[j] has not been advanced yet.
                    double u=exp[i]*reverse[j];
                    g+=left[D*i+j-1]*u;reverse[j-1]+=u;
                }
                marginal[i]=g;
            }
            return win+StrictMath.log(uniform/normal);
        }
    }
    /** Discounted adaptive gradient of the log conditional likelihood.
     * Every comparison is evaluated on its own sealed proposal, including
     * the ones denied a switch. Keep online evidence for the ranking,
     * the outcome of a single switch, and reversals on short horizons.
     */
    static final class Scale {
        final double[] w=new double[WIDTH],squares=new double[WIDTH];
        final double logKeep;
        int last=-1;
        double positive,negative,evidence,mass;
        Scale(int span){logKeep=StrictMath.log(.5)/span;}
        void age(int t){
            if(last==t)return;
            if(t<last)throw new IllegalStateException("R24_SIGNAL_CLOCK");
            double f=last<0?1.:StrictMath.exp(logKeep*(t-last));last=t;
            positive*=f;negative*=f;evidence*=f;mass*=f;
            for(int j=0;j<WIDTH;j++){w[j]*=f;squares[j]*=f;}
        }
        int issue(int t,double[] x,Stamp s,int h,double[] utility){
            age(t);
            for(int i=0;i<K;i++){
                double score=0.;
                for(int j=0;j<WIDTH;j++)score+=w[j]*x[j*K+i];
                double u=s.logits[K*h+i]=Math.max(-8.,Math.min(8.,score));
                utility[i]=(s.eligible&(1<<i))!=0?u:-100.;
            }
            return s.picks[h]=best(utility);
        }
        // Score the proposed exchange only on its original eligible set.
        // An optional second calculation fits the model from the entire
        // revealed assignment. Only the former may add decision evidence.
        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows){
            return update(t,x,s,h,hits,model,allRows,null);
        }
        double update(int t,double[] x,Stamp s,int h,int hits,Conditional model,boolean allRows,
                PermutationCreditR24 joint){
            age(t);
            double f=StrictMath.exp(logKeep*(t-s.time-1));
            int i=s.picks[h];
            if(s.reference&&i>=0&&i!=s.anchor){
                int delta=((hits>>>i)&1)-((hits>>>s.anchor)&1);
                if(delta>0)positive+=f;
                if(delta<0)negative+=f;
            }
            int scope=s.design!=null?s.eligible:(1<<K)-1;
            int eligibleHits=hits&scope;
            if(s.reference&&eligibleHits!=0&&eligibleHits!=scope){
                if(joint==null){
                    evidence+=f*model.score(s.logits,h*K,eligibleHits,scope);mass+=f;
                }else if(joint.eligible.informative>0){
                    // The action calendar is frozen. All-site training can never add
                    // evidence from an ineligible position to this exchange.
                    evidence+=f*joint.eligible.gain[h];mass+=f;
                }
            }else if(!allRows)return 0.;
            double full=0.;
            if(allRows){
                if(hits==0||hits==(1<<K)-1)return 0.;
                if(joint!=null&&joint.full.informative==0)return 0.;
                full=joint==null?model.score(s.logits,h*K,hits):joint.full.gain[h];
            }else hits=eligibleHits;
            for(int j=0;j<WIDTH;j++){
                double g=0.;
                for(int k=0;k<K;k++)g+=x[j*K+k]*(joint==null?
                        ((hits>>>k)&1)-model.marginal[k]:joint.full.gradient[h*K+k]);
                squares[j]+=f*g*g;
                w[j]+=f*g/StrictMath.sqrt(WIDTH*(1.+squares[j]));
            }
            return full;
        }
        double support(){
            if(evidence<=0.||positive<=negative||positive+negative<1.)return 0.;
            return (positive-negative)/(2.+positive+negative)*
                    Math.min(1.,evidence/StrictMath.sqrt(mass+1.));
        }
    }

    final Clock original=new Clock(),submitted=new Clock();
    final Scale[] scales=new Scale[H];
    final double[] vote=new double[K],utility=new double[K],masses=new double[K];
    final Conditional conditional=new Conditional();
    int signals,switches,settled;
    final boolean allRows;
    final SiteContrastR24.Confidence confidence;
    final PermutationCreditR24 permutations;
    int completeFits;
    BoardSignalR24(){this(false);}
    BoardSignalR24(boolean whole){this(whole,false);}
    BoardSignalR24(boolean whole,boolean credit){
        if(credit&&!whole)throw new IllegalArgumentException("R24_CREDIT_SCOPE");
        permutations=credit?new PermutationCreditR24():null;
        allRows=whole;
        confidence=whole?new SiteContrastR24.Confidence():null;
        for(int j=0;j<H;j++)scales[j]=new Scale(SPANS[j]);
    }
    private void learningOnly(int issued,double[] x,Stamp s){
        if(!allRows)return;
        if(s.reference||s.eligible!=0||s.design!=x||x==null)throw new IllegalStateException("R24_SIGNAL_SCOPE");
        for(int h=0;h<H;h++){
            if(scales[h].issue(issued,x,s,h,utility)>=0)throw new IllegalStateException("R24_SIGNAL_NO_ACT");
        }
    }
    void predict(Ticket q,long ordinal,double[] p,double[] x,double[] rank){
        predict(q,ordinal,p,x,rank,false);
    }
    void predict(Ticket q,long ordinal,double[] p,double[] x,double[] rank,boolean matched){
        if(q.signal==null)q.signal=new Stamp();
        Stamp s=q.signal;
        if(s.time>=0)throw new IllegalStateException("R24_SIGNAL_REUSE");
        s.time=q.issued;s.reference=false;s.submitted=false;s.eligible=0;s.reason=0;
        s.anchor=s.chosen=best(rank);s.alternative=-1;
        Arrays.fill(s.picks,-1);
        if(allRows){
            if(s.siteBelief==null)s.siteBelief=new double[H+1];
            confidence.freeze(q.issued,s.siteBelief);
        }
        if(s.anchor<0){learningOnly(q.issued,x,s);return;}
        double first=masses[s.anchor]=original.mass(p,s.anchor);
        s.originalMass=first;
        s.reference=original.preview(ordinal,first);
        var comparison=matched?original:submitted;
        if(s.reference&&comparison.preview(ordinal,first)){
            for(int i=0;i<K;i++){
                if(i!=s.anchor)masses[i]=original.mass(p,i);
                if(comparison.preview(ordinal,masses[i]))s.eligible|=1<<i;
            }
        }
        original.take(ordinal,first);
        if(!s.reference)learningOnly(q.issued,x,s);
        Arrays.fill(vote,0.);
        if(s.reference){
            // Predict from the whole field. On matched trials score only
            // alternatives that qualify against the same calendar.
            for(int h=0;h<H;h++){
                int i=scales[h].issue(q.issued,x,s,h,utility);
                if(i>=0)vote[i]+=scales[h].support()*(allRows?SiteContrastR24.Confidence.reliability(s.siteBelief,h):1.);
            }
            int pick=s.alternative=best(vote);
            boolean fast=false,slow=false;
            for(int h=0;h<H;h++)if(pick>=0&&s.picks[h]==pick&&scales[h].support()>0.&&
                    (!allRows||SiteContrastR24.Confidence.reliability(s.siteBelief,h)>0.)){
                if(h<2)fast=true;else slow=true;
            }
            s.reason=(byte)(Integer.bitCount(s.eligible)<2?1:signals<24?2:pick==s.anchor?3:4);
            if(pick>=0&&pick!=s.anchor&&fast&&slow&&signals>=24&&rank[pick]>-2.+1.e-10){
                // Exit on short-term reversal, including when long horizons
                // have a much larger total of previous positive outcomes.
                var shortRun=scales[0];
                if(shortRun.negative<=shortRun.positive){
                    double debit=rank[s.anchor]-rank[pick]+vote[pick]/K;
                    for(int i=0;i<K;i++)if(i!=pick)rank[i]=Math.max(-2.,rank[i]-debit);
                    if(best(rank)!=pick)throw new IllegalStateException("R24_SIGNAL_TIE");
                    s.chosen=pick;s.reason=5;switches++;
                }
            }
        }
        s.submitted=matched?s.reference:submitted.take(ordinal,masses[s.chosen]);
        if(s.chosen!=s.anchor&&(!s.reference||!s.submitted||((s.eligible>>>s.chosen)&1)==0))
            throw new IllegalStateException("R24_SIGNAL_CLOCK_MISMATCH");
    }
    void settle(Ticket q,int hits,int t){settle(q,hits,t,null);}
    void settle(Ticket q,int hits,int t,int[] y){
        var s=q.signal;
        if(s==null||s.time!=q.issued||t<=s.time)throw new IllegalStateException("R24_SIGNAL_RECEIPT");
        if(permutations!=null)permutations.reveal(q,y,hits);
        if(s.reference||allRows){
            for(int h=0;h<H;h++){
                double full=scales[h].update(t,s.design==null?q.duel.x:s.design,s,h,hits,conditional,allRows,permutations);
                if(allRows)confidence.logGain[h]=full;
            }
            if(s.reference&&(s.design==null||Integer.bitCount(s.eligible)>=2)&&
                    (permutations==null||permutations.eligible.informative>0))signals++;
            if(allRows&&hits!=0&&hits!=(1<<K)-1&&(permutations==null||permutations.full.informative>0)){
                confidence.observe(t,s.time,s.siteBelief);
                completeFits++;
            }
        }
        s.time=-1;settled++;
    }
}
