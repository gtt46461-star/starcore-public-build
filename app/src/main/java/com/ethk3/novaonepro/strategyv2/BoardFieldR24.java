package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * A simultaneous assignment over all ten rows and all ten columns. One
 * physical reveal supplies one permutation per expert. All counterfactual
 * rows are training inputs. The exposure ledger consumes a single decision.
 */
final class BoardFieldR24 {
    private BoardFieldR24(){}
    static final int[] SPANS={10,100,1000,4096};
    static final int WORK=32768;
    static final int CELL=K*K;
    // Per-issue evidence for the reader. A live prediction retains all
    // rows only for the current head, never 100 doubles times the history.
    static final class Tape {
        final byte[] position;
        byte[] originalSite;
        double[] parentScore;
        byte[] reasons;
        BoardOrderAuditR24.Sketch order;
        final BoardRowsR24 rows;
        boolean holdLearning;
        Frame last;
        int observations,scored,switches;
        Tape(int n){position=new byte[n];rows=new BoardRowsR24(n);}
        int at(int i){return i>=0&&i<position.length?position[i]:0;}
    }
    static final class Frame {
        final int index,selected,settled;
        final long ordinal;
        final long modelVersion;
        final double[] values,merit,mixture;
        final int[] masks;
        final BoardReferenceR24 reference;
        final BoardChoiceProofR24 comparison;
        final BoardTreeProofR24 tree;
        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a){
            this(t,o,chosen,count,p,rank,k,a,-1);
        }
        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session){
            this(t,o,chosen,count,p,rank,k,a,session,null);
        }
        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,
              BoardReferenceR24 prior){
            this(t,o,chosen,count,p,rank,k,a,session,prior,null);
        }
        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,
              BoardReferenceR24 prior,BoardChoiceProofR24 proof){
            this(t,o,chosen,count,p,rank,k,a,session,prior,proof,null);
        }
        Frame(int t,long o,int chosen,int count,double[] p,double[] rank,int[] k,double[] a,long session,
              BoardReferenceR24 prior,BoardChoiceProofR24 proof,BoardTreeProofR24 study){
            reference=prior;comparison=proof;tree=study;
            index=t;ordinal=o;selected=chosen;settled=count;modelVersion=session;
            values=p.clone();merit=rank.clone();mixture=a.clone();masks=k.clone();
        }
    }
    // A ticket contains only coordinates, submitted sets and probabilities.
    // It is sealed during prediction, before any access to that row's label.
    static final class Ticket {
        BoardJourneyR24.Stamp travel;
        BoardMotionTreeR24.Stamp tree;
        BoardSpectrumWindowsR24.Stamp spectrum;
        int issued;
        long due;
        final int[] row=new int[K],column=new int[K],context=new int[K],masks=new int[K];
        final double[] mass=new double[K],predictions=new double[SPANS.length*CELL],delta=new double[CELL];
        double energy,retention;
        double[] hidden;
        BoardChoiceR24.Receipt choice;
        BoardPreferenceR24.Receipt duel;
        BoardRoutingR24.Ballot ballot;
        BoardSignalR24.Stamp signal;
        BoardContestR24.Snapshot contest;
        BoardOrderR24.Receipt order;
        BoardNeuralR24.Evidence neural;
        BoardContrastR24.Stamp contrast;
        BoardInnovationR24.Stamp innovation;
        BoardCohortR24.Stamp cohort;
        BoardMotifR24.Stamp motif;
    }
    static final Comparator<Ticket> ORDER=Comparator.comparingLong((Ticket v)->v.due).thenComparingInt(v->v.issued);
    static final class View {
        final double[] first=new double[CELL],second=new double[4*CELL],support=new double[40];
        final double[] good=new double[K],expected=new double[K],trials=new double[K];
        final double retain;
        double n,clock=1.,credit,energy,realized;
        View(int span){retain=StrictMath.pow(.5,1./span);}
        void tick(){
            // Lazy exponential decay. Division by clock at deposit preserves
            // a unit deposit even when an earlier receipt arrives late.
            clock*=retain;
            if(clock<.000001){
                for(double[] vector:new double[][]{first,second,support,good,expected,trials})
                    for(int i=0;i<vector.length;i++)vector[i]*=clock;
                n*=clock;energy*=clock;realized*=clock;clock=1.;
            }
        }
        double add(Ticket q,int[] y,int age,boolean relation,boolean pool,int off){
            double arrival=age==0?1.:StrictMath.pow(retain,age);
            double weight=arrival/clock;
            // Online projection of the complete uncalibrated forecast
            // against a permutation. One outer product and one response
            // per draw. Never estimate a slope on the current outcome.
            if(q.energy>0.){
                double dot=0.;
                for(int i=0;i<K;i++)dot+=q.delta[i*K+y[i]-1];
                energy+=weight*q.energy;realized+=weight*dot;
            }
            double truth=0.;
            for(int i=0;i<K;i++){
                int value=y[i]-1,row=q.row[i],col=q.column[value];
                first[row*K+col]+=weight;
                if(relation){
                    int at=i+K*q.context[i];
                    support[at]+=weight;second[at*K+col]+=weight;
                }
                if(pool)second[i*K+col]+=weight;
                if(q.masks[i]==0)continue;
                double p=q.predictions[off+i*K+value];
                truth+=StrictMath.log(Math.max(1.e-12,K*p));
                trials[i]+=weight;expected[i]+=weight*q.mass[i];
                if((q.masks[i]&(1<<value))!=0)good[i]+=weight;
            }
            n+=weight;
            // One board, one loss. Outcomes within a draw are dependent.
            return arrival*truth/K;
        }
        double retention(){
            // Ridge shrinkage towards a weak response for sparse histories.
            // Centering on 1/K preserves both normalised permutation axes.
            return Math.min(1.,(.1+Math.max(0.,realized*clock))/(1.+energy*clock));
        }
        void distribution(Ticket q,boolean relation,boolean pool,int off){
            double denom=n*clock+20.;
            for(int i=0;i<K;i++){
                int row=q.row[i],at=i+K*q.context[i];
                for(int j=0;j<K;j++){
                    int col=q.column[j];
                    double p=(2.+first[row*K+col]*clock)/denom;
                    if(relation){
                        // Shrink sparse conditional rows towards the
                        // transported distribution; project onto both axes.
                        p=(24.*p+second[at*K+col]*clock)/(24.+support[at]*clock);
                    }else if(pool){
                        // Geometric opinion pool of the transformed and
                        // untransformed destination paths.
                        p=StrictMath.sqrt(p*(2.+second[i*K+col]*clock)/denom);
                    }
                    q.predictions[off+i*K+j]=p;
                }
            }
            if(relation||pool)balance(q.predictions,off);
        }
    }
    static void balance(double[] p,int offset){
        if(BoardMathR35.AVAILABLE)BoardMathR35.balance(p,offset);
        else balanceJava(p,offset);
    }
    static void balanceJava(double[] p,int offset){
        double[] norm=new double[K];
        for(int step=0;step<12;step++){
            Arrays.fill(norm,0.);
            for(int i=0;i<CELL;i++)norm[i%K]+=p[offset+i];
            double max=0.;
            for(int j=0;j<K;j++)max=Math.max(max,Math.abs(norm[j]-1.));
            for(int i=0;i<K;i++){
                double total=0.;int start=offset+i*K;
                for(int j=0;j<K;j++)total+=(p[start+j]/=norm[j]);
                for(int j=0;j<K;j++)p[start+j]/=total;
            }
            if(step>0&&max<1.e-9)break;
        }
    }
    static int top(double[] p,int start){
        int mask=0;
        for(int k=0;k<3;k++){
            int best=-1;
            for(int j=0;j<K;j++)if((mask&(1<<j))==0&&(best<0||p[start+j]>p[start+best]))best=j;
            mask|=1<<best;
        }
        return mask;
    }
    static double mass(double[] p,int start,int mask){
        double m=0.;for(int j=0;j<K;j++)if((mask&(1<<j))!=0)m+=p[start+j];
        return m;
    }
    static int best(double[] rank){
        int i=0;for(int j=1;j<K;j++)if(rank[j]>rank[i])i=j;
        for(int j=0;j<K;j++)if(j!=i&&rank[i]-rank[j]<=1e-12)return -1;
        return i;
    }
    static final class Stream {
        final PolicyAstR27.Node node;
        final boolean relation,pool;
        BoardAlignmentR24 alignment;
        BoardEpochR24 epoch;
        BoardJourneyR24 journey;
        BoardMotionTreeR24 motion;
        BoardSpectrumR24 spectrum;
        BoardJourneyR24.Shared movement;
        BoardPreferenceR24 preference;
        BoardMatchedR24 match;
        BoardBlendR24 fusion;
        ReplayDatasetR27 d;
        final View[] bank=new View[SPANS.length];
        final double[] alpha=new double[bank.length],p=new double[CELL],rank=new double[K];
        final int[] w=new int[K],scratch=new int[K];
        final PriorityQueue<Ticket> wait=new PriorityQueue<>(ORDER);
        final ArrayDeque<Ticket> reusable=new ArrayDeque<>();
        int receipts,prior;
        final FeatureCacheR27 input;
        final long version;
        Stream(PolicyAstR27.Node n,ReplayDatasetR27 data){this(n,data,null);}
        Stream(PolicyAstR27.Node n,ReplayDatasetR27 data,FeatureCacheR27 frame){
            input=n.modelPositions==0?null:frame;
            if(input!=null&&input.data!=data)throw new IllegalArgumentException("NEURAL_FIELD_HISTORY");
            version=input==null?-1:input.modelSourceVersion();
            node=n;String law=BoardPreferenceR24.base(n);
            relation=RELATION.equals(law);pool=POOL.equals(law);d=data;
            reset();
        }
        void reset(){reset(false);}
        private void reset(boolean carry){
            receipts=prior=0;journey=null;
            if(BoardBlendR24.blend(node)){
                if(fusion==null)fusion=new BoardBlendR24(node,d,input);
                else fusion.reset();
            }
            String law=BoardPreferenceR24.base(node);
            if(BoardSpectrumR24.kind(law))spectrum=spectrum==null?new BoardSpectrumR24(law):
                    new BoardSpectrumR24(law,spectrum.counts);
            if(!carry)motion=BoardMotionTreeR24.kind(law)?new BoardMotionTreeR24(BoardInteractionR24.OP.equals(law)):null;
            alignment=BoardInnovationR24.OP.equals(law)?new BoardInnovationR24():
                    BoardCohortR24.OP.equals(law)?new BoardCohortR24():
                    BoardMotifR24.OP.equals(law)?new BoardMotifR24():
                    BoardContrastR24.OP.equals(law)?new BoardContrastR24():
                    BoardNeuralR24.OP.equals(law)?new BoardNeuralR24():
                    BoardOrderR24.OP.equals(law)?new BoardOrderR24():
                    BoardProcessR24.supports(law)?new BoardProcessR24(law):
                    BoardAdaptiveR24.supports(law)?new BoardAdaptiveR24(law):
                    BoardSequenceR24.supports(law)?new BoardSequenceR24(law):BoardAlignmentR24.create(underlying(node));
            epoch=alignment instanceof BoardSequenceR24?((BoardSequenceR24)alignment).epoch:null;
            match=BoardMatchedR24.root(node)?new BoardMatchedR24(SiteContrastR24.root(node),PermutationCreditR24.root(node)):null;
            var source=match==null?node:BoardMatchedR24.restore(node);
            preference=BoardPreferenceR24.OP.equals(source.op)?new BoardPreferenceR24(source.ints[2]):null;
            for(int h=0;h<bank.length;h++)bank[h]=new View(SPANS[h]);
            Arrays.fill(alpha,1./bank.length);
            for(Ticket q:wait){
                if(q.contrast!=null)q.contrast.issued=-1;
                if(q.motif!=null)q.motif.issued=-1;
                if(q.cohort!=null)q.cohort.issued=-1;
                if(q.innovation!=null)q.innovation.issued=-1;
            }
            if(!carry){reusable.addAll(wait);wait.clear();}
        }
        void coordinate(Ticket q,int t){
            q.issued=t;
            map(d,t,node.ints[0],q.row,scratch);
            map(d,t,node.ints[1],w,scratch);
            for(int i=0;i<K;i++){
                q.column[d.draws[t-1][i]-1]=w[i];
                if(relation){
                    // Length of the cycle in the relative map L^-1 R.
                    // Compute it in the common coordinate system below.
                    scratch[q.row[i]]=i;
                }
            }
            if(relation)for(int i=0;i<K;i++){
                int j=scratch[w[i]],degree=1;
                while(j!=i&&degree<K){degree++;j=scratch[w[j]];}
                q.context[i]=degree==1?0:degree==2?1:degree<=4?2:3;
            }
            if(alignment instanceof BoardCohortR24)
                ((BoardCohortR24)alignment).context(q,d.draws[t-1]);
            if(alignment instanceof BoardMotifR24)
                ((BoardMotifR24)alignment).context(q,d.draws[t-1]);
            if(alignment instanceof BoardProcessR24)
                ((BoardProcessR24)alignment).context(q,d.draws[t-1]);
            if(alignment instanceof BoardSequenceR24)
                ((BoardSequenceR24)alignment).context(q,d.draws[t-1],alpha);
            if(alignment instanceof BoardAdaptiveR24)
                ((BoardAdaptiveR24)alignment).context(q,d.draws[t-1]);
            Arrays.fill(q.masks,0);q.energy=0.;
            if(q.tree!=null)q.tree.issued=-1;
            if(q.spectrum!=null)q.spectrum.issued=-1;
            // This ticket has left the pending queue or never entered it.
            if(q.signal!=null)q.signal.time=-1;
        }
        void learn(Ticket q,int[] y,int t){
            if(fusion!=null){
                fusion.learn(q,y,t);++receipts;LearningStepsR24.observed(t);return;
            }
            if(journey!=null)journey.reveal(q,y,t);
            if(motion!=null)motion.reveal(q,y,t);
            if(spectrum!=null)spectrum.reveal(q,y,t);
            if(match!=null)match.settle(q,y,t);
            if(preference!=null)preference.settle(q,y,t);
            if(alignment instanceof BoardProcessR24)((BoardProcessR24)alignment).reveal(q,y,t);
            else if(alignment instanceof BoardAdaptiveR24)((BoardAdaptiveR24)alignment).reveal(q,y,t);
            else if(alignment instanceof BoardAssignmentR24)((BoardAssignmentR24)alignment).reveal(q,y,t);
            else if(alignment!=null)alignment.learn(q,y);
            double max=-Double.MAX_VALUE;
            for(int h=0;h<bank.length;h++){
                double score=bank[h].add(q,y,t-q.issued-1,relation,pool,h*CELL);
                // Predictive likelihood with a switching prior. A poor
                // model loses mass but can recover under changed dynamics.
                alpha[h]=StrictMath.log(alpha[h])+score;
                max=Math.max(max,alpha[h]);
            }
            double total=0.;
            for(int h=0;h<bank.length;h++)total+=(alpha[h]=StrictMath.exp(alpha[h]-max));
            for(int h=0;h<bank.length;h++)alpha[h]=.99*alpha[h]/total+.01/bank.length;
            ++receipts;LearningStepsR24.observed(t);
        }
        // Risk-adjust each position with its own previously submitted hit
        // residual and disagreement between short and slow models. This is
        // a relative ranking, not a calibrated probability of future profit.
        int forecast(Ticket q){
            if(alignment instanceof BoardNeuralR24){
                if(!current()||!((BoardNeuralR24)alignment).load(input,q.issued)||!current()){
                    // The geometry may learn the arriving permutation. A
                    // missing publication has no neural sample or action.
                    Arrays.fill(p,Double.NaN);Arrays.fill(rank,Double.NaN);
                    return -1;
                }
            }
            if(journey!=null)journey.prepare(q,d);
            Arrays.fill(p,0.);
            for(int h=0;h<bank.length;h++){
                bank[h].distribution(q,relation,pool,h*CELL);
                if(journey!=null)journey.bank[h].apply(q.travel,h,q.predictions);
                for(int k=0;k<CELL;k++)p[k]+=alpha[h]*q.predictions[h*CELL+k];
            }
            if(alignment!=null)alignment.score(q,p);
            // Local fits have already projected both endpoint responses. A
            // second scalar multiplier would erase their signed contrasts.
            boolean local=alignment instanceof BoardAdaptiveR24;
            // Applying the scalar calibration again would change the
            // marginals of the declared assignment distribution.
            boolean ordered=alignment instanceof BoardAssignmentR24;
            boolean calibrated=local||ordered||epoch!=null;
            double slope=calibrated?1.:0.;
            if(!calibrated)for(int h=0;h<bank.length;h++)slope+=alpha[h]*bank[h].retention();
            for(int k=0;k<CELL;k++){
                double delta=q.delta[k]=p[k]-1./K;
                q.energy+=delta*delta;
                p[k]=1./K+slope*delta;
            }
            if(motion!=null)motion.forecast(q,d,journey,p,alpha);
            if(spectrum!=null)spectrum.forecast(q,d.draws[q.issued-1],p);
            for(int i=0;i<K;i++){
                int mask=q.masks[i]=top(p,i*K);
                double m=q.mass[i]=mass(p,i*K,mask),dispersion=0.,reliability=0.,consensus=m;
                if(alignment!=null||spectrum!=null&&q.spectrum.mix>0.||motion!=null&&q.tree!=null&&q.tree.issued==q.issued&&q.tree.mix>0.){
                    consensus=0.;
                    for(int h=0;h<bank.length;h++)
                        consensus+=alpha[h]*(.3+slope*(mass(q.predictions,h*CELL+i*K,mask)-.3));
                }
                for(int h=0;h<bank.length;h++){
                    double delta=.3+slope*(mass(q.predictions,h*CELL+i*K,mask)-.3)-consensus;
                    View b=bank[h];
                    dispersion+=alpha[h]*delta*delta;
                    reliability+=alpha[h]*(b.good[i]-b.expected[i])*b.clock/(b.trials[i]*b.clock+32.);
                }
                double risk=epoch!=null?epoch.uncertainty(i,mask,m):local?BoardAdaptiveR24.disagreement(q,i,mask):StrictMath.sqrt(dispersion);
                if(ordered){
                    var s=q.order.calibration;
                    q.order.unadjusted[i]=m-s.share*risk;
                    rank[i]=q.order.unadjusted[i]+s.adjusted[i];
                }else rank[i]=m+Math.min(0.,reliability)-risk;
            }
            if(ordered)((BoardAssignmentR24)alignment).choice.compare(q.order,rank);
            if(preference!=null)preference.predict(q,p,alpha,rank,d.ordinals[q.issued]);
            if(ordered)for(int i=0;i<K;i++)rank[i]=Math.max(-2.,rank[i]);
            if(match!=null)match.predict(q,p,rank,d.ordinals[q.issued]);
            return best(rank);
        }
        /** Advance only on arrivals known strictly before the target. The caller
         * can project a complete ten-row diagnostic even on an exact rank tie. */
        long lastCutoff=-1;
        int next,chosen=-1,consumed;
        boolean current(){
            return node.modelPositions==0||input!=null&&input.data==d&&input.modelSourceVersion()==version;
        }
        // Only a frozen TRAIN comparison may keep fitted coefficients
        // through an ordinal break. Ordinary replay, online learning and
        // issuance still discard the entire stream. Never transfer a reader,
        // delayed label, ticket, path history or a stateful controller.
        private boolean comparisonLockedR35;
        int fixedBreaksR35;
        Ticket fixedR35(int t){
            if(!wait.isEmpty())throw new IllegalStateException("R35_UNSETTLED_FIXED_TRAIN");
            comparisonLockedR35=true;
            return advance(null,t,false);
        }
        private boolean restartFixedR35(int t,long cutoff){
            if(!comparisonLockedR35||receipts<24||d.consecutive(t,1)
                    ||!d.legacyIdentityR31&&(lastCutoff<=0||cutoff<=lastCutoff))return false;
            String law=node.op;
            if(!(TRANSPORT.equals(law)||RELATION.equals(law)||POOL.equals(law)||
                    EXCHANGE.equals(law)||COMPATIBLE.equals(law)||BoardAdaptiveR24.supports(law)))return false;
            if(fusion!=null||motion!=null||spectrum!=null||preference!=null||match!=null
                    ||epoch!=null||input!=null||!wait.isEmpty())throw new IllegalStateException("R35_FIXED_LAW");
            // bank, alpha and the local regression/assignment estimates
            // are fitted constants from the prefix. Path features restart
            // cold with the new segment. No model can train in this mode.
            reusable.clear();journey=null;prior=0;fixedBreaksR35++;
            return true;
        }
        Ticket advance(int[][] labels,int t,boolean collect){
            if(comparisonLockedR35&&(collect||labels!=null||!wait.isEmpty()))
                throw new IllegalStateException("R35_FROZEN_REFIT");
            if(t!=next++)throw new IllegalStateException("R24_BOARD_ORDER");
            chosen=-1;
            long cutoff=d.causal.before(t);
            if(BoardQueueR24.reset(d,t,lastCutoff,cutoff)&&!restartFixedR35(t,cutoff)){
                boolean carry=motion!=null&&BoardMotionTreeR24.bridge(d,t,lastCutoff,cutoff);
                if(carry)motion.resume(d,t);
                reset(carry);
            }
            lastCutoff=cutoff;
            if(!d.legacyIdentityR31&&cutoff<=0){
                if(fusion!=null)fusion.skip(this,labels,t);
                return null;
            }
            if(BoardJourneyR24.direct(node)){
                boolean cross=BoardScalePathR24.active(node);
                if(movement!=null)movement.verify(d,t,cross);
                if(journey==null)journey=new BoardJourneyR24(cross,movement);
                if(movement==null)journey.history.advance(d,t);
                else if(journey.history!=movement.history)throw new IllegalStateException("R24_SHARED_RESET");
            }
            if(fusion!=null)fusion.tick();
            else for(View b:bank)b.tick();
            while(!wait.isEmpty()&&(d.legacyIdentityR31||wait.peek().due<=cutoff)){
                // Releasing delayed publications can train many complete
                // boards in one origin. Yield before removing the next.
                if(wait.size()>1)CooperativeContinuationR26.poll();
                Ticket q=wait.remove();
                if(q.issued>=t)throw new IllegalStateException("R24_BOARD_EARLY");
                if(motion!=null&&q.issued<motion.segment){
                    int before=motion.settled;
                    motion.pending(q,labels,t);
                    consumed+=motion.settled-before;
                }else{learn(q,labels[q.issued],t);consumed++;}
                reusable.addLast(q);
            }
            Ticket q;
            if(fusion!=null){
                q=reusable.isEmpty()?new Ticket():reusable.removeLast();
                if(!fusion.forecast(this,q,labels,t,collect)){reusable.addLast(q);return null;}
                if(receipts>=24)chosen=best(rank);
            }else{
                int need=need(node);
                if(fixedBreaksR35>0)need=Math.max(24,need);
                if(visible(d,t,need)<need)return null;
                q=reusable.isEmpty()?new Ticket():reusable.removeLast();
                coordinate(q,t);
                if(receipts>=24)chosen=forecast(q);
            }
            if(!collect||!BoardQueueR24.receivable(d,t)){
                if(q.contrast!=null)q.contrast.issued=-1;
                if(q.motif!=null)q.motif.issued=-1;
                if(q.cohort!=null)q.cohort.issued=-1;
                if(q.innovation!=null)q.innovation.issued=-1;
                reusable.addLast(q);
            }else{
                if(epoch!=null)epoch.seal(q);
                q.due=d.legacyIdentityR31?t:d.knownAtR31[t];wait.add(q);
            }
            return receipts>=24&&(node.modelPositions==0||q.masks[0]!=0)?q:null;
        }
        void emit(Tape tape,int[][] labels,int t,double[] out,boolean collect,boolean capture){
            var q=advance(labels,t,collect);
            if(q==null||chosen<0)return;
            int physical=chosen+1;
            tape.rows.capture(t,p,q.masks);
            if(q.order!=null){
                if(tape.order==null)tape.order=new BoardOrderAuditR24.Sketch(tape.position.length);
                tape.order.put(q);
            }
            tape.position[t]=(byte)physical;tape.scored++;
            if(match!=null){
                if(tape.parentScore==null){
                    tape.parentScore=new double[tape.position.length];
                    tape.reasons=new byte[tape.position.length];
                }
                tape.reasons[t]=q.signal.reason;
                tape.parentScore[t]=q.signal.originalMass;
            }
            if(q.signal!=null||preference!=null&&preference.route!=null&&q.ballot!=null){
                if(tape.originalSite==null)tape.originalSite=new byte[tape.position.length];
                int origin=q.signal==null?q.ballot.pick[BoardRoutingR24.ANCHOR]:q.signal.anchor;
                tape.originalSite[t]=(byte)(origin+1);
            }
            if(prior!=0&&prior!=physical)tape.switches++;
            prior=physical;
            System.arraycopy(p,chosen*K,out,t*K,K);
            if(capture){
                double[] shown=epoch!=null?epoch.durations:alignment instanceof BoardInnovationR24?((BoardInnovationR24)alignment).share:
                        alignment instanceof BoardCohortR24?((BoardCohortR24)alignment).weight:
                        alignment instanceof BoardMotifR24?((BoardMotifR24)alignment).weight:
                        alignment instanceof BoardContrastR24?((BoardContrastR24)alignment).weight:
                        alignment instanceof BoardProcessR24?((BoardProcessR24)alignment).shares(alpha):alpha;
                tape.last=new Frame(t,d.ordinals[t],physical,receipts+(motion==null?0:motion.carried),p,rank,q.masks,shown,version,BoardReferenceR24.capture(q),
                        BoardChoiceProofR24.capture(q,epoch),BoardTreeProofR24.capture(q,this));
            }
        }
        Tape run(int[][] labels,int end,double[] out,boolean frozen){
            Tape tape=new Tape(end);tape.holdLearning=frozen;
            Arrays.fill(out,Double.NaN);
            for(int t=0;t<end;t++){
                if((t&7)==0)CooperativeContinuationR26.poll();
                emit(tape,labels,t,out,!frozen&&t+1<end,t==end-1);
            }
            tape.observations=consumed;
            return tape;
        }
    }
    static long bytes(PolicyAstR27.Node n,ReplayDatasetR27 data,int end){
        return new WindowCost(data,end).bytes(n);
    }
    // Compute the timing envelope once for every lag depth, independently
    // of outcomes, then charge the actual child programs and merge state.
    static final class WindowCost {
        private final int end;
        private final BoardQueueR24 queue;
        private final ReplayDatasetR27 source;
        private BoardQueueR24 pending;
        WindowCost(ReplayDatasetR27 d,int n){source=d;end=n;queue=new BoardQueueR24(d,n);}
        long bytes(PolicyAstR27.Node n){
            int peak=queue.peak(need(n));
            if(BoardBlendR24.blend(n)){
                // The combiner waits for both arms. It does not contain
                // a third copy of either endpoint's learner. Each arm owns
                // its own feedback queue, even when parents have different
                // lag requirements. Keep a separate full combiner reserve.
                return storage(end,peak,false,false,false)
                        +bytes(BoardBlendR24.arm(n,0))+bytes(BoardBlendR24.arm(n,1));
            }
            if(BoardMotionTreeR24.member(n)){
                if(pending==null)pending=new BoardQueueR24(source,end,true);
                peak=pending.peak(need(n));
            }
            long base=storage(end,peak,BoardMotifR24.member(n),BoardCohortR24.member(n),BoardInnovationR24.member(n));
            if(BoardJourneyR24.direct(n))base+=BoardJourneyR24.bytes(peak);
            if(BoardScalePathR24.active(n))base+=BoardScalePathR24.extra(peak);
            if(BoardSpectrumR24.member(n))base+=BoardSpectrumR24.reserve(peak);
            if(BoardMotionTreeR24.member(n))base+=BoardMotionTreeR24.reserve(end,peak,BoardInteractionR24.member(n));
            if(BoardEpochR24.member(n))base+=BoardEpochR24.EXTRA+BoardEpochR24.TICKET*(peak+3L);
            if(BoardAssignmentR24.covers(n))base+=8L*(end+2);
            if(BoardGeometryR24.supports(BoardPreferenceR24.base(n)))base+=BoardGeometryR24.HEAP;
            base+=PermutationCreditR24.arms(n)*PermutationCreditR24.HEAP;
            base+=SiteContrastR24.arms(n)*(SiteContrastR24.HEAP+64L*(end+2));
            if(BoardMatchedR24.member(n))base+=(48L<<10)+10L*(end+2);
            if(BoardSignalR24.member(n))base+=24L<<10;
            if(BoardRoutingR24.member(n))base+=48L<<10;
            return base;
        }
    }
    static long bytes(ReplayDatasetR27 data,int end){return bytes(data,end,false);}
    static long bytes(ReplayDatasetR27 data,int end,boolean motif){return bytes(data,end,motif,false);}
    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort){
        return bytes(data,end,motif,cohort,false);
    }
    static long bytes(ReplayDatasetR27 data,int end,boolean motif,boolean cohort,boolean innovation){
        // Before a path is chosen assume the least restrictive lookback.
        return storage(end,new BoardQueueR24(data,end).peak(1),motif,cohort,innovation);
    }
    static long storage(int end,int peak,boolean motif,boolean cohort,boolean innovation){
        return (304L<<10)+21L*(end+2)+24576L*(peak+3)
                +(innovation?BoardInnovationR24.EXTRA+BoardInnovationR24.TICKET*(peak+3):0L)
                +(cohort?BoardCohortR24.EXTRA+BoardCohortR24.TICKET*(peak+3):0L)
                +(motif?BoardMotifR24.EXTRA+BoardMotifR24.TICKET*(peak+3):0L);
    }
    static Tape evaluate(PolicyAstR27.Node node,FeatureCacheR27 f,int target,int[][] labels,
                         int end,double[] out,boolean critical,boolean frozen){
        if(!valid(node)||target!=DOMAIN||end<0||end>f.data.size()||labels.length<end||
                out.length!=f.data.size()*K||ReplayEvaluatorR27.allowedRowsR24(end)!=end)
            throw new IllegalArgumentException("R24_BOARD_INPUT");
        var req=f.memoryBudgetR31().tryAcquire(node.op,critical?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,
                bytes(node,f.data,end),()->Thread.currentThread().isInterrupted());
        if(!req.acquired())throw new MemoryBudgetR31.CapacityWait(req.reason);
        try(var lease=req.lease){
            var stream=new Stream(node,f.data,f);
            Tape result=stream.run(labels,end,out,frozen);
            if(!stream.current())throw new ModelSurfaceProviderR30.Blocked("PUBLICATION_CHANGED_DURING_BOARD");
            return result;
        }
    }
}
