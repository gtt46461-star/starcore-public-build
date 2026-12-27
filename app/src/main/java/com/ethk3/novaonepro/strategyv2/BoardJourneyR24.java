package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;

/**
 * An observation is an ordered pair of complete movements A and B on ten
 * sites, from THREE disclosed permutations. Every movement sends the ten
 * sites bijectively to their new locations. The numeric names of the ten
 * members are used only to follow them, and to map destinations back to
 * probabilities at the current origin.
 *
 * Each calendar window retains all directed movements and two 100-by-100
 * second moments. They are sufficient for the simultaneous and one-step
 * contractions against the ENTIRE current movement Q. An order-sensitive
 * signed area distinguishes AB from BA even when their histograms coincide.
 */
final class BoardJourneyR24 {
    static final String ABI="R24_TRAVEL_1", KEY="movementFieldR24";
    static final int TAG=1<<30, H=4, F=4, LENGTH=H*CELL*F;
    static final long COST=32768,BUFFER=704L<<10,TICKET=18L<<10;
    static final int[] WIDTH={10,100,1000,4096};
    static final int MAX=4096;
    static boolean direct(PolicyAstR27.Node n){
        return n!=null&&!BoardBlendR24.blend(n)&&BoardProgramR24.kind(n.op)&&n.ints.length>=2&&n.ints[0]>=TAG;
    }
    static int arms(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return arms(BoardBlendR24.arm(n,0))+arms(BoardBlendR24.arm(n,1));
        return direct(n)?1:0;
    }
    static int raw(int word){return word<0?word:word&~TAG;}
    static long bytes(int pending){return BUFFER+TICKET*(pending+3L);}

    /** A complete transition is a 40-bit permutation. Zero cannot be legal. */
    static long movement(int[] earlier,int[] later){
        long inverse=0,result=0;
        for(int i=0;i<K;i++)inverse|=(long)i<<((later[i]-1)*4);
        for(int i=0;i<K;i++)result|=((inverse>>>((earlier[i]-1)*4))&15L)<<(4*i);
        return result;
    }
    static int at(long p,int i){return (int)(p>>>(4*i))&15;}

