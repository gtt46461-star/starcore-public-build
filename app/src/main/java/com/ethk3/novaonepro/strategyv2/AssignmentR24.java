package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Learn distributions over assignments, not marginal digit frequencies.
 * A context re-indexes BOTH axes of a complete permutation. Each resolved
 * issue adds one permutation matrix in each coordinate system. The posterior
 * is a convex combination of those matrices and the uniform assignment.
 * Row and column mass are therefore one, without ten independent bets.
 *
 * Only the issued coordinates and predictive counts are used when scoring
 * delayed feedback. Fit windows expire by issue, never by receipt order.
 * A permutation contributes one normalized predictive loss, not ten samples.
 */
final class AssignmentR24 {
    static final String OP="set_assignment", ABI="R24_BIRKHOFF_SWITCH_1";
    private static final int[] WIDTH={10,100,360,1000,4000,8000};
    static final int H=WIDTH.length, AXES=4, EXPERTS=H*AXES;
    static final int WORK=32768;
    // Live state, one forecast per outstanding label, rolling tallies and
    // a 40-bit permutation per row for each mapping. No retained raw history.
    static final int BYTES=1408*1024;
    static final int CELLS=K*K, N=WIDTH[H-1]+1;
    private static final double PRIOR=1.0;
    private static final int ALL=(1<<K)-1;
    private static final String[] ROUTE={"原位迁移","路径逆映射","路径共轭","双父排序指派"};
    static int span(int h){return WIDTH[h];}
    static boolean spanKnown(int w){for(int h:WIDTH)if(h==w)return true;return false;}
    static String route(int f){return ROUTE[f];}
    static final class Log {
        int moved,restarted,scored,framed;
        int prior=-1;
        final int[] leading=new int[H],map=new int[AXES];
        double loss,baseline;
        void lead(int active){
            if(prior>=0&&prior!=active)moved++;
            prior=active;leading[active/AXES]++;map[active%AXES]++;framed++;
        }
        Map<String,Object> summary(){
            var out=new LinkedHashMap<String,Object>();
            out.put("abi",ABI);out.put("windows",leading);out.put("coordinates",map);
            out.put("changed",moved);out.put("renewals",restarted);out.put("compared",scored);
            out.put("loss",loss);out.put("nullLoss",baseline);out.put("framed",framed);
            return out;
        }
    }
    static final class Ticket {
        int index,a,b,mask,active,best;
        // destination and column are bijections frozen at issue time.
        final long[] destination=new long[AXES],column=new long[AXES];
        final short[] predicted=new short[EXPERTS*CELLS],n=new short[H];
        final double[] distribution=new double[K],proportion=new double[EXPERTS];
    }
    private final OrbitSpectrumR24.Frame movement=new OrbitSpectrumR24.Frame();
    private final Ticket[] tickets=new Ticket[WAIT];
    private final int[] queue=new int[WAIT],stamp=new int[N];
    private final long[] row=new long[AXES*N];
    private final short[] count=new short[EXPERTS*CELLS],seen=new short[H];
    private final double[] z=new double[K],rank=new double[K*D],joint=new double[K];
    private final int[] path=new int[K],inverse=new int[K],order=new int[K];
    private final double[] weights=new double[EXPERTS],loss=new double[EXPERTS];
    private final Cut mode;
    private final Audit audit;
    private final Log log;
    private int pending,rounds,comparisons,age;
    private double surprise;
    AssignmentR24(Cut mode,Audit audit){
        this.mode=mode;this.audit=audit;
        log=audit==null?null:(audit.assignment=new Log());
        reset();
    }
    private void reset(){
        pending=rounds=comparisons=age=0;surprise=0;
        Arrays.fill(seen,(short)0);Arrays.fill(count,(short)0);
        Arrays.fill(stamp,-1);Arrays.fill(weights,1./EXPERTS);
        if(log!=null)log.prior=-1;
    }
    static int digit(long word,int i){return (int)(word>>>(i*4))&15;}
    private static long append(long word,int i,int j){return word|((long)j<<(4*i));}
    // Use source position to break ties. No digit label, future result or
    // iteration order over a hash table can choose a coordinate.
    private void align(Ticket f,int[] source){
        OrbitSpectrumR24.invert(path,inverse);
        for(int k=0;k<K;k++){
            int a=(source[k]-1)*D,b=(source[path[k]]-1)*D;
            double left=rank[a],right=rank[b+2];
            joint[k]=left+right+rank[a+1]*rank[b+3]+rank[a+2]*rank[b];
        }
        for(int k=0;k<K;k++){
            int higher=0;
            for(int j=0;j<K;j++)if(joint[j]>joint[k]||joint[j]==joint[k]&&j<k)higher++;
            order[k]=higher;
        }
        for(int fId=0;fId<AXES;fId++){
            long destination=0,column=0;
            for(int i=0;i<K;i++){
                int r=fId<2?i:path[i];
                int x=fId==0?i:fId==1?inverse[i]:fId==2?path[i]:order[i];
                destination=append(destination,i,r);
                column=append(column,source[i]-1,x);
            }
            f.destination[fId]=destination; f.column[fId]=column;
        }
    }
    private void put(int slot,int h,int delta){
        seen[h]+=delta;
        if(seen[h]<0||seen[h]>WIDTH[h])throw new IllegalStateException("R24_ASSIGNMENT_AGE");
        for(int r=0;r<AXES;r++){
            long p=row[slot*AXES+r];
            int base=(h*AXES+r)*CELLS;
            for(int j=0;j<K;j++){
                int k=base+j*K+digit(p,j);
                count[k]+=delta;
                if(count[k]<0||count[k]>seen[h])throw new IllegalStateException("R24_ASSIGNMENT_TALLY");
            }
        }
    }
    private void expire(int t){
        for(int h=0;h<H;h++){
            int origin=t-WIDTH[h]-1;
            if(origin>=0&&stamp[origin%N]==origin)put(origin%N,h,-1);
        }
    }
    private void learn(Ticket f,int[] draw,int target,int now){
        int slot=f.index%N;
        if(stamp[slot]==f.index)throw new IllegalStateException("R24_DUPLICATE_ASSIGNMENT");
        int bits=0;
        for(int k:draw)if(k>=1&&k<=K)bits|=1<<(k-1);
        if(bits!=ALL||draw.length!=K)throw new IllegalStateException("R24_BAD_ASSIGNMENT_LABEL");
        for(int r=0;r<AXES;r++){
            long p=0;
            for(int i=0;i<K;i++)
                p=append(p,digit(f.destination[r],i),digit(f.column[r],draw[i]-1));
            row[slot*AXES+r]=p;
        }
        if(f.active!=0)score(f,draw,target,slot,now-f.index);
        stamp[slot]=f.index;
        for(int h=0;h<H;h++)if(now-f.index<=WIDTH[h])put(slot,h,1);
        rounds++;
        LearningStepsR24.observed(now);
        if(audit==null)return;
        audit.learned++;if(now-f.index>1)audit.late++;
        if(f.active==0)return;
        int y=draw[target]-1;
        audit.actionLoss-=StrictMath.log(f.distribution[y]);
        if(f.mask==0)return;
        int selected=1<<y;
        boolean hit=(f.mask&selected)!=0;
        if(hit)audit.wins++;else audit.losses++;
        audit.logLoss-=StrictMath.log(f.distribution[y]);
        double mass=0;
        for(int i=0;i<K;i++)if(((f.mask&(1<<i))!=0)==hit)mass+=f.distribution[i];
        audit.excess+=StrictMath.log(mass/(hit?.3:.7));
        if(f.a!=0&&f.b!=0){
            if(hit&&((f.a|f.b)&selected)==0)audit.added++;
            if(!hit&&(f.a&f.b&selected)!=0)audit.lost++;
        }
    }
    private void score(Ticket f,int[] draw,int target,int slot,int lag){
        double reference=mode==Cut.OTHER_LOSS?.9:StrictMath.log(K);
        double issuedLoss=0;
        for(int id=0;id<EXPERTS;id++){
            if((f.active&(1<<id))==0)continue;
            int r=id%AXES;
            int focus=digit(f.destination[r],target);
            double scale=1./(f.n[id/AXES]+K*PRIOR);
            double sum=0,local=0;
            long assignment=row[slot*AXES+r];
            for(int j=0;j<K;j++){
                int offset=id*CELLS+j*K;
                int y=digit(assignment,j);
                double q=(f.predicted[offset+y]+PRIOR)*scale;
                double error;
                if(mode==Cut.OTHER_LOSS){
                    error=1.-2*q;
                    for(int x=0;x<K;x++){
                        double p=(f.predicted[offset+x]+PRIOR)*scale;
                        error+=p*p;
                    }
                }else error=-StrictMath.log(q);
                if(j==focus)local=error;
                sum+=error;
            }
            // One score for the permutation. Half the objective concerns
            // the forecasted seat. The remainder is the mean joint margin.
            loss[id]=mode==Cut.CLASS_ONLY?local:.5*(local+sum/K);
            issuedLoss+=f.proportion[id]*loss[id];
        }
        if(log!=null){log.scored++;log.loss+=issuedLoss;log.baseline+=reference;}
        // Predictive fixed share. Sleeping experts earn the issued loss.
        // Old feedback remains in the right windows, but has reduced
        // influence on today's decision about which map to trust.
        double sum=0;
        for(int id=0;id<EXPERTS;id++){
            if((f.active&(1<<id))!=0){
                double delay=StrictMath.exp(-(lag-1.)/WIDTH[id/AXES]);
                weights[id]*=StrictMath.exp(delay*(issuedLoss-loss[id]));
            }
            sum+=weights[id];
        }
        double share=1./(2.+StrictMath.sqrt(++comparisons));
        surprise=Math.max(0.,surprise+(issuedLoss-reference)/StrictMath.sqrt(lag));
        if(surprise>StrictMath.log(EXPERTS)){
            // Predictive cost has exceeded the code for choosing a fresh
            // expert. Reopen the competition, keeping every original label.
            share=1.;surprise=0.;if(log!=null)log.restarted++;
        }
        for(int id=0;id<EXPERTS;id++)
            weights[id]=share/EXPERTS+(1.-share)*weights[id]/sum;
    }

