package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.function.LongSupplier;
import static com.ethk3.novaonepro.ShadowFrameR35.ABI;
import static com.ethk3.novaonepro.ShadowFrameR35.GAME;

/** The v1 control has exchangeable sufficient statistics. A late observation
 * therefore gives exactly the same posterior as recomputing in calendar
 * order. Its prediction is always evaluated against its own frozen version. */
final class ShadowLearningR35 {
    private static void need(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R35_LEARN_"+code);
    }
    static void check(SQLiteDatabase db,StageClock ledger,StageClock.Sample s,long now){
        need(GAME.equals(s.game)&&ledger.owner().equals(RuntimeObservationScopeR341.databaseIdentity(db))
                &&!db.inTransaction()&&s.received<=now&&s.settled<=s.received&&s.firstVisible<=s.settled
                &&s.completed<s.firstVisible&&s.depth>=12&&s.depth<=5000,"INPUT");
        SettlementReceiptR35 receipt;
        try{receipt=SettlementReceiptR35.read(db,s.issue,now);}
        catch(SettlementTaskStoreR36.MissingSettlementInput unavailable){
            if(SettlementTruthR35.CONFLICT.equals(unavailable.getMessage()))
                ledger.isolate(GAME,s.issue,"LEARN_SOURCE",s.revision,"CONFLICT",unavailable.getMessage());
            throw unavailable;
        }
        if(receipt==null||!s.revision.equals(receipt.revision)||!s.drawHash.equals(receipt.truth.hash)
                ||!s.result.equals(receipt.truth.result())||s.firstVisible!=receipt.first||receipt.body>s.settled){
            ledger.isolate(GAME,s.issue,"LEARN_REVISION",s.revision,receipt==null?"NO_AUTHORITY":receipt.revision,
                    "MISSING_OR_REVISED_SETTLEMENT");
            throw new IllegalStateException("R35_LEARN_CHANGED");
        }
    }
    static final class Step {
        final StageClock.Sample sample;
        final StageClock.Evaluation evaluation;
        final String parent,next,through;
        final byte[] checkpoint;
        Step(StageClock ledger,StageClock.Sample s,String parent){
            this(ledger,s,parent,ledger.model(s.game,parent));
        }
        private Step(StageClock ledger,StageClock.Sample s,String parent,StageClock.Model previous){
            this.parent=parent;sample=s;
            var frame=ShadowFrameR35.read(ledger,s.game,s.issue,s.lane);
            need(s.frameId.equals(frame.id)&&s.frozenVersion.equals(frame.version)&&s.depth==frame.source.depth
                    &&frame.deadline>=s.completed&&ledger.selectedLane(s.game,s.issue)==s.lane,"ORIGINAL");
            var prediction=ResearchSurfaceR35.replay(ledger,frame);
            need(s.action.equals(prediction.action),"TICKET");
            String[] observed=s.result.split("-");
            int[] truth=new int[10];
            double loss=0d,brier=0d,mass=0d;
            for(int p=0;p<10;p++){
                int actual=truth[p]=Integer.parseInt(observed[p])-1;
                loss-=StrictMath.log(prediction.probabilities[p*10+actual]);
                for(int j=0;j<10;j++){
                    double error=prediction.probabilities[p*10+j]-(j==actual?1d:0d);
                    brier+=error*error;
                }
            }
            int hit=-1,value=0;
            if(!"PASS".equals(s.action)){
                String[] t=s.action.split("-");
                int p=Integer.parseInt(t[0])-1;
                value=truth[p]+1;hit=0;
                for(int n=1;n<=3;n++){
                    int k=Integer.parseInt(t[n]);
                    mass+=prediction.probabilities[10*p+k-1];
                    if(k==value)hit=1;
                }
            }
            loss/=10d;brier/=10d;
            // Evaluate all 100 probabilities before changing even the first count.
            need(previous==null||ABI.equals(previous.abi),"MODEL_ABI");
            byte[] raw=previous==null?ShadowFrameR35.seed():previous.bytes();
            double[] alpha=ResearchSurfaceR35.concentrations(raw);
            ByteBuffer result=ByteBuffer.allocate(808).putInt(10).putInt(10);
            for(int i=0;i<100;i++){
                double count=alpha[i]+(i%10==truth[i/10]?1d:0d);
                need(count<1.e12&&count==StrictMath.rint(count),"CONCENTRATION");
                result.putDouble(count);
            }
            checkpoint=result.array();
            through=previous==null||s.issue.compareTo(previous.through)>0?s.issue:previous.through;
            String proof=StatsR27.sha256("R35_PREQUENTIAL_V1|"+s.game+'|'+s.issue+'|'+s.lane+'|'+s.frameId+'|'
                    +s.frozenVersion+'|'+prediction.digest+'|'+s.action+'|'+s.result+'|'+s.revision+'|'+s.drawHash+'|'
                    +s.firstVisible+'|'+s.settled+'|'+s.received+'|'+Double.toHexString(loss)+'|'+Double.toHexString(brier)
                    +'|'+Double.toHexString(mass)+'|'+value+'|'+hit);
            evaluation=new StageClock.Evaluation(prediction.digest,loss,brier,mass,value,hit,proof);
            next=StatsR27.sha256(ABI+'|'+parent+'|'+StatsR27.sha256(raw)+'|'+proof+'|'+through+'|'+StatsR27.sha256(checkpoint));
        }
        StageClock.Commit commit(StageClock ledger,long at){
            var ack=ledger.consume(sample,at,parent,next,ABI,through,checkpoint,evaluation);
            need(ack.durable()&&evaluation.proof.equals(ledger.assessment(GAME,sample.issue)),"CONFIRMATION");
            var model=ledger.model(GAME,next);
            need(model!=null&&model.prior.equals(parent)&&model.issue.equals(sample.issue)&&ABI.equals(model.abi)
                    &&through.equals(model.through)&&model.feedback==sample.received&&model.published==ack.returned
                    &&Arrays.equals(model.bytes(),checkpoint),"CHECKPOINT");
            return ack;
        }
    }
    private static boolean recover(SQLiteDatabase db,StageClock ledger,LongSupplier wall,Map<String,Object> report){
        for(String event:new String[]{"RECEIPT","LEARN"}){
            String issue=ledger.interrupted(GAME,event);
            if(issue==null)continue;
            var s=ledger.recorded(GAME,issue);
            need(s!=null,"RECOVERY_SOURCE");
            check(db,ledger,s,wall.getAsLong());
            if("RECEIPT".equals(event)){
                var original=ShadowFrameR35.read(ledger,GAME,issue,s.lane);
                ResearchSurfaceR35.replay(ledger,original);
                need(ledger.observedReceipt(s).durable(),"RECOVERY_ACK");
            }else{
                var step=new Step(ledger,s,ledger.prior(GAME,issue));
                need(!step.commit(ledger,wall.getAsLong()).inserted,"SECOND_UPDATE");
            }
            report.put("reopened",event);report.put("observedIssue",issue);
            return true;
        }
        return false;
    }
    static boolean update(SQLiteDatabase db,StageClock ledger,LongSupplier wall,Map<String,Object> report){
        if(ledger.quarantined(GAME))return false;
        if(recover(db,ledger,wall,report))return true;
        long now=wall.getAsLong();
        var s=ledger.pending(GAME,null,now);
        if(s==null)return false;
        check(db,ledger,s,now);
        String parent=ledger.version(GAME);
        var previous=ledger.model(GAME,parent);
        // The start of the previous write is not its confirmation time.
        // Keep the pending sample intact if the clock has moved backwards.
        if(previous!=null&&previous.published>=now)return false;
        var step=new Step(ledger,s,parent,previous);
        long at=wall.getAsLong();
        if(at<now||at+5000L>=StageClock.due(StageClock.targetAt(now)))return false;
        check(db,ledger,s,at);
        long publishAt=wall.getAsLong();
        if(publishAt<at||publishAt+5000L>=StageClock.due(StageClock.targetAt(now)))return false;
        var ack=step.commit(ledger,publishAt);
        report.put("learnAck",ack.state);report.put("learnIssue",s.issue);report.put("learnVersion",step.next);
        report.put("learnPrior",parent);report.put("learnAt",ack.returned);
        report.put("learnLane",s.lane.name());report.put("logLoss",step.evaluation.crossEntropy);
        report.put("brier",step.evaluation.brier);report.put("shadowHit",step.evaluation.hit);
        return true;
    }
}