    static final class Window {
        // Each count lies in [0,4096], so no saturation or rounding.
        final short[] same=new short[CELL*CELL],next=new short[CELL*CELL];
        final int[] flow=new int[CELL],previous=new int[CELL],order=new int[CELL];
        final int[] here=new int[CELL],there=new int[CELL];
        int count;
        void add(long a,long b,int sign){
            count+=sign;
            if(count<0||count>MAX)throw new IllegalStateException("R24_MOVEMENT_COUNT");
            // Scratch belongs to this one window. Decode each transport once.
            for(int i=0;i<K;i++){here[i]=at(a,i);there[i]=at(b,i);}
            for(int i=0;i<K;i++){
                int u=here[i],v=there[i],edge=(i*K+u)*CELL;
                flow[i*K+v]+=sign;previous[i*K+u]+=sign;
                order[i*K+there[u]]+=sign;order[i*K+here[v]]-=sign;
                for(int k=0;k<K;k++){
                    same[edge+k*K+here[k]]+=sign;
                    next[edge+k*K+there[k]]+=sign;
                }
            }
        }
        // Let m be the number of positions transported identically by A and Q.
        // For a uniform permutation E[m]=1 and
        // E[(m-1)(A-U)]=(Q-U)/9. Remove this mechanical self-agreement.
        // The four tensor slices have zero row AND column sums.
        void features(long query,int[] latest,double[] x,int offset){
            features(query,latest,x,offset,F);
        }
        void features(long query,int[] latest,double[] x,int offset,int stride){
            if(BoardMathR35.AVAILABLE&&count>0){
                BoardMathR35.movement(query,count,latest,flow,previous,order,same,next,x,offset,stride);
                return;
            }
            featuresJava(query,latest,x,offset,stride);
        }
        void featuresJava(long query,int[] latest,double[] x,int offset,int stride){
            if(stride>F||count==0)Arrays.fill(x,offset,offset+stride*CELL,0.);
            if(count==0)return;
            Arrays.fill(here,0);Arrays.fill(there,0);
            int equal=0;
            for(int r=0;r<K;r++){
                int edge=r*K+at(query,r);
                equal+=previous[edge];
                int start=edge*CELL;
                for(int j=0;j<CELL;j++){
                    here[j]+=same[start+j];there[j]+=next[start+j];
                }
            }
            double inv=1./StrictMath.sqrt(count),avg=(equal-count)/(double)K;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int k=i*K+j;
                // Symbol now at source i arrives at target site j.
                int out=offset+stride*(j*K+latest[i]-1);
                x[out]=(flow[k]-.1*count)*inv;
                x[out+1]=order[k]*inv;
                x[out+2]=(here[k]-previous[k]-avg-count*((at(query,i)==j?1.:0.)-.1)/(K-1))*inv;
                x[out+3]=(there[k]-flow[k]-avg)*inv;
            }
        }
    }

    static final class Arrival implements Comparable<Arrival> {
        final int end;
        final long due;
        Arrival(int i,long time){end=i;due=time;}
        public int compareTo(Arrival b){int c=Long.compare(due,b.due);return c!=0?c:Integer.compare(end,b.end);}
    }
    static final class History {
        final Window[] windows=new Window[H];
        final long[] first=new long[MAX],second=new long[MAX];
        final PriorityQueue<Arrival> waiting=new PriorityQueue<>();
        int last=-1,begin=0;
        long cutoff=-1;
        final boolean calendar;
        History(){this(false);}
        History(boolean useOrdinal){calendar=useOrdinal;for(int i=0;i<H;i++)windows[i]=new Window();}
        int elapsed(ReplayDatasetR27 d,int end,int t){
            if(!calendar)return t-end;
            long delta=d.ordinals[t]-d.ordinals[end];
            return delta<1||delta>MAX?MAX+1:(int)delta;
        }
        int slot(ReplayDatasetR27 d,int t){return calendar?(int)(d.ordinals[t]&(MAX-1)):t%MAX;}
        void enter(ReplayDatasetR27 d,int end,int t){
            int age=elapsed(d,end,t);
            if(age<1||age>MAX||end<begin+2)return;
            for(int k=end-2;k<=end;k++)if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(k,cutoff))
                throw new IllegalStateException("R24_MOVEMENT_EARLY");
            long a=movement(d.draws[end-2],d.draws[end-1]),b=movement(d.draws[end-1],d.draws[end]);
            int i=slot(d,end);
            if(first[i]!=0)throw new IllegalStateException("R24_MOVEMENT_TWICE");
            first[i]=a;second[i]=b;
            for(int h=0;h<H;h++)if(age<=WIDTH[h])windows[h].add(a,b,1);
        }
        private void schedule(ReplayDatasetR27 d,int end,int t){
            if(end<begin+2||!d.consecutive(end,2)||elapsed(d,end,t)>MAX)return;
            long due=0;
            for(int j=end-2;j<=end;j++){
                // An old row may have missed its own scoring cut. It is
                // still valid *input* after a recorded delayed arrival.
                if(d.causal.placeholder(j))return;
                if(!d.legacyIdentityR31){
                    if(!d.recordedDrawKnownByR341(j,Long.MAX_VALUE))return;
                    due=Math.max(due,d.knownAtR31[j]);
                }
            }
            if(d.legacyIdentityR31||due<=cutoff)enter(d,end,t);
            else waiting.add(new Arrival(end,due));
        }
        // Sequential callers may start at the beginning of a fit block.
        // Rebuild only the past input features, not the supervised fit.
        void advance(ReplayDatasetR27 d,int t){
            if(t<0||t>=d.size()||last!=-1&&last+1!=t)throw new IllegalStateException("R24_MOVEMENT_ORDER");
            cutoff=d.causal.before(t);
            if(last<0){
                int from=Math.max(0,t-MAX-2);begin=t;
                // A stream reset still discards predictive fits. Only fully
                // observed triples within the actual issue horizon may
                // be recovered from before the gap, never a bridge over it.
                if(calendar){
                    begin=from;
                    while(begin+2<t&&elapsed(d,begin+2,t)>MAX)begin++;
                }else while(begin>from&&d.consecutive(begin,1))begin--;
                for(int i=begin+2;i<t;i++){
                    if((i&63)==0)CooperativeContinuationR26.poll();
                    schedule(d,i,t);
                }
            }else{
                for(int h=0;h<H;h++){
                    if(calendar&&!d.consecutive(t,1))throw new IllegalStateException("R24_PATH_RESET_REQUIRED");
                    int expired=t-1-WIDTH[h];if(!calendar&&expired<0)continue;
                    int idx=calendar?(slot(d,t)-1-WIDTH[h])&(MAX-1):expired%MAX;
                    if(first[idx]!=0)windows[h].add(first[idx],second[idx],-1);
                }
                if(t>0)first[slot(d,t-1)]=0;
                while(!waiting.isEmpty()&&waiting.peek().due<=cutoff){
                    Arrival v=waiting.remove();enter(d,v.end,t);
                }
                if(t>0)schedule(d,t-1,t);
            }
            last=t;
        }
    }
    static final class Stamp {
        int issued;
        boolean normalized;
        final double[] basis,nativeP=new double[H*CELL],proposal;
        Stamp(){this(false);}
        Stamp(boolean path){
            basis=new double[path?H*CELL*BoardScalePathR24.DIM:LENGTH];
            proposal=path?new double[H*CELL]:null;
        }
    }
    static final class Projection {
        final double[] normal,rhs,lower,beta,correction=new double[CELL];
        private final double[] movementUpdate=BoardMathR35.AVAILABLE?new double[5]:null;
        final BoardScalePathR24.Credit credit;
        final double retain;
        final int dim;
        int last=-1,updates;
        double improvement,magnitude,weight;
        Projection(int width){this(width,false);}
        Projection(int width,boolean calendar){
            retain=StrictMath.pow(.5,1./width);
            credit=calendar?new BoardScalePathR24.Credit():null;
            dim=calendar?BoardScalePathR24.DIM:F;
            normal=new double[dim*dim];rhs=new double[dim];
            lower=new double[dim*dim];beta=new double[dim];
        }
        void age(int t){
            if(last>=0&&last!=t){
                if(last>t)throw new IllegalStateException("R24_MOVEMENT_TIME");
                double decay=t==last+1?retain:StrictMath.pow(retain,t-last);
                for(int j=0;j<dim*dim;j++)normal[j]*=decay;
                for(int j=0;j<dim;j++)rhs[j]*=decay;
                improvement*=decay;magnitude*=decay;weight*=decay;
                if(credit!=null)credit.age(decay);
            }
            last=t;
        }
        // Solve one regularized fit for the complete field. Never ten
        // unrelated regressions. Each observed permutation contributes
        // at most one unit of design energy per basis.
        void fit(){
            for(int i=0;i<dim;i++){
                for(int j=0;j<=i;j++){
                    double v=normal[i*dim+j]+(i==j?K-1:0.);
                    for(int k=0;k<j;k++)v-=lower[i*dim+k]*lower[j*dim+k];
                    lower[i*dim+j]=i==j?StrictMath.sqrt(v):v/lower[j*dim+j];
                }
                double z=rhs[i];
                for(int j=0;j<i;j++)z-=lower[i*dim+j]*beta[j];
                beta[i]=z/lower[i*dim+i];
            }
            for(int i=dim-1;i>=0;i--){
                double z=beta[i];
                for(int j=i+1;j<dim;j++)z-=lower[j*dim+i]*beta[j];
                beta[i]=z/lower[i*dim+i];
            }
        }
        double share(){return Math.max(0.,Math.min(1.,(1.+improvement)/(1.+magnitude)));}
        static void normalize(double[] x,int first,int dim){
            if((dim!=F&&dim!=BoardScalePathR24.DIM)||first<0||first>x.length-CELL*dim)
                throw new IllegalArgumentException("R35_BOARD_SHAPE");
            if(BoardMathR35.AVAILABLE)BoardMathR35.normalize(x,first,dim);
            else normalizeJava(x,first,dim);
        }
        static void normalizeJava(double[] x,int first,int dim){
            for(int j=0;j<dim;j++){
                double norm=1.;
                for(int k=first+j;k<first+dim*CELL;k+=dim)norm+=x[k]*x[k];
                double w=1./StrictMath.sqrt(norm);
                for(int k=first+j;k<first+dim*CELL;k+=dim)x[k]*=w;
            }
        }
        void apply(Stamp s,int h,double[] p){
            int off=h*CELL,first=dim*off;
            System.arraycopy(p,off,s.nativeP,off,CELL);
            if(!s.normalized)normalize(s.basis,first,dim);
            age(s.issued);
            if(updates==0){
                if(credit!=null)Arrays.fill(s.proposal,off,off+CELL,0.);
                return;
            }
            fit();
            // One scale for all 100 cells. No clipping a row in isolation.
            double scale=credit==null?share():1.;
            for(int k=0;k<CELL;k++){
                double z=BoardMomentR35.dot(s.basis,first+k*dim,beta);
                correction[k]=z;
                if(z<0.)scale=Math.min(scale,-.99*p[off+k]/z);
            }
            if(credit==null){
                for(int k=0;k<CELL;k++)p[off+k]+=scale*correction[k];
            }else{
                double use=credit.fraction();
                for(int k=0;k<CELL;k++){
                    double dx=scale*correction[k];
                    s.proposal[off+k]=dx;p[off+k]+=use*dx;
                }
            }
        }
        void learn(Stamp s,int h,int[] y,double[] issued,int t){
            age(t);
            if(s.issued>=t)throw new IllegalArgumentException("R24_MOVEMENT_PENDING");
            double w=t==s.issued+1?1.:StrictMath.pow(retain,t-1-s.issued);
            if(movementUpdate!=null){
                movementUpdate[0]=improvement;movementUpdate[1]=magnitude;
                BoardMathR35.update(dim,h,w,s.basis,y,s.nativeP,issued,s.proposal,normal,rhs,movementUpdate);
                improvement=movementUpdate[0];magnitude=movementUpdate[1];
                if(credit!=null)credit.settle(movementUpdate[2],movementUpdate[3],movementUpdate[4],w);
            }else updateJava(s,h,y,issued,w);
            weight+=w;updates++;
        }
        void updateJava(Stamp s,int h,int[] y,double[] issued,double w){
            double dot=0.,energy=0.,usedEnergy=0.;
            for(int k=h*CELL;k<(h+1)*CELL;k++){
                double delta=(y[(k%CELL)/K]==k%K+1?1.:0.)-s.nativeP[k];
                double used=issued[k]-s.nativeP[k];
                if(credit!=null){
                    dot+=s.proposal[k]*delta;
                    energy+=s.proposal[k]*s.proposal[k];
                    usedEnergy+=used*used;
                }
                improvement+=w*used*delta;
                magnitude+=w*used*used;
                double[] x=s.basis;
                int at=k*dim;
                if(dim==4)BoardMomentR35.add4(normal,rhs,w,delta,x[at],x[at+1],x[at+2],x[at+3]);
                else BoardMomentR35.add6(normal,rhs,w,delta,x,at);
            }
            if(credit!=null)credit.settle(dot,energy,usedEnergy,w);
        }
    }
    /**
     * One chronological pass of TRAIN contestants with the same input
     * calendar. Keep only the CURRENT design. Pending receipts own copies,
     * so neither advancing the calendar nor a different program's fit can
     * change a forecast after it has been issued.
     */
    static final class Shared {
        final ReplayDatasetR27 dataset;
        final boolean calendar;
        final double[] design;
        private long cutoff;
        private int next;
        History history;
        private boolean ready;
        private long query;
        int computed,reused;
        Shared(ReplayDatasetR27 d,int from,boolean cross){
            dataset=d;calendar=cross;next=from;
            cutoff=from>0?d.causal.before(from-1):-1;
            design=new double[H*CELL*(cross?BoardScalePathR24.DIM:F)];
        }
        void advance(int t){
            if(t!=next)throw new IllegalStateException("R24_SHARED_ORDER");
            long current=dataset.causal.before(t);
            if(BoardQueueR24.reset(dataset,t,cutoff,current))history=null;
            cutoff=current;ready=false;next++;
            if(!dataset.legacyIdentityR31&&current<=0)return;
            if(history==null)history=new History(calendar);
            history.advance(dataset,t);
        }
        void verify(ReplayDatasetR27 d,int t,boolean cross){
            if(d!=dataset||calendar!=cross||t+1!=next||history==null||history.last!=t
                    ||history.cutoff!=d.causal.before(t))throw new IllegalStateException("R24_SHARED_INPUT");
        }
    }

    final History history;
    private final Shared shared;
    final BoardScalePathR24 path;
    final Projection[] bank=new Projection[H];
    long query;
    int forecastCount;
    BoardJourneyR24(){this(false);}
    BoardJourneyR24(boolean cross){this(cross,null);}
    BoardJourneyR24(boolean cross,Shared input){
        shared=input;
        history=input==null?new History(cross):input.history;
        if(history==null||history.calendar!=cross)throw new IllegalArgumentException("R24_SHARED_CALENDAR");
        path=cross?new BoardScalePathR24():null;
        for(int i=0;i<H;i++)bank[i]=new Projection(WIDTH[i],cross);
    }
    void prepare(BoardFieldR24.Ticket q,ReplayDatasetR27 d){
        int t=q.issued;
        if(history.last!=t||t<3||visible(d,t,3)<3)throw new IllegalStateException("R24_MOVEMENT_NODATA");
        if(q.travel==null)q.travel=new Stamp(path!=null);
        q.travel.issued=t;
        q.travel.normalized=shared!=null;
        if(shared!=null){
            shared.verify(d,t,path!=null);
            if(shared.history!=history)throw new IllegalStateException("R24_SHARED_RESET");
            if(shared.ready){
                query=shared.query;
                System.arraycopy(shared.design,0,q.travel.basis,0,shared.design.length);
                forecastCount++;shared.reused++;
                return;
            }
        }
        query=movement(d.draws[t-2],d.draws[t-1]);
        for(int h=0;h<H;h++){
            int offset=h*CELL*bank[h].dim;
            history.windows[h].features(query,d.draws[t-1],q.travel.basis,offset,bank[h].dim);
            if(path!=null&&h>0)path.features(history.windows[h],history.windows[h-1],
                    d.draws[t-1],q.travel.basis,offset);
            if(shared!=null)Projection.normalize(q.travel.basis,offset,bank[h].dim);
        }
        if(shared!=null){
            System.arraycopy(q.travel.basis,0,shared.design,0,shared.design.length);
            shared.query=query;shared.ready=true;shared.computed++;
        }
        forecastCount++;
    }
    void reveal(BoardFieldR24.Ticket q,int[] y,int t){
        if(q.travel==null||q.travel.issued!=q.issued||q.masks[0]==0)return;
        for(int h=0;h<H;h++)bank[h].learn(q.travel,h,y,q.predictions,t);
    }
}
