package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.TripleFitR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24.*;

/** The same cell and outcome are seen by the lower-order control, two
 * whole-history alternatives, a replaceable learner and induced laws. A reset creates
 * a new challenger, never a new policy identity. Only real issue-time
 * tickets can change the selected head. Neither training a previously
 * unavailable transition nor winning on an unissued counterfactual
 * can promote it. This switch is internal to a single prediction. */
final class TripleSwitchR24 {
    static final int BASE=0,JOINT=1,PARITY=2,LOCAL=3,LEARNED=4,HEADS=6,WIDTH_P=K*HEADS;
    final TripleFitR24[] learner=new TripleFitR24[LEARNED];
    // One induced incumbent can remain live while a new truth table is
    // constructed and learns on its own prospective record. These slots
    // bound simultaneous state, not the number of laws over the stream.
    static final int TAG=1<<14;
    final ResponsePartitionR24[] generated={new ResponsePartitionR24(),new ResponsePartitionR24()};
    final int[] births=new int[2];
    int turn;
    final Cut cut;
    final double[] edge=new double[HEADS];
    int epoch,version,selected,trades,challenged;
    double loss,peak;
    private final SetReliabilityR24[] curve=new SetReliabilityR24[HEADS];
    private final RankDuelR24[] duel=new RankDuelR24[HEADS];
    private final boolean original,scale;
    TripleSwitchR24(Cut mode){this(mode,10000);}
    TripleSwitchR24(Cut mode,int limit){
        original=mode==Cut.ORIGINAL||mode==Cut.LOG_SCALED;
        scale=mode!=Cut.NO_SCALE&&mode!=Cut.ORIGINAL;
        for(int j=0;j<HEADS;j++){
            curve[j]=new SetReliabilityR24(mode==Cut.ROOT_ONLY);
            duel[j]=new RankDuelR24(limit);
        }
        cut=mode;
        int allowed=EVERYTHING;
        if(cut==Cut.LOWER)allowed=LOWER;
        if(cut==Cut.MAIN)allowed=1|2|4|16;
        if(cut==Cut.NO_MAIN)allowed&=~(2|4|16);
        if(cut==Cut.NO_PAIR)allowed&=~((1<<3)|(1<<5)|(1<<6));
        if(cut==Cut.DROP_A)allowed=without(0);
        if(cut==Cut.DROP_B)allowed=without(1);
        if(cut==Cut.DROP_C)allowed=without(2);
        learner[BASE]=new TripleFitR24(allowed&LOWER);
        learner[JOINT]=new TripleFitR24(allowed);
        learner[PARITY]=new TripleFitR24(allowed&MIXED);
        learner[LOCAL]=new TripleFitR24(allowed);
        clear();
    }
    void clear(){
        for(var h:learner)h.clear();
        for(var h:curve)h.clear();
        for(var h:generated)h.clear();
        turn=0;Arrays.fill(births,0);
        for(var h:duel)h.clear();
        selected=cut==Cut.ALWAYS_JOINT?JOINT:BASE;
        epoch++;version++;trades=challenged=0;
        Arrays.fill(edge,0.);loss=peak=0.;
    }
    void forecast(int cell,double[] ticket,int at){
        for(int i=0;i<LEARNED;i++)learner[i].issue(cell,ticket,at+i*K);
        for(int i=LEARNED;i<HEADS;i++)generated[i-LEARNED].issue(cell,ticket,at+i*K);
    }
    void fit(int cell,double[] ticket,int at,int slot,int issuedEpoch){
        for(int i=0;i<LEARNED;i++)if(i!=LOCAL||issuedEpoch==epoch)
            learner[i].update(cell,ticket,at+i*K,slot,cut!=Cut.NO_RANK,cut!=Cut.DIAGONAL);
    }
    double seal(double[] p,int at,int[] keys,int pos){
        for(int j=0;j<HEADS;j++){
            int code=curve[j].seal(p,at+K*j);
            require(code<TAG);
            if(j>=LEARNED){
                var child=generated[j-LEARNED];
                code=child.size==0?0:code+TAG*child.version;
            }
            keys[pos+j]=code;
        }
        return scale?curve[selected].shrink(keys[pos+selected]&(TAG-1)):1.;
    }
    private boolean current(int j,int key,boolean fresh){
        if(j<LEARNED)return j!=LOCAL||fresh&&cut!=Cut.NO_LOCAL;
        var child=generated[j-LEARNED];
        return child.size>0&&child.version==key/TAG;
    }
    void induce(MatrixBreakR24 signal,MatrixBreakR24.Window window,ResponsePartitionR24.Compiler compiler,Audit a){
        var program=compiler.propose(window.old.response,window.now.response,
                cut==Cut.NO_PARTITION?1:learner[JOINT].mask,cut!=Cut.NO_TRANSFER);
        a.regimes++;
        if(signal.channel<MatrixBreakR24.PAIRS)a.singles++;
        else if(signal.channel<MatrixBreakR24.PRODUCTS)a.links++;
        else if(signal.channel<MatrixBreakR24.TESTS)a.products++;
        else a.shocks++;
        a.lastChannel=signal.channel;a.lastSpan=signal.span;a.lastGroups=program.size;
        a.lastCode=program.code();a.lastDebt=signal.gain;a.lastVolume=window.now.n;
        // A constant output table is a negative control, not a new
        // mechanism. Leave both existing conditional laws undisturbed.
        if(program.size<2&&cut!=Cut.NO_PARTITION)return;
        int lane=selected>=LEARNED?1-(selected-LEARNED):turn;
        turn=1-lane;
        int j=LEARNED+lane;
        require(selected!=j);
        var child=generated[lane];child.install(program);
        require(child.version<Integer.MAX_VALUE/TAG);
        births[lane]++;curve[j].clear();duel[j].clear();
        if(program.size>1)a.partitioned++;
        if(compiler.inherited)a.transfers++;
    }
    void settle(int cell,double[] p,int at,int slot,int issuedEpoch,int issuedVersion,int head,
                Audit a,int[] keys,int pos,double factor){
        boolean fresh=issuedEpoch==epoch;
        if(!fresh)a.stale++;
        fit(cell,p,at,slot,issuedEpoch);
        double reference=p[at+slot+head*K];
        a.codeLoss-=StrictMath.log(factor*reference+(1.-factor)/K);
        a.jointGain+=StrictMath.log(p[at+slot+JOINT*K]/p[at+slot+BASE*K]);
        int set=keys[pos+head]&SetReliabilityR24.MASK;
        if(set!=0){
            double raw=SetReliabilityR24.mass(set,p,at+head*K);
            double adjusted=SetReliabilityR24.BASE+factor*(raw-SetReliabilityR24.BASE);
            int win=(set>>slot)&1;
            a.ranked++;a.wins+=win;a.expected+=raw;a.adjusted+=adjusted;
            a.rawSquared+=(raw-win)*(raw-win);a.finalSquared+=(adjusted-win)*(adjusted-win);
        }
        // The epoch stored on each issued forecast binds the recipient.
        // A replacement can never collect the previous rule's feedback.
        for(int j=0;j<HEADS;j++)if(current(j,keys[pos+j],fresh)){
            if(scale)curve[j].learn(keys[pos+j]&(TAG-1),p,at+j*K,slot);
            if(j>=LEARNED){generated[j-LEARNED].learn(cell,slot);a.lawUpdates++;}
        }
        if(cut==Cut.ALWAYS_JOINT||cut==Cut.NO_SWITCH)return;
        if(issuedVersion!=version){
            // No late votes against a successor absent at issue time.
            a.outdated++;return;
        }
        require(selected==head&&reference>0.);
        int next=head;
        double best=0.;
        for(int j=0;j<HEADS;j++)if(j!=head&&current(j,keys[pos+j],fresh)){
            double rank;
            if(original){
                edge[j]+=StrictMath.log(p[at+slot+j*K]/reference);
                rank=edge[j];
            }else{
                var test=duel[j];
                int before=test.size;
                rank=test.pay(set,keys[pos+j]&SetReliabilityR24.MASK,slot,cut!=Cut.NO_INTERVAL);
                if(test.size!=before)a.decisive++;
            }
            if(!original&&j==LOCAL)rank-=StrictMath.log1p(challenged);
            if(j>=LEARNED)rank-=StrictMath.log1p(births[j-LEARNED]);
            if(rank>best){best=rank;next=j;}
        }
        if(fresh&&head!=LOCAL&&cut!=Cut.NO_LOCAL){
            loss+=StrictMath.log(reference/p[at+slot+LOCAL*K]);peak=Math.min(loss,peak);
        }
        int readers=LEARNED;
        for(var reader:generated)if(reader.size>0)readers++;
        double debt=StrictMath.log((readers-1.)*(trades+1.)*(trades+2.));
        if(next!=head&&best>debt+(original&&next==LOCAL?StrictMath.log1p(challenged):0.)){
            if(!original){
                var test=duel[next];
                require(test.last*2>test.n&&test.n>=2);
                a.support+=test.n;a.positive+=test.last;if(test.from>0)a.recent++;
            }
            if(next>=LEARNED)a.lawSwitches++;
            selected=next;version++;trades++;a.switches++;
            Arrays.fill(edge,0.);loss=peak=0.;
            for(var r:duel)r.clear();
        }
        if(cut==Cut.NO_LOCAL||cut==Cut.NO_RESET||selected==LOCAL)return;
        if(head==LOCAL||loss-peak>StrictMath.log(K*(challenged+1.)*(challenged+2.))){
            // Discard every unsettled comparison for the retired local
            // reader. Its pending tickets cannot train a fresh reader.
            learner[LOCAL].clear();curve[LOCAL].clear();duel[LOCAL].clear();
            epoch++;challenged++;a.resets++;
            edge[LOCAL]=loss=peak=0.;
        }
    }
}