    private void settle(OrbitSpectrumR24.Clock c,int[][] labels,int target){
        int kept=0;
        for(int j=0;j<pending;j++){
            int t=queue[j];
            Ticket f=tickets[t%WAIT];
            if(t>=c.t||f.index!=t||c.t-t>WAIT)throw new IllegalStateException("R24_ASSIGNMENT_ORDER");
            if(c.visible(t)){
                if(mode!=Cut.FROZEN)learn(f,labels[t],target,c.t);
            }else if(c.t-t<WAIT)queue[kept++]=t;
            else if(audit!=null)audit.expired++;
        }
        pending=kept;
    }
    private boolean available(int h,int r){
        if(age<WIDTH[h]||seen[h]<10||2*seen[h]<WIDTH[h])return false;
        if(mode==Cut.LONG_ONLY&&WIDTH[h]<1000||mode==Cut.SHORT_ONLY&&WIDTH[h]>100)return false;
        if(mode==Cut.LINEAR&&r>0||mode==Cut.QUADRATIC&&r>1)return false;
        return mode!=Cut.NO_ORBIT||r==0||r==3;
    }
    // Independent of the future label, including for skipped or tied rows.
    private boolean issue(Node n,OrbitSpectrumR24.Clock c,int target,ScoreInputR31 a,ScoreInputR31 b,double[] out){
        int t=c.t,word=address(n,3);
        if(!movement.read(c,address(n,2),word))return false;
        int slot=t%WAIT;
        if(tickets[slot]==null)tickets[slot]=new Ticket();
        Ticket f=tickets[slot];
        Arrays.fill(rank,0.);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[0],a,t,z))return false;
        f.a=mode==Cut.NO_LEFT?0:ranks(z,rank,0);
        if(!ReplayEvaluatorR27.logitsR24(n.kids[1],b,t,z))return false;
        f.b=mode==Cut.NO_RIGHT?0:ranks(z,rank,2);
        if(mode==Cut.NO_ORBIT){for(int j=0;j<K;j++)path[j]=j;}
        else movement.apply(word,path);
        align(f,c.d.draws[c.source]);
        f.index=t;queue[pending++]=t;
        f.best=-1;f.active=f.mask=0;
        Arrays.fill(f.distribution,0.);
        Arrays.fill(f.proportion,0.);
        double norm=0;
        for(int id=0;id<EXPERTS;id++){
            int h=id/AXES,r=id%AXES;
            if(!available(h,r))continue;
            f.active|=1<<id;
            f.n[h]=seen[h];
            System.arraycopy(count,id*CELLS,f.predicted,id*CELLS,CELLS);
            if(f.best<0||weights[id]>weights[f.best])f.best=id;
            norm+=weights[id];
        }
        if(f.best<0)return true;
        for(int id=0;id<EXPERTS;id++)if((f.active&(1<<id))!=0){
            int h=id/AXES,r=id%AXES;
            f.proportion[id]=weights[id]/norm;
            int first=id*CELLS+K*digit(f.destination[r],target);
            for(int k=0;k<K;k++){
                int cell=first+digit(f.column[r],k);
                f.distribution[k]+=f.proportion[id]*(count[cell]+PRIOR)/(seen[h]+K*PRIOR);
            }
        }
        f.mask=top(f.distribution);
        if(f.mask!=0){
            System.arraycopy(f.distribution,0,out,t*K,K);
            if(audit!=null){
                audit.issued++;log.lead(f.best);
                if(f.mask!=f.a&&f.mask!=f.b)audit.changed++;else audit.stable++;
                if(WIDTH[f.best/AXES]<=100)audit.shortLead++;
            }
        }
        return true;
    }
    private ForecastWindowR24.Frame decision(OrbitSpectrumR24.Clock clock){
        Ticket f=tickets[clock.t%WAIT];
        if(f==null||f.index!=clock.t||f.mask==0)return null;
        var fits=new ArrayList<Object>();
        for(int h=0;h<H;h++){
            double w=0;
            for(int m=0;m<AXES;m++)w+=f.proportion[h*AXES+m];
            if(w>0)fits.add(Arrays.asList(WIDTH[h],(int)f.n[h],w));
        }
        return new ForecastWindowR24.Frame(clock,fits,WIDTH[f.best/AXES],f.best%AXES,
                f.proportion[f.best],rounds,comparisons);
    }
    static final class Cursor implements ActionSetR24.ReplayCursor {
        private final AssignmentR24 model;
        private final Node node;
        private final int target,capacity;
        private OrbitSpectrumR24.Clock clock;
        Cursor(Node n,ReplayDatasetR27 data,int position,int capacity,Cut mode,Audit audit){
            this.target=position-1;this.node=n;this.capacity=capacity;
            clock=new OrbitSpectrumR24.Clock(data);
            model=new AssignmentR24(mode,audit);
        }
        @Override public void resume(ReplayDatasetR27 next,int done){
            if(next.size()!=capacity)throw new IllegalArgumentException("R24_ASSIGNMENT_SCOPE");
            clock=clock.continuePath(next,done);
        }
        @Override public void step(int t,int[][] labels,ScoreInputR31 left,ScoreInputR31 right,double[] out){
            if(t>=capacity)throw new IllegalArgumentException("R24_ASSIGNMENT_LENGTH");
            if(clock.advance(t)){
                model.reset();
                if(model.audit!=null)model.audit.resets++;
            }
            model.age=t-clock.first;
            model.expire(t);
            model.settle(clock,labels,target);
            boolean eligible=model.issue(node,clock,target,left,right,out);
            if(!eligible&&model.audit!=null)model.audit.missing++;
        }
        @Override public ForecastWindowR24.Frame decision(){return model.decision(clock);}
    }
    static void run(Node n,ReplayDatasetR27 d,int tp,ScoreInputR31 left,ScoreInputR31 right,
                    int[][] labels,int end,double[] out,Cut mode,Audit audit,ForecastWindowR24.Capture capture){
        var cursor=new Cursor(n,d,tp,end,mode,audit);
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            cursor.step(t,labels,left,right,out);
        }
        if(capture!=null&&end>0)capture.receive(cursor.decision());
    }
}
