package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.FrozenRouteLedger.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import com.ethk3.novaonepro.research.slowstage.TrialStoreR35;
import com.ethk3.novaonepro.research.slowstage.TrialStoreR35.Seal;
import com.ethk3.novaonepro.research.slowstage.overlay.InlineDelta;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import java.util.function.LongSupplier;
import static com.ethk3.novaonepro.TrialStateR35.*;
import static com.ethk3.novaonepro.ShadowFrameR35.GAME;

/** Main-thread free. Invoked only by the existing serial shadow owner. */
final class TrialPipelineR35 {
    private final LongSupplier wall,mono,skew;
    // Two slots cover a new early input and its preceding feedback. Keep
    // only immutable, pre-label features. Checkpoints, scores, prior pulses
    // and visibility receipts are re-read and evaluated on every use.
    private final Features features=new Features();
    private static final class Features {
        private final LinkedHashMap<String,Input> rows=new LinkedHashMap<>(4,.75f,true);
        Input input(ShadowFrameR35 frame,Seal seal){
            String key=FrozenRouteLedger.ABI+"|"+seal.digest+"|"+frame.id+"|"+frame.source.id;
            Input hit=rows.get(key);
            if(hit!=null){
                need(hit.bank.matrix.source.equals(frame.source.id)&&hit.bank.matrix.issue.equals(frame.target)
                    &&hit.cut==seal.cut&&hit.due==StageClock.due(seal.issue),"FEATURE_CLOCK");
                return hit;
            }
            Input fresh=new Input(frame.source,frame.lane);
            if(rows.size()>=2)rows.remove(rows.keySet().iterator().next());
            rows.put(key,fresh);
            return fresh;
        }
    }
    private String session;
    private long seed;
    private Prepared pending;
    private String visited;
    private String priorProof;
    private Decision priorForecast;
    private void remember(String proof,Decision prediction){
        priorProof=proof;priorForecast=prediction;
    }
    TrialPipelineR35(LongSupplier wall,LongSupplier mono,LongSupplier skew){
        this.wall=wall;this.mono=mono;this.skew=skew;
    }
    void start(StageClock ledger,String session){
        features.rows.clear();this.session=session;pending=null;visited=null;seed=0;remember(null,null);
        seed=ledger.seed(SCOPE,TrialStateR35.ABI,new TrialStateR35.Models().encode());
    }
    private static String identity(ShadowFrameR35 f,String prior,long published,long seen){
        return StatsR27.sha256(SCOPE+'|'+f.id+'|'+f.session+'|'+f.source.id+'|'+prior+'|'+published+'|'+seen);
    }
    private static boolean early(ShadowFrameR35 f){return f.lane==Lane.EARLY&&f.source.depth>=24;}
    private static String eligibility(StageClock ledger,ShadowFrameR35 f,TrialStoreR35.Snapshot snap,
                                      TrialStateR35.Models models,long at,String previous){
        if(!early(f))return "RESEARCH_BACKGROUND";
        if(snap.head==null)return "COLD_PARENT";
        if(!models.continuous()||models.through!=StageClock.due(f.target)-120000L)return "GAP";
        if(snap.debts!=1||snap.pending==null)return "QUEUE";
        var s=snap.pending;
        if(!previous.equals(s.issue)||!GAME.equals(s.game)||snap.last==null||!s.issue.equals(snap.last.issue))
            return "NOT_ADJACENT";
        var prior=ledger.trials().input(previous,s.lane);
        if(prior==null||!prior.session.equals(f.session)||!prior.frame.equals(s.frameId))return "SESSION";
        if(s.firstVisible!=f.source.first||s.received>=at||snap.ack>=at||s.received>snap.ack
            ||s.settled>s.received||s.completed>=s.firstVisible)return "VISIBILITY";
        Models.Draw tail=f.source.history().get(f.source.depth-1);
        if(!tail.issue.equals(previous)||!DrawHashR36.sha256V2(tail).equals(s.drawHash))return "REVISION";
        int[] y=truth(s);
        for(int k=0;k<10;k++)if(tail.numbers[k]!=y[k]+1)return "DRAW";
        return "ELIGIBLE";
    }
    Seal capture(StageClock ledger,SQLiteDatabase db,ShadowFrameR35 f){
        need(seed>0&&f.session.equals(session),"SESSION");
        long at=wall.getAsLong();
        if(at>=f.source.cutoff||at<=seed)return null;
        String previous=TargetIssueResolver.previous(f.target);
        var store=ledger.trials();
        var snap=store.snapshot(f.target,previous,at,early(f)&&store.needsSelection());
        TrialStateR35.Models m=TrialStateR35.Models.from(snap.head);
        String version=snap.head==null?"seed":snap.head.version;
        long published=snap.head==null?seed:snap.head.published;
        Prior history=Prior.last(snap.last,snap.projected).prepare(at,snap.observations,early(f));
        String why=eligibility(ledger,f,snap,m,at,previous);
        String sample="";
        if("ELIGIBLE".equals(why)){
            ShadowLearningR35.check(db,ledger,snap.pending,at);
            sample=sample(snap.pending,snap.ack,snap.last.digest,snap.projected==null?"":snap.projected.digest);
        }
        long end=wall.getAsLong();
        if(end<at||end>=f.source.cutoff)return null;
        var b=new Binding(history,m.digest(),why,sample,snap.ack,previous,identity(f,version,published,end));
        return new Seal(f.target,f.lane,f.id,version,published,end,f.source.cutoff,f.deadline,session,b.encode());
    }

