package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

/**
 * Fit the syntax of a transport program from the legal fitting prefix.
 * The first chronological slice identifies a remapping for each atom
 * in the current expansion. The second slice measures predictive
 * information over ENTIRE permutations under that frozen remapping.
 * These are training diagnostics only. The selector and K3 are not
 * constructed here. The tail of TRAIN and all SELECT rows are untouched.
 */
final class MotionInductionR24 {
    static final int BYTES=1024*1024;
    static final int MIN=2*K;
    static final class Program {
        final String law;
        final int a,b;
        Program(String op,int left,int right){
            check(valid(op,left,right));
            law=op;a=left;b=right;
        }
        int degree(){return length(a)+length(b);}
        String wire(){return law+":"+a+":"+b;}
        PolicyAstR27.Node ast(){return PolicyAstR27.leaf(law,a,b);}
        Program extend(boolean front,int letter){
            int x=a,y=b;
            if(outer()){
                // A free endpoint switches side after each insertion.
                // Re-split the actual chain into canonical halves.
                int size=degree();
                if(size>=2*LETTERS)return null;
                long word=(long)a|((long)b<<(7*length(a)));
                word=front?(word<<7)|letter:word|((long)letter<<(7*size));
                int boundary=7*((size+2)/2);
                x=(int)(word&((1L<<boundary)-1));y=(int)(word>>>boundary);
            }else if(front){
                if(length(a)==LETTERS)return null;
                x=(a<<7)|letter;
            }else{
                if(length(b)==LETTERS)return null;
                y=push(b,letter);
            }
            return valid(law,x,y)?new Program(law,x,y):null;
        }
        boolean outer(){return OUTER.equals(law);}
    }
    // A single byte identifies a position. A row is decoded only
    // after its evidence deadline has been checked. Even a decoded
    // movement cannot enter a feature before BOTH endpoints were
    // visible within the same segment at that issue.
    static final class Tape {
        private final byte[] forward,reverse;
        private final int[] first;
        private final boolean[] usable;
        private final long[] released;
        private final ReplayDatasetR27 d;
        final int begin,mid,stop;
        int fitting,checking;
        Tape(ReplayDatasetR27 d,int from,int end,int[][] labels){
            check(from>=0&&from<end&&end<=d.size()&&end<=RemapTensorR24.LIMIT
                    &&labels==d.draws&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
            this.d=d;begin=from;mid=from+(end-from)/2;stop=end;
            forward=new byte[K*end];reverse=new byte[K*end];first=new int[end];
            usable=new boolean[end];released=new long[end];Arrays.fill(released,Long.MAX_VALUE);
            var clock=new OrbitSpectrumR24.Clock(d);
            int[] p=new int[K],q=new int[K];
            for(int t=0;t<end;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                clock.advance(t);first[t]=clock.first;
                if(t==0||clock.first==t)continue;
                long at=d.causal.before(end),before=d.causal.before(t<mid?mid:end);
                if(!d.legacyIdentityR31&&(!d.recordedDrawKnownByR341(t,at)||!d.recordedDrawKnownByR341(t-1,at)))continue;
                released[t]=d.legacyIdentityR31?0L:Math.max(d.knownAtR31[t-1],d.knownAtR31[t]);
                move(labels[t],labels[t-1],p,q);
                for(int i=0;i<K;i++){
                    forward[t*K+i]=(byte)p[i];reverse[t*K+p[i]]=(byte)i;
                }
                if(t<from||!clock.visible(t-1)||!d.causal.label(t)||!d.legacyIdentityR31&&released[t]>before)continue;
                usable[t]=true;
                if(t<mid)fitting++;else checking++;
            }
        }
        boolean apply(int t,int word,int[] result){
            identity(result);
            for(int w=word;w!=0;w>>>=7){
                int c=w&127,at=t-lag(c);
                if(at<=first[t]||released[at]==Long.MAX_VALUE
                        ||!d.legacyIdentityR31&&released[at]>d.causal.before(t))return false;
                var map=(c&64)==0?forward:reverse;
                for(int i=0;i<K;i++)result[i]=map[at*K+result[i]];
            }
            return true;
        }
        boolean load(int t,Program program,Frame f,int[] y){
            if(!usable[t]||!apply(t,program.a,f.a)||!apply(t,program.b,f.b))return false;
            f.complete();
            for(int i=0;i<K;i++)y[i]=forward[t*K+i];
            return true;
        }
    }
    static final class Result {
        final Program program;
        final int target,fit,review;
        final double information,stability;
        final double[] contributions;
        Result(Program p,double[] evidence,int fit,int review,double energy,int calendar){
            program=p;this.fit=fit;this.review=review;
            int top=0;double q=0;
            for(int k=0;k<K;k++){
                if(evidence[k]>evidence[top])top=k;
                q+=evidence[k]/K;
            }
            target=top+1;contributions=evidence.clone();
            information=q;
            // The same calendar is used for all letters. A missing
            // operation earns no evidence. Penalty is the Euclidean
            // norm of whole-issue contributions, not ten replicates.
            stability=(q-StrictMath.sqrt(energy))/calendar;
            if(!Double.isFinite(stability))throw new IllegalStateException("R24_MOTION_INFORMATION");
        }
    }
    final Tape tape;
    final boolean outer;
    final RemapTensorR24 fit;
    final Frame input=new Frame();
    final int[] output=new int[K];
    final double[] evidence=new double[K];
    final List<Object> ledger=new ArrayList<>();
    int tested,eligible;
    Result best;
    MotionInductionR24(Tape data,String law){
        check(kind(law));tape=data;outer=OUTER.equals(law);
        fit=new RemapTensorR24(outer,true,true,true);
    }
    Result assess(Program p){
        check(p.outer()==outer);tested++;
        fit.clear();
        for(int t=tape.begin;t<tape.mid;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(tape.load(t,p,input,output))fit.observe(input,output);
        }
        if(fit.n<MIN){ledger.add(Arrays.asList(p.wire(),fit.n,0));return null;}
        fit.refit();
        int review=0;
        double energy=0.;
        Arrays.fill(evidence,0.);
        for(int t=tape.mid;t<tape.stop;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(!tape.load(t,p,input,output))continue;
            double change=0.;
            for(int i=0;i<K;i++){
                double ll=StrictMath.log(K*fit.probability(input,i,output[i]));
                evidence[i]+=ll;change+=ll/K;
            }
            energy+=change*change;review++;
        }
        if(review<MIN){ledger.add(Arrays.asList(p.wire(),fit.n,review));return null;}
        eligible++;
        var r=new Result(p,evidence,fit.n,review,energy,tape.stop-tape.mid);
        ledger.add(Arrays.asList(p.wire(),fit.n,review,r.target,Double.toHexString(r.information),
                Double.toHexString(r.stability),fit.edits));
        if(best==null||r.stability>best.stability||r.stability==best.stability&&review>best.review)best=r;
        return r;
    }
    // Induce the next instruction only. The search is linear in the
    // lag dictionary, never Cartesian in the word length. Orientations
    // of the opening pair rotate. Subsequent letters are estimated
    // conditional on the complete preceding chain. No thresholds,
    // K3 return, draw names, parity or history winners are scanned.
    void expand(Program parent,boolean front,int phase){
        check(phase>=0&&phase<8&&best==null&&tested==0);
        if(tape.fitting<MIN||tape.checking<MIN)return;
        String law=outer?OUTER:INNER;
        if(parent!=null){
            check(parent.outer()==outer&&parent.degree()<2*LETTERS);
            if(!outer&&length(front?parent.a:parent.b)==LETTERS)front=!front;
        }
        for(int c=1;c<=MASK&&lag(c)<tape.mid-tape.begin;c++){
            if(!valid(c))break;
            if(parent==null){
                int next=(phase&4)==0?c+1:c+2;
                if(next>MASK||!valid(next))break;
                // Compare inverse and direct orientations for each
                // coupling, with both sides reversed on the next visit.
                int first=(phase&1)==0?c:next,second=(phase&1)==0?next:c;
                if((phase&2)!=0)first|=64;
                assess(new Program(law,first,second));
                assess(new Program(law,first,second|64));
            }else{
                for(int letter=c;letter<128;letter+=64){
                    var p=parent.extend(front,letter);
                    if(p!=null)assess(p);
                }
            }
        }
    }
    Map<String,Object> receipt(){
        var r=new LinkedHashMap<String,Object>();
        r.put("from",tape.begin);r.put("mid",tape.mid);r.put("to",tape.stop);
        r.put("fitting",tape.fitting);r.put("checking",tape.checking);
        r.put("examined",tested);r.put("identified",eligible);
        r.put("dictionary",StatsR27.sha256(JsonR27.write(ledger)));
        if(best!=null){
            r.put("form",best.program.wire());r.put("fit",best.fit);r.put("review",best.review);
            r.put("target",best.target);r.put("byPosition",best.contributions.clone());
            r.put("joint",best.information);r.put("penalized",best.stability);
        }
        return r;
    }
}
