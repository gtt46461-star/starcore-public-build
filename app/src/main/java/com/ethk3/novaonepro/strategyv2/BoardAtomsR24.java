package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.AtomRollingR24;
import java.util.*;

/**
 * Conditional incremental value of a tool on a full permutation. The
 * reference learns the transport between consecutive permutations. It
 * supplies the same ten slates to both arms of every ablation. There is
 * no re-ranking after opening and no official action in this measurement.
 */
final class BoardAtomsR24 {
    static final String ABI="R24_TEN_POSITION_ATOM_TRANSFER_1";
    final ReplayDatasetR27 d;
    final SplitR27 split;
    final AtomRollingR24 reader;
    final BoardFieldR24.Stream reference;
    final int[] eligible=AtomReplayR27.eligible();
    final Fit[] state=new Fit[AtomReplayR27.ATOMS];
    final double[][] gains;
    final boolean[][] available;
    final int[] outcomes;
    final byte[][] inputs;
    final PriorityQueue<Frozen> due=new PriorityQueue<>(Comparator.comparingLong((Frozen f)->f.due).thenComparingInt(f->f.t));
    int next,submitted,settled;
    private BoardFieldR24.Ticket open;
    private int issuing=-1;
    BoardAtomsR24(ReplayDatasetR27 data,SplitR27 sp){
        d=data;split=sp;reader=new AtomRollingR24(d);
        reference=new BoardFieldR24.Stream(PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,0,0),d);
        for(int a:eligible)state[a]=new Fit();
        gains=new double[sp.selectTo][];available=new boolean[sp.selectTo][];
        outcomes=new int[sp.selectTo];inputs=new byte[sp.selectTo][];
    }
    // A centered tool value and its spillover from contested numbers are
    // separate regressors. Solve a regularized 2x2 information matrix.
    static final class Fit {
        double xx=1.,xz,zz=1.,xy,zy;
        double energy=1.,response,baseline;
        int rows;
        // A common change across all ten sites vanishes on centering.
        // Its innovation is orthogonal to both centered spatial vectors.
        double innovation(double mean){return rows>0?mean-baseline:0.;}
        void settleMean(double mean,double dx,double residual){
            energy+=dx*dx;response+=dx*residual;
            baseline+=(mean-baseline)/Math.min(++rows,100.);
        }
        void predict(double[] v,int o,double drift){
            double det=xx*zz-xz*xz;
            if(!(det>0))throw new IllegalStateException("R24_ATOM_GRAM");
            double a=(xy*zz-zy*xz)/det,b=(zy*xx-xy*xz)/det;
            for(int p=0;p<10;p++)v[o+20+p]=a*v[o+p]+b*v[o+10+p]+(response/energy)*drift;
        }
        void add(double x,double z,double residual){
            // Ten positions together have the weight of one issue.
            xx+=x*x/10.;xz+=x*z/10.;zz+=z*z/10.;
            xy+=x*residual/10.;zy+=z*residual/10.;
        }
    }
    static double[] pressure(int[] masks){
        double[] a=new double[100];
        // Center the intersection of two 3-of-10 membership vectors.
        // Shared candidates compete for assignment to distinct positions.
        for(int i=0;i<10;i++)for(int j=0;j<i;j++){
            double common=(Integer.bitCount(masks[i]&masks[j])-.9)/2.1;
            a[i*10+j]=a[j*10+i]=common;
        }
        return a;
    }
    static final class Frozen {
        final int t;
        final long due;
        final int[] masks;
        final double[] p,x,meanAtIssue,drift;
        final boolean[] valid=new boolean[AtomReplayR27.ATOMS];
        Frozen(int row,long at,BoardFieldR24.Ticket q,AtomReplayR27.Frame f,int[] ids,Fit[] state){
            t=row;due=at;masks=q.masks.clone();p=q.mass.clone();x=new double[30*ids.length];
            double[] a=pressure(masks);meanAtIssue=new double[ids.length];drift=new double[ids.length];
            for(int k=0;k<ids.length;k++){
                int id=ids[k],o=k*30;
                double mean=0.;boolean all=true;
                for(int i=0;i<10;i++){
                    if(f.position[i]!=i+1||!f.present[i][id]||!Double.isFinite(f.values[i][id])){all=false;break;}
                    mean+=(x[o+i]=f.values[i][id])*.1;
                }
                if(!all)continue;
                valid[id]=true;
                for(int i=0;i<10;i++)x[o+i]-=mean;
                double avg=0.;
                for(int i=0;i<10;i++){
                    double z=0.;
                    for(int j=0;j<10;j++)z+=a[i*10+j]*x[o+j];
                    avg+=(x[o+i+10]=z/3.)*.1;
                }
                for(int i=0;i<10;i++)x[o+i+10]-=avg;
                meanAtIssue[k]=mean;
                drift[k]=state[id].innovation(mean);
                state[id].predict(x,o,drift[k]);
            }
        }
        byte[] digest(int[] ids){
            var b=java.nio.ByteBuffer.allocate(4+120+ids.length*(1+240+16));
            b.putInt(t);
            for(int j=0;j<10;j++)b.putInt(masks[j]).putDouble(p[j]);
            for(int k:ids)b.put((byte)(valid[k]?1:0));
            for(double value:x)b.putDouble(value);
            for(double value:meanAtIssue)b.putDouble(value);
            for(double value:drift)b.putDouble(value);
            try{return java.security.MessageDigest.getInstance("SHA-256").digest(b.array());}
            catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        }
    }
    void collect(long cutoff){
        while(!due.isEmpty()&&due.peek().due<=cutoff){
            Frozen f=due.remove();
            int t=f.t;
            if(gains[t]!=null||!d.causal.label(t)||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,cutoff))
                throw new IllegalStateException("R24_ATOM_RECEIPT");
            int hits=0;
            for(int p=0;p<10;p++)if((f.masks[p]&(1<<(d.draws[t][p]-1)))!=0)hits|=1<<p;
            double meanResidual=Integer.bitCount(hits);
            for(double v:f.p)meanResidual-=v;
            double[] gain=gains[t]=new double[AtomReplayR27.ATOMS];
            for(int k=0;k<eligible.length;k++){
                int id=eligible[k],o=30*k;
                if(!f.valid[id])continue;
                double value=0.;
                for(int p=0;p<10;p++){
                    int y=(hits>>>p)&1;
                    double corrected=Math.max(0.,Math.min(1.,f.p[p]+f.x[o+20+p]));
                    value+=AtomScoreR27.pairedBrier(corrected,f.p[p],y);
                    state[id].add(f.x[o+p],f.x[o+10+p],y-f.p[p]);
                }
                state[id].settleMean(f.meanAtIssue[k],f.drift[k],meanResidual/10.);
                gain[id]=value/10.;
            }
            outcomes[t]=hits;available[t]=f.valid;settled++;
        }
    }
    void advance(int until){
        if(until<next||until>split.selectTo)throw new IllegalArgumentException("R24_ATOM_PARTITION");
        while(next<until){
            CooperativeContinuationR26.poll();
            int t=next;
            if(issuing!=t){
                collect(d.legacyIdentityR31?t:d.causal.before(t));
                open=reference.advance(d.draws,t,t+1<split.selectTo);issuing=t;
            }
            int n=BoardProgramR24.visible(d,t,AtomReplayR27.HISTORY);
            if(open!=null&&n>=AtomReplayR27.MIN_ROWS&&d.causal.label(t)&&!d.causal.placeholder(t)){
                // Materialise only earlier, known permutations. No result
                // is passed to any of the 10 x tool prediction functions.
                var frame=reader.project(t,t-n,open.masks);
                var q=new Frozen(t,d.legacyIdentityR31?t+1:d.knownAtR31[t],open,frame,eligible,state);
                inputs[t]=q.digest(eligible);
                due.add(q);submitted++;
            }
            open=null;next++;
        }
        if(next==split.selectTo){
            collect(d.legacyIdentityR31?next:d.causal.before(next));
            if(!due.isEmpty()||submitted!=settled)throw new IllegalStateException("R24_ATOM_UNEXPLAINED");
        }
    }
    AtomScoreR27.Score score(int atom){
        if(next!=split.selectTo||state[atom]==null)throw new IllegalStateException("R24_ATOM_PARTIAL");
        var s=new AtomScoreR27.Score(atom);
        for(int i=0;i<next;i++){
            if(gains[i]==null)continue;
            if(!available[i][atom]){s.missing++;continue;}
            double value=gains[i][atom];
            s.select.add(value);s.nSelect++;
            if(i>=split.selectFrom){s.lateSelect.add(value);s.nLateSelect++;}
        }
        return AtomScoreR27.classify(s);
    }
}