    static final class Prepared {
        final Seal seal;
        final Binding binding;
        final TrialStateR35.Models models;
        final ShadowFrameR35 frame;
        final Decisions ordinary;
        Decision frozen;
        Prepared(StageClock ledger,Seal seal,ShadowFrameR35 frame,Features cache){
            this.seal=seal;this.frame=frame;binding=Binding.decode(seal);
            need(frame.id.equals(seal.frame)&&frame.target.equals(seal.issue)&&frame.lane==seal.lane
                &&frame.session.equals(seal.session)&&frame.source.cutoff==seal.cut&&frame.deadline==seal.deadline
                &&binding.identity.equals(identity(frame,seal.prior,seal.published,seal.observed))
                &&binding.previous.equals(TargetIssueResolver.previous(frame.target)),"BINDING");
            var checkpoint=ledger.trials().model(seal.prior);
            need(checkpoint==null||checkpoint.published==seal.published,"PUBLISHED");
            models=TrialStateR35.Models.from(checkpoint);
            Input input=cache==null?new Input(frame.source,frame.lane):cache.input(frame,seal);
            ordinary=new Decisions(seal.digest,binding,models,input);
        }
        void verify(TrialStoreR35.Record recorded){
            need(recorded!=null&&seal.issue.equals(recorded.issue)&&binding.reason.equals(recorded.reason)
                &&recorded.returned<=frame.deadline&&recorded.returned>=seal.observed
                &&Arrays.equals(ordinary.encode(),unpack(recorded.copy())),"REPLAY");
        }
    }
    // For a historical projection, reproduce its inference using only the
    // now independently published, byte-equal posterior of its previous
    // sample. Temporary state is never saved as a checkpoint.
    static Decisions replay(StageClock ledger,StageClock.Sample s){
        return replay(ledger,s,null);
    }
    Decisions replayLive(StageClock ledger,StageClock.Sample s){
        return replay(ledger,s,features);
    }
    private static Decisions replay(StageClock ledger,StageClock.Sample s,Features cache){
        var store=ledger.trials();
        var frame=ShadowFrameR35.read(ledger,GAME,s.issue,s.lane);
        need(frame.id.equals(s.frameId)&&frame.version.equals(s.frozenVersion)&&s.depth==frame.source.depth
            &&ledger.selectedLane(GAME,s.issue)==s.lane,"REPLAY_FRAME");
        var p=new Prepared(ledger,store.input(s.issue,s.lane),frame,cache);
        p.verify(store.action(s.issue));
        var projection=store.projection(s.issue);
        if(!projected(projection))return p.ordinary;
        need(p.binding.sample.equals(projection.sample)&&"ELIGIBLE".equals(p.binding.reason),"PROJECTION_SAMPLE");
        String ver=store.versionFor(p.binding.previous);
        need(ver!=null,"PREVIOUS_PENDING");
        var previous=store.model(ver);
        need(previous.prior.equals(p.seal.prior),"PROJECTION_ORDER");
        var used=TrialStateR35.Models.from(previous).get(Arm.inline);
        need(StatsR27.sha256(used.encode()).equals(projection.temporary),"PROJECTION_POSTERIOR");
        Decision d=Decisions.run(used,p.ordinary.input,p.binding.history);
        need(Arrays.equals(projectedBytes(p.seal.digest,d),projection.copy()),"PROJECTION_ACTION");
        return p.ordinary.projectedDecision(d);
    }
    private static void veto(SQLiteDatabase db,StageClock ledger,Prepared p){
        p.frame.source.compare(db);
        need(ShadowPipelineR35.unopened(db,p.frame.target)&&!ledger.quarantined(GAME)
            &&p.seal.prior.equals(ledger.trials().head()),"REVISED");
    }
    private void stable(long began,long start,long now){
        need(now>=began&&LiveWindowR35.stable(skew.getAsLong())
            &&LiveWindowR35.stable(now-began-(mono.getAsLong()-start)),"CLOCK");
    }
    void act(StageClock ledger,SQLiteDatabase db,String target,Lane lane,Map<String,Object> out){
        String visit=target+"-"+lane;
        if(visit.equals(visited))return;
        var store=ledger.trials();
        if(ledger.selectedLane(GAME,target)!=lane)return;
        var seal=store.input(target,lane);
        if(seal==null){visited=visit;out.put("trialWait","NO_PRECUT_INPUT");return;}
        long start=mono.getAsLong(),began=wall.getAsLong();
        if(began>seal.deadline){visited=visit;return;}
        if(pending==null||!pending.seal.digest.equals(seal.digest)){
            var original=ShadowFrameR35.read(ledger,GAME,target,lane);
            pending=new Prepared(ledger,seal,original,features);
            if(!store.attempted(target,false)){
                var p=pending;var ordinary=p.ordinary;
                byte[] proof=pack(ordinary.encode());
                veto(db,ledger,p);
                long at=wall.getAsLong();stable(began,start,at);
                if(at>seal.deadline){visited=visit;out.put("trialWait","COMPUTE_LATE");return;}
                var stamp=store.finish(seal,at,ordinary.input.early,ordinary.after.n,p.binding.reason,proof);
                out.put("trialAck",stamp.state);out.put("trialAt",stamp.returned);
                if(!stamp.durable()){visited=visit;return;}
                var primary=ordinary.get(Arm.all);
                out.put("trialAll",primary.ticket());out.put("trialWhy",primary.why);
                out.put("trialDigest",primary.id);out.put("trialElapsedMs",mono.getAsLong()-start);
                out.put("projection",p.binding.reason);
            }
            var action=store.action(target);
            pending.verify(action);
            if("ELIGIBLE".equals(pending.binding.reason)){
                // Reconstruct the sealed preceding forecast before the last
                // second. A receipt can only veto it, never replace it.
                var preceding=store.action(pending.binding.previous);
                var projected=store.projection(pending.binding.previous);
                String expected=projected(projected)?projected.digest:preceding.digest;
                if(expected.equals(priorProof)&&priorForecast!=null
                    &&priorForecast.input.due==StageClock.due(pending.binding.previous))pending.frozen=priorForecast;
                else{
                    StageClock.Sample earlier=ledger.recorded(GAME,pending.binding.previous);
                    need(earlier!=null,"PREVIOUS_RECEIPT");
                    pending.frozen=replayLive(ledger,earlier).get(Arm.inline);
                }
            }
            remember(action.digest,pending.ordinary.get(Arm.inline));
        }
        if(!"ELIGIBLE".equals(pending.binding.reason)||store.attempted(target,true)){
            visited=visit;pending=null;return;
        }
        if(!session.equals(seal.session)){
            out.put("projection","SESSION");visited=visit;pending=null;return;
        }
        if(wall.getAsLong()<StageClock.cutoff(target,Lane.EARLY)){
            out.put("trialCut",StageClock.cutoff(target,Lane.EARLY));return;
        }
        project(ledger,db,pending,out);
        visited=visit;pending=null;
    }
    private void project(StageClock ledger,SQLiteDatabase db,Prepared p,Map<String,Object> out){
        long start=mono.getAsLong(),began=wall.getAsLong();
        var store=ledger.trials();
        var s=p.seal;var b=p.binding;
        if(began>s.deadline){out.put("projection","TIME");return;}
        StageClock.Sample receipt=ledger.recorded(GAME,b.previous);
        var previous=store.action(b.previous);
        var last=store.projection(b.previous);
        need(receipt!=null&&previous!=null&&b.received==ledger.readAck(GAME,b.previous,"RECEIPT").returned
            &&b.sample.equals(sample(receipt,b.received,previous.digest,last==null?"":last.digest))
            &&store.versionFor(b.previous)==null&&s.prior.equals(store.head()),"QUEUE_CHANGED");
        ShadowLearningR35.check(db,ledger,receipt,began);
        Decision frozen=p.frozen;
        need(frozen!=null&&frozen.input.due==StageClock.due(receipt.issue)&&
            frozen.input.bank.matrix.issue.equals(receipt.issue),"PREVIOUS_TICKET");
        var parent=p.models.get(Arm.inline);
        byte[] bytes=parent.encode();String hash=InlineDelta.digest(bytes);
        long due=StageClock.due(s.issue);
        String game=SCOPE+"."+Arm.inline.name();
        var pub=new InlineDelta.Published(game,s.prior,s.published,s.deadline+1,parent.through,bytes);
        int[] truth=truth(receipt);
        for(int k=0;k<10;k++)truth[k]++;
        Models.Draw row=p.frame.source.history().get(p.frame.source.depth-1);
        var sealed=new InlineDelta.Row(game,s.prior,hash,b.sample,StageClock.due(row.issue),p.frame.source.first,b.received,row.numbers);
        var delivered=new InlineDelta.Row(game,s.prior,StatsR27.sha256(bytes),sample(receipt,b.received,previous.digest,
            last==null?"":last.digest),StageClock.due(receipt.issue),receipt.firstVisible,b.received,truth);
        var result=InlineDelta.project(game,due,p.frame.source.latest,p.frame.source.depth,true,pub,sealed,
            new InlineDelta.Row[]{delivered},p.models.continuous(),wall::getAsLong,(copy,draw)->{
                for(int k=0;k<10;k++)draw[k]--;
                return FrozenRouteLedger.read(copy,Arm.inline).applyReceipt(frozen,draw).encode();
            });
        byte[] tmp=result.inferenceCopy();String reason=result.reason,digest="";
        byte[] proof;Decision decision=null;
        if(tmp==null){
            proof=write(o->{o.writeUTF(s.digest);o.writeUTF(result.reason);});
        }else{
            need(result.shadowOnly&&result.originalPublication==s.published&&Arrays.equals(parent.encode(),bytes),"PRIVATE_COPY");
            digest=StatsR27.sha256(tmp);
            decision=Decisions.run(FrozenRouteLedger.read(tmp,Arm.inline),p.ordinary.input,b.history);
            proof=projectedBytes(s.digest,decision);
        }
        veto(db,ledger,p);
        long at=wall.getAsLong();stable(began,start,at);
        out.put("projection",reason);
        if(at>s.deadline){out.put("projection","OVERRUN");return;}
        var stamp=store.project(s,at,reason,mono.getAsLong()-start,b.sample,digest,proof);
        out.put("projectionAck",stamp.state);out.put("projectionAt",stamp.returned);
        if(stamp.durable()){
            var recorded=store.projection(s.issue);
            need(recorded!=null&&recorded.sample.equals(b.sample)&&recorded.temporary.equals(digest)
                &&Arrays.equals(recorded.copy(),proof),"PROJECTION_COMMIT");
            if(decision!=null){
                remember(recorded.digest,decision);
                out.put("projectionTicket",decision.ticket());
            }
        }
    }
}
