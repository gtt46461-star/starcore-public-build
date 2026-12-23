package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A matrix program has one visible prediction. Each horizon owns a
 * long-memory fit. A confirmed one-step structural change may start a
 * fresh learner, never delete the long-memory fit. When a local learner
 * is in service it remains in place while its successor is measured.
 * The original learner can win back its place on later disagreements.
 * No detector or internal model is allowed to issue an action.
 */
final class MatrixPolicyR24 implements LagCalendarR24.Listener {
    static final int H=LagPolicyR24.HORIZONS,W=LagPolicyR24.WAIT,M=3;
    // 1024 bindings, forecasts, pending lists and <=94 distinct
    // expressions <0.63 MiB. Inverse-only clock, causal change detector,
    // six fits, multiscale tables and expression <1.40 MiB.
    // Each fork consumes >=40 rows. At most 251 active tables and
    // 39 promotions to 16-bit counts. Votes use packed exact prefixes.
    // Includes the fragment calendar (at most 10,000 entries), six
    // 1,110-short moment tables and the two exchange histories (<192 KiB)
    // plus object/array headers, scratch and warm clock replacement.
    // Seven response networks, two paired credits per network, nine
    // 200-period score calendars, comparison ledgers and array headers.
    // Allow an additional 64 KiB for selector and admission state.
    // Directional histories hold at most 16 x 512 one-byte events.
    static final long BYTES=4032L<<10;
    static int work(Node n){
        int units=ASSIGN.equals(n.op)?147456:MEMORY.equals(n.op)?77824:65536;
        return units+65536+49152+MatrixProductsR24.WORK+FragmentFitR24.WORK+WindowTimingR24.WORK+DirectionalTimingR24.WORK+n.size()*2048;
    }
    enum Cut { FULL, FROZEN, NO_CHANGE, NO_SCALE, NO_CATCHUP, ONLY_ONE, NO_STRUCTURE, NO_SHOCK,
        NO_WINDOWS, NO_SHORT, NO_MIDDLE, NO_LONG, NO_EXTENDED, NO_RECALL, ONE_CONTEXT, NO_CROSS_RANK, NO_CROSS_CONFIDENCE, NO_EXCHANGE_PROOF,
        NO_FRAGMENT, NO_PAST_SEGMENTS, NO_WINDOW_PROOF, NO_RECENT_DEFENSE, NO_EXCHANGE_CONTEXT, NO_TIMING_CREDIT, NO_DIRECTION_PROOF }
    static final class Audit {
        int rows,missing,tickets,ambiguous,issued,trained,closed,voided,expired,open;
        int backfill,afterCut,trainOnly,late,timely,shifts,shocks,starts,retired,changes,recovered,paired,won;
        int batches,maxBatch,trainedLocal,stale,segments,ranked,hits,losses,longest,run;
        double rawMass,adaptedMass,squared,rawSquared,penalty;
        final int[] bands=new int[H],settled=new int[H];
        final MatrixScalesR24.Log windows=new MatrixScalesR24.Log();
        void finish(){
            windows.check();
            require(rows==missing+tickets&&tickets==issued+ambiguous
                &&tickets==closed+voided+expired+open&&trained<=closed&&late<=closed
                &&trained+backfill<=rows&&backfill<=missing&&batches<=trained+backfill
                &&afterCut<=backfill&&trainOnly<=trained
                &&maxBatch<=trained+backfill&&shifts+shocks==starts&&starts<=timely
                &&ranked==hits+losses&&ranked<=issued&&ranked<=closed
                &&changes<=paired&&won<=paired&&recovered<=changes&&retired<=starts
                &&adaptedMass<=rawMass+1.e-8&&rawMass<=ranked+1.e-8&&.3*ranked<=adaptedMass+1.e-8
                &&squared>=0.&&squared<=ranked&&rawSquared>=0.&&rawSquared<=ranked);
            int q=0,s=0;
            for(int i=0;i<H;i++){require(settled[i]<=bands[i]);q+=bands[i];s+=settled[i];}
            require(q==tickets&&s==closed);
        }
    }
    static final class Fit {
        final MatrixModelR24 model;
        final SetReliabilityR24 calibration=new SetReliabilityR24(false);
        final RankDuelR24 duel;
        int born=-1;
        Fit(MatrixModelR24 learner,int limit){
            model=learner;
            duel=limit==0?null:new RankDuelR24(limit);
        }
        void begin(int t){
            model.clear();calibration.clear();born=t;if(duel!=null)duel.clear();
        }
    }
    LagCalendarR24 clock;
    final MatrixExpressionR24 expr;
    final MatrixCommonR24 designs;
    final MatrixBreakR24 detector;
    final ResponseShockR24 shock=new ResponseShockR24();
    final Fit[][] fits=new Fit[H][];
    final Audit a;
    final Cut cut;
    final int omit,width;
    final MatrixScalesR24 scales;
    final double[] forecasts;
    final int[] finalKeys;
    final int[] id,chosen,group,version,born,key,conditions,waiting,next;
    final BitSet absent=new BitSet();
    final int[] y=new int[K];
    final boolean[] used;
    final MatrixInputsR24 inputs;
    final double[] prob,factor,preTiming;
    final byte[] slot;
    int choice,epoch,serial,last=-1,previous=-1,batch;
    MatrixPolicyR24(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,Cut mode,int drop,Audit log){
        this(n,d,tp,labels,end,mode,drop,log,false,null);
    }
    static MatrixPolicyR24 prefix(Node n,ReplayDatasetR27 d,int tp){
        require(d.size()>=10&&!d.legacyIdentityR31&&d.rejectedRows==0&&!d.causal.placeholder(d.size()-1));
        return new MatrixPolicyR24(n,d,tp,d.draws,d.size()+2,Cut.FULL,-1,null,true,null);
    }
    private MatrixPolicyR24(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,
                            Cut mode,int drop,Audit log,boolean stage,MatrixCommonR24 common){
        require(valid(n)&&end<=10000&&mode!=null);
        a=log==null?new Audit():log;cut=mode;omit=drop;
        designs=common;
        expr=new MatrixExpressionR24(n.kids[0]);require(drop>=-1&&drop<expr.root);
        absent.set(0,end);
        waiting=new int[end];next=new int[end];Arrays.fill(waiting,-1);
        clock=new LagCalendarR24(d,labels,stage?d.size():end,tp,LagWordR24.edge(0,1),false,true);
        boolean adaptive=mode!=Cut.NO_CHANGE&&mode!=Cut.FROZEN;
        detector=adaptive?new MatrixBreakR24(end,tp-1,0xfe,true):null;
        for(int h=0;h<H;h++){
            var family=fits[h]=new Fit[h==0&&adaptive?M:1];
            for(int m=0;m<family.length;m++){
                MatrixModelR24 learner=m==0&&common!=null?common.bind(h,a):MatrixModelR24.build(n.op,tp-1);
                family[m]=new Fit(learner,family.length>1?end:0);
            }
            family[0].born=0;
        }
        width=Math.min(end,W);
        forecasts=new double[K*width];finalKeys=new int[width];
        scales=mode==Cut.FROZEN||mode==Cut.NO_WINDOWS?null:
                new MatrixScalesR24(tp-1,end,mode,a.windows);
        if(scales!=null)scales.share(common);
        id=new int[width];chosen=new int[width];group=new int[width];version=new int[width];
        conditions=new int[width];factor=new double[width];preTiming=new double[width];born=new int[M*width];key=new int[M*width];
        used=new boolean[end];inputs=new MatrixInputsR24(width,expr.span);
        prob=new double[width*M*K];slot=new byte[width*K];
        Arrays.fill(id,-1);
    }
    @Override public void boundary(int t){
        a.segments++;inputs.clear();
        for(int i=0;i<width;i++)if(id[i]!=-1){id[i]=-1;a.voided++;}
        for(var family:fits)for(int m=0;m<family.length;m++)family[m].begin(m==0?0:-1);
        if(detector!=null)detector.clear();
        if(scales!=null)scales.clear();
        choice=epoch=serial=0;previous=-1;shock.clear();a.run=0;
    }
    private void learn(int t){
        if(last!=t){LearningStepsR24.observed(t);last=t;batch=0;a.batches++;}
        a.maxBatch=Math.max(a.maxBatch,++batch);
    }
    private void decode(int i,byte[] inverse,int start){
        int seen=0;
        for(int j=0;j<K;j++){
            int z=clock.labels[i][j]-1;require(z>=0&&z<K);
            y[j]=inverse[start+z];seen|=1<<y[j];
        }
        require(seen==(1<<K)-1);
    }
    @Override public void release(int i,int t,boolean label){
        if(designs!=null)designs.release(clock.path,i,t,label);
        absent.clear(i);
        boolean ticket=id[i%width]==i;
        try{
            if(label)settle(i,t);
            else if(ticket&&cut!=Cut.NO_CATCHUP&&cut!=Cut.FROZEN&&available(i,t)){
                int r=i%width,h=group[r];
                require(t>i&&t-i<=W&&used[i]);
                decode(i,slot,r*K);
                fits[h][0].model.train(inputs.data,inputs.offset(r,i,clock.path,expr,omit),y);
                id[r]=-1;a.closed++;a.settled[h]++;a.trained++;a.trainOnly++;learn(t);
                if(t-i>1)a.late++;
            }
        }finally{
            // Once disclosed there can be no second payment, even for
            // a censored row, and even if its ring id remains for audit.
            if(ticket)inputs.release(i%width);
        }
        if(cut==Cut.NO_CATCHUP||cut==Cut.FROZEN)return;
        // A delayed real draw can arrive after its original scoring
        // segment has closed. It is still an observed example TODAY.
        // Never reopen a score, assign it a vote or cross a null view.
        if(label||available(i,t))catchUp(i,t);
        // Keep a training-only row on ONE wait list. A late release wakes
        // only those rows actually missing that operand. No suffix scans.
        int row=waiting[i],resumed=0;waiting[i]=-1;
        while(row>=0){
            // The delayed queue is linked in arrival order, so its row
            // numbers need not ever fall on an ordinal modulo boundary.
            if((++resumed&3)==0)CooperativeContinuationR26.poll();
            int r=row;row=next[r];catchUp(r,t);
        }
    }
    private boolean available(int j,int t){
        return clock.labels==clock.d.draws&&j<t&&clock.path.disclosed[j]
                &&!clock.d.causal.placeholder(j)&&clock.d.recordedDrawKnownByR341(j,clock.d.causal.before(t));
    }
    private void catchUp(int j,int t){
        if(j<=clock.path.start+expr.span||used[j])return;
        if((j&31)==0)CooperativeContinuationR26.poll();
        require(j<t&&clock.path.disclosed[j]&&(clock.d.causal.label(j)||available(j,t)));
        int pending=absent.previousSetBit(j-1);
        if(pending>=j-1-expr.span){
            next[j]=waiting[pending];waiting[pending]=j;return;
        }
        if(designs==null)require(expr.complete(clock.path,j-1,omit));
        else designs.expression(clock.path,expr,j-1,true,0,a.rows);
        require(j>clock.path.start&&clock.d.ordinals[j]-clock.d.ordinals[j-1]==1);
        // No ticket for a design reconstructed after the fact. It can
        // teach only the long-lived, one-step fit. It cannot pay a vote,
        // a prediction, a structural alarm, or a calibration observation.
        used[j]=true;
        decode(j,clock.path.inverse,(j-1)*K);
        if(scales!=null)scales.backfill(clock.path,j-1,j-Math.max(clock.path.start,pending+1),
                expr.values[expr.root],fits[0][0].model,y[clock.position]);
        fits[0][0].model.train(expr.values[expr.root],0,y);
        a.backfill++;if(!clock.d.causal.label(j))a.afterCut++;learn(t);
    }
    private void compare(int r,int actual,int index){
        if(version[r]!=epoch){a.stale++;return;}
        int k=key[index+choice]&SetReliabilityR24.MASK;
        int winner=choice;
        double best=StrictMath.log(2.*(serial+1.)*(epoch+1.));
        for(int m=0;m<M;m++){
            var other=fits[0][m];
            if(m==choice||other.born<0||born[index+m]!=other.born)continue;
            int alt=key[index+m]&SetReliabilityR24.MASK;
            int before=other.duel.size;
            double net=other.duel.pay(k,alt,actual,true);
            if(other.duel.size>before){
                a.paired++;
                if((alt&(1<<actual))!=0)a.won++;
            }
            if(net>best){winner=m;best=net;}
        }
        if(winner!=choice){
            choice=winner;epoch++;a.changes++;if(choice==0)a.recovered++;
            for(var fit:fits[0])fit.duel.clear();
            shock.clear();previous=-1;
        }
    }
    private void change(int i,int r,int actual){
        long ordinal=clock.d.ordinals[i];
        int cell=conditions[r];
        var block=detector.offer(ordinal,cell,clock.labels[i],slot,r*K);
        if(cut==Cut.NO_STRUCTURE)block=null;
        if(previous+1!=i||version[r]!=epoch)shock.clear();
        previous=i;
        if(block==null&&cut!=Cut.NO_SHOCK&&version[r]==epoch&&shock.pay(ordinal,
                cell,actual,finalKeys[r],forecasts,K*r,preTiming[r],serial)){
            block=detector.turn(ordinal,shock);a.shocks++;
        }else if(block!=null)a.shifts++;
        if(block==null)return;
        shock.clear();a.penalty=detector.gain;
        // Never discard the incumbent, never replace the lifetime model.
        var f=fits[0];
        int m=choice==1?2:choice==2?1:f[1].born<=f[2].born?1:2;
        if(f[m].born>=0)a.retired++;
        f[m].begin(++serial);a.starts++;
    }
    @Override public void settle(int i,int t){
        int r=i%width;
        if(id[r]!=i)return;
        require(used[i]&&i<t&&t-i<=W);
        id[r]=-1;int h=group[r],index=M*r;
        a.closed++;a.settled[h]++;if(t-i>1)a.late++;
        if(cut==Cut.FROZEN)return;
        decode(i,slot,r*K);
        int actual=y[clock.position],mask=finalKeys[r]&SetReliabilityR24.MASK;
        if(scales!=null&&h==0){
            scales.calibration.learn(finalKeys[r],forecasts,r*K,actual);
            if(i+1==t)scales.settle(i,actual);
        }
        if(mask!=0){
            a.ranked++;
            int correct=(mask&(1<<actual))==0?0:1;
            if(correct!=0){a.hits++;a.run=0;}else{a.losses++;a.longest=Math.max(a.longest,++a.run);}
            double q=SetReliabilityR24.mass(mask,forecasts,r*K),v=.3+factor[r]*(q-.3);
            a.rawMass+=q;a.adaptedMass+=v;
            a.rawSquared+=(q-correct)*(q-correct);a.squared+=(v-correct)*(v-correct);
        }
        var family=fits[h];
        int input=inputs.offset(r,i,clock.path,expr,omit);
        for(int m=0;m<family.length;m++){
            var f=family[m];
            if(f.born<0||f.born!=born[index+m])continue;
            f.calibration.learn(key[index+m],prob,K*(index+m),actual);
            f.model.train(inputs.data,input,y);
            if(m>0)a.trainedLocal++;
        }
        a.trained++;learn(t);
        if(h!=0||i+1!=t||detector==null)return;
        a.timely++;
        compare(r,actual,index);
        change(i,r,actual);
    }
    private int condition(double[] x){
        // Three frozen contrasts: diagonal response, target concentration
        // relative to the mean row energy and directional asymmetry.
        int k=clock.position;
        double energy=0.,direction=0.;
        for(int i=0;i<K;i++){
            double z=x[K*k+i],v=x[K*i+k];
            energy+=z*z;direction+=(z-v)*(z-v);
        }
        return (x[K*k+k]>1.e-12?1:0)|(energy>1.+1.e-12?2:0)|(direction>2.+1.e-12?4:0);
    }
    void step(int t,double[] out){
        clock.advance(t,this);a.rows++;
        int r=t%width;
        if(id[r]>=0){require(t-id[r]==W);inputs.release(r);id[r]=-1;a.expired++;}
        int anchor=clock.anchor;
        if(anchor<clock.path.start+expr.span||cut==Cut.ONLY_ONE&&clock.horizon!=1
                ||absent.previousSetBit(anchor)>=anchor-expr.span){
            a.missing++;return;
        }
        int h=LagPolicyR24.group(clock.horizon),index=M*r;
        if(designs==null)require(expr.complete(clock.path,anchor,omit));
        else designs.expression(clock.path,expr,anchor,false,h,a.rows);
        int who=h==0?choice:0;
        var family=fits[h];
        double[] x=expr.values[expr.root];
        require(!used[t]);used[t]=true;
        inputs.seal(r,anchor,x);
        System.arraycopy(clock.path.inverse,anchor*K,slot,r*K,K);
        id[r]=t;chosen[r]=who;group[r]=h;version[r]=epoch;conditions[r]=condition(x);
        a.tickets++;a.bands[h]++;
        for(int m=0;m<family.length;m++){
            var f=family[m];
            int k=index+m;born[k]=f.born;key[k]=0;
            if(f.born<0)continue;
            f.model.predict(x,0,prob,K*k);
            key[k]=f.calibration.seal(prob,K*k);
        }
        int addr=index+who;
        boolean multi=h==0&&scales!=null;
        int k3=key[addr];
        if(multi&&k3!=0){
            int length=t-Math.max(clock.path.start,absent.previousSetBit(anchor)+1);
            k3=scales.issue(t,clock.path,length,x,prob,K*addr,k3,forecasts,K*r);
        }else System.arraycopy(prob,K*addr,forecasts,K*r,K);
        finalKeys[r]=k3;
        if(k3==0){a.ambiguous++;preTiming[r]=factor[r]=1.;return;}
        // Confidence is downstream of ranking. A timing ablation must
        // not manufacture a new alarm and change later candidate sets.
        double raw=multi?scales.products.plain:family[who].calibration.shrink(k3);
        preTiming[r]=cut==Cut.NO_SCALE?1.:raw;
        double rho=cut==Cut.NO_SCALE?1.:multi?scales.calibrated:raw;
        if(scales!=null&&scales.timing!=null){
            long ordinal=clock.d.ordinals[t];
            if(multi)rho=scales.timing.propose(t,ordinal,scales,rho);
            else scales.timing.advance(ordinal,k3,forecasts,K*r,rho);
        }
        factor[r]=rho;a.issued++;
        int[] digits=clock.d.draws[anchor];
        for(int k=0;k<K;k++)out[t*K+digits[k]-1]=rho*forecasts[K*r+k]+(1.-rho)/K;
    }
    // Preserve the same learner, votes and disclosure queue across pages.
    // A page is an interruptible pass over at most 4096 forecast origins,
    // never a reset or a shorter training window.
    static final int PAGE=4096;
    static int through(int from,int end){return from+Math.min(PAGE,end-from);}
    void page(int from,int to,double[] output){
        require(from==a.rows&&to>from&&to-from<=PAGE);
        for(int t=from;t<to;t++){
            if((t&1)==0)CooperativeContinuationR26.poll();
            step(t,output);
        }
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,
                     Cut cut,int omit,Audit log){
        fill(n,d,tp,labels,end,out,cut,omit,log,null);
    }
    static void fill(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,double[] out,
                     Cut cut,int omit,Audit log,MatrixCommonR24 common){
        require(end>=0&&end<=d.size()&&end*K<=out.length&&ReplayEvaluatorR27.allowedRowsR24(end)==end);
        Arrays.fill(out,Double.NaN);
        if(common!=null)common.begin(n,d,tp,labels,end,cut,omit);
        var reader=new MatrixPolicyR24(n,d,tp,labels,end,cut,omit,log,false,common);
        for(int from=0;from<end;from=through(from,end))
            reader.page(from,through(from,end),out);
        reader.finish();
        if(common!=null)common.end();
    }
    void finish(){
        for(int v:id)if(v>=0)a.open++;
        if(scales!=null&&scales.timing!=null){
            var log=a.windows;
            log.schedules.check(log.issued,log.settled,log.trained);
            if(scales.timing.directional!=null)log.schedules.direction.check(log.schedules);
        }
        a.finish();
    }
    static void evaluate(Node n,FeatureCacheR27 f,int tp,int[][] labels,int end,double[] out,
                         boolean critical,boolean freeze){
        var kind=critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL;
        var state=f.memoryBudgetR31().tryAcquire(n.op,kind,BYTES,()->Thread.currentThread().isInterrupted());
        if(!state.acquired())throw new MemoryBudgetR31.CapacityWait(state.reason);
        try(var lease=state.lease){fill(n,f.data,tp,labels,end,out,freeze?Cut.FROZEN:Cut.FULL,-1,null);}
    }
}
