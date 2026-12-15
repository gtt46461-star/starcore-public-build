package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.Su1EvidenceQueueR24.*;

/** Fixed, pre-registered calendar opportunities include budget misses and both-missing outcomes. */
public final class EvidenceLoopSU1 {
    private EvidenceLoopSU1() {}
    static final class Cohort {
        final String id,child,parent,role,epoch;final long registered,created,first;final int planned;
        Cohort(Cursor c){id=c.getString(0);child=c.getString(1);parent=c.getString(2);role=c.getString(3);registered=c.getLong(4);planned=c.getInt(5);created=c.getLong(6);first=LiveShadowLoopSU1.sequence(c.getString(7));epoch="CANONICAL_PK10_V1";}
    }
    static String opportunity(SQLiteDatabase db,Cohort c,String target,long open){
        long seq=LiveShadowLoopSU1.sequence(target),ordinal=seq-c.first+1;if(ordinal<1||ordinal>c.planned)throw new IllegalStateException("SU1_OPPORTUNITY_ORDINAL");String id=HashingSU1.fields("SU1_OPPORTUNITY_V1",c.id,target);
        if(!StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_opportunity WHERE opportunity_id=?",id))StrategyRepositorySU1.row(db,"su1_opportunity","opportunity_id",id,"cohort_id",c.id,"target_issue",Long.parseLong(target),"sequence_ordinal",seq,"opportunity_ordinal",ordinal,"declared_at",c.created,"deadline_at",open,"source_epoch",c.epoch,"eligibility_hash",HashingSU1.fields(PromotionPipelineSU1.POLICY,c.id,target),"role",c.role);return id;
    }
    static final class Prediction {
        final String id,artifact,probabilities,state,calibration;final long trained;final int position,mask;final int[] numbers;final double raw;final Double calibrated;
        Prediction(String id,String artifact,long trained,int position,int[] numbers,double raw,String probabilities,String state,String cal,Double p){this.id=id;this.artifact=artifact;this.trained=trained;this.position=position;this.numbers=numbers;this.raw=raw;this.probabilities=probabilities;this.state=state;calibration=cal;calibrated=p;mask=(1<<(numbers[0]-1))|(1<<(numbers[1]-1))|(1<<(numbers[2]-1));}
    }
    static Prediction prepare(SQLiteDatabase db,String id,EventFrameSU1 frame,int[][] history,AtomLiftSU1 atoms,ScoreHistoryCacheSU1 cache,BudgetTokenSU1 budget){
        String kind,artifact,calibration,seed,text;long trained;
        try(Cursor c=db.rawQuery("SELECT m.model_kind,v.artifact_hash,m.trained_through_sequence,v.calibration_hash,w.local_locator,r.canonical_text FROM su1_strategy_version v JOIN su1_model_artifact m ON m.artifact_hash=v.artifact_hash JOIN su1_blob w ON w.blob_hash=m.weights_hash LEFT JOIN su1_runtime_program r ON r.strategy_id=v.strategy_id WHERE v.strategy_id=?",new String[]{id})){if(!c.moveToFirst())throw new IllegalStateException("SU1_STRATEGY_MISSING");kind=c.getString(0);artifact=c.getString(1);trained=c.getLong(2);calibration=c.getString(3);seed=c.getString(4);text=c.getString(5);}
        int position;int[] numbers;double raw;double[][] probabilities=new double[10][10];
        if(kind.equals("NULL_BASELINE")){NullBaseline.Choice a=NullBaseline.choose(seed,frame.targetIssue);position=a.position;numbers=a.numbers();raw=.3;for(double[] row:probabilities)Arrays.fill(row,.1);}
        else{budget.checkpointOrYield();double[][] scores=kind.equals("SU1_SHUFFLED_LABEL_CONTROL")?ShuffledLabelControlSU1.score(history,seed,budget):ProgramTreeSU1.parse(text).score(new ProgramTreeSU1.Context(history,history.length,atoms,cache,budget).withFitted(ModelAssetsSU1.load(db,text,frame)).withGraphFitted(ModelAssetsSU1.loadGraph(db,text,frame)));int[] a=ProgramTreeSU1.action(scores);position=a[0];numbers=new int[]{a[1],a[2],a[3]};Arrays.sort(numbers);raw=HistoricalReplayEngineSU1.positionMasses(scores)[position-1];for(int p=0;p<10;p++){double max=-Double.MAX_VALUE;for(double v:scores[p])max=Math.max(max,v);double total=0;for(int n=0;n<10;n++){probabilities[p][n]=Math.exp(scores[p][n]-max);total+=probabilities[p][n];}for(int n=0;n<10;n++)probabilities[p][n]/=total;}}
        StringBuilder wire=new StringBuilder("SU1_PROBABILITY_V1|");for(double[] row:probabilities)for(double value:row)wire.append(Double.toHexString(value)).append(',');Double calibrated=null;
        if(calibration!=null){CalibrationSU1 cal=CalibrationSU1.decode(CampaignStateSU1.localBlob(db,calibration));if(!cal.valid())throw new IllegalStateException("SU1_CALIBRATION_NOT_VALIDATED");calibrated=cal.predict(raw);}
        return new Prediction(id,artifact,trained,position,numbers,raw,wire.toString(),"SU1_WINDOW_RESET_V3|"+id+'|'+frame.sourceVersionHash+"|assetTrainedThrough="+trained+"|runtimeFitKnowledgeThrough="+((kind.equals("CAUSAL_WINDOW_PROGRAM")||kind.equals("SU1_SHUFFLED_LABEL_CONTROL"))?LiveShadowLoopSU1.sequence(String.valueOf(frame.sourceMaxIssue)):trained),calibration,calibrated);
    }
    static String record(String prediction,Prediction p,EventFrameSU1 frame,String probability,String state){
        return HashingSU1.fields(prediction,frame.sourceVersionHash,p.artifact,probability,state,
                String.valueOf(p.position),String.valueOf(p.mask),String.valueOf(p.calibration),String.valueOf(p.calibrated));
    }
    static boolean enabled(SQLiteDatabase db){
        return StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_runtime_control WHERE singleton=1 "+
                "AND mode IN ('RESEARCH','SHADOW','MAINLINE_ADAPTER')");
    }
    static boolean pending(SQLiteDatabase db,String issue,Phase phase){
        return !query(db,phase,issue,null).isEmpty();
    }
    static boolean continuation(DbStore store,Models.Draw latest,String target,BudgetTokenSU1 budget){
        SQLiteDatabase db=store.readable();
        if(!StrategySchemaSU1.ready(db))return false;
        boolean debt=pending(db,latest.issue,Phase.RECOVER);
        boolean freezing=System.currentTimeMillis()<TargetIssueResolver.predrawDeadlineWallR20261008(latest)&&
                enabled(db)&&pending(db,target,Phase.CAPTURE);
        if(!debt&&!freezing)return false;
        budget.checkpointOrYield();
        if(freezing)capture(store,target);
        if(debt){budget.checkpointOrYield();recover(store);}
        return true;
    }
    static boolean eligible(SQLiteDatabase db,Cohort c,EventFrameSU1 f){
        long seq=LiveShadowLoopSU1.sequence(""+f.targetIssue);
        return c.registered<seq&&c.created<f.targetOpenTime&&seq>=c.first&&seq-c.first<c.planned&&
                StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_cohort_runtime WHERE cohort_id=? AND state='OPEN' "+
                        "AND last_issue>=? AND policy_revision=?",c.id,""+f.targetIssue,PromotionPipelineSU1.POLICY);
    }
    static int save(SQLiteDatabase db,Cohort c,EventFrameSU1 frame,Map<String,Prediction> predictions){
        if(!eligible(db,c,frame))return 0;
        String target=String.valueOf(frame.targetIssue);
        String o=opportunity(db,c,target,frame.targetOpenTime);
        if(StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_opportunity_outcome WHERE opportunity_id=?",o))return 0;
        int count=0;
        for(String id:new String[]{c.parent,c.child}){
            Prediction p=predictions.get(id);if(p==null||id==null)continue;
            String probability=StrategyRepositorySU1.blob(db,p.probabilities,"SU1_PROBABILITY_HEX_V1",frame.cutoff);
            String state=StrategyRepositorySU1.blob(db,p.state,"SU1_PERIOD_STATE_V1",frame.cutoff);
            String prediction=HashingSU1.fields("SU1_PREDICTION_V1",o,id);
            String record=record(prediction,p,frame,probability,state);
            try(Cursor old=db.rawQuery("SELECT record_hash FROM su1_prediction WHERE prediction_id=?",new String[]{prediction})){
                if(old.moveToFirst()){
                    if(!record.equals(old.getString(0)))throw new IllegalStateException("SU1_PREDICTION_REPLAY_CONFLICT");
                    continue;
                }
            }
            long captured=System.currentTimeMillis();
            if(captured<frame.cutoff||captured>=frame.targetOpenTime)continue;
            StrategyRepositorySU1.row(db,"su1_prediction","prediction_id",prediction,"opportunity_id",o,
                    "strategy_id",id,"snapshot_hash",frame.contentHash,"target_issue",frame.targetIssue,"captured_at",captured,
                    "position",p.position,"n1",p.numbers[0],"n2",p.numbers[1],"n3",p.numbers[2],"prediction_mask",p.mask,
                    "raw_k3_score",p.raw,"selected_hit_p",p.calibrated,"calibration_hash",p.calibration,
                    "probability_hash",probability,"period_state_hash",state,"trained_through_sequence",p.trained,
                    "input_through_sequence",LiveShadowLoopSU1.sequence(String.valueOf(frame.sourceMaxIssue)),"record_hash",record);
            count++;
        }
        return count;
    }
    public static int capture(DbStore store,String target){
        SQLiteDatabase read=store.readable();
        if(!StrategySchemaSU1.ready(read)||!enabled(read)||!ArchiveStoreSU1.canCreate(read))return 0;
        Page page=new Page(read,Phase.CAPTURE,target);
        if(page.rows.isEmpty())return 0;
        EventFrameSU1 frame=EventFrameBuilderSU1.capture(store,target);
        SnapshotPayloadSU1 payload=SnapshotPayloadSU1.prepare(frame);
        Map<String,Prediction> predictions=new LinkedHashMap<>();
        int[][] history=frame.history();
        BudgetTokenSU1 budget=new BudgetTokenSU1(250,1000000,SettlementExecutionGateR819::isActive);
        ScoreHistoryCacheSU1 cache=new ScoreHistoryCacheSU1(2048,frame);
        int total=0;
        try(AtomLiftSU1 atoms=new AtomLiftSU1(history)){
            // Never keep a writer across scoring, decompression or a cooperative yield.
            for(int pass=0;pass<5&&!page.rows.isEmpty();pass++){
                final Page slice=page;
                List<Cohort> attempt=new ArrayList<>();
                boolean yielded=false;
                try{
                    for(Cohort cohort:slice.rows){
                        budget.checkpointOrYield();attempt.add(cohort);
                        for(String id:new String[]{cohort.child,cohort.parent}){
                            if(id==null||predictions.containsKey(id)||already(read,cohort,target,id))continue;
                            predictions.put(id,prepare(read,id,frame,history,atoms,cache,budget));
                        }
                    }
                }catch(BudgetTokenSU1.Yield exhausted){yielded=true;}
                if(attempt.isEmpty()||SettlementExecutionGateR819.isActive())break;
                final boolean partial=yielded;
                int n=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU1_CONFIRM_FREEZE",db->{
                    if(!slice.unchanged(db)||!enabled(db)||!EventFrameBuilderSU1.unchanged(store,frame))return -1;
                    if(!predictions.isEmpty()&&!StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_snapshot WHERE snapshot_hash=?",frame.contentHash))
                        StrategyRepositorySU1.snapshot(db,frame,payload);
                    int added=0;
                    for(Cohort cohort:attempt)added+=save(db,cohort,frame,predictions);
                    slice.advance(db,attempt.get(attempt.size()-1),partial);
                    return added;
                });
                if(n<0)break;
                total+=n;
                if(yielded||slice.rows.size()<PAGE||System.currentTimeMillis()>=frame.targetOpenTime)break;
                page=new Page(read,Phase.CAPTURE,target);
            }
        }
        return total;
    }
    static boolean already(SQLiteDatabase db,Cohort c,String target,String id){
        String key=HashingSU1.fields("SU1_OPPORTUNITY_V1",c.id,target);
        return StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_prediction WHERE opportunity_id=? AND strategy_id=?",key,id);
    }
    public static int settleWithin(SQLiteDatabase db,Models.Draw draw,String legacy,long completed){
        return settle(db,draw,legacy,completed,Phase.SETTLE);
    }
    static int settle(SQLiteDatabase db,Models.Draw draw,String legacy,long completed,Phase phase){
        if(!StrategySchemaSU1.ready(db))return 0;
        LiveShadowLoopSU1.requireCompleted(db,draw,legacy,completed);
        var page=new Page(db,phase,draw.issue);
        if(page.rows.isEmpty())return 0;
        StringBuilder canonical=new StringBuilder("SU1_CANONICAL_DRAW_V1|").append(draw.issue).append('|').append(draw.openTime);
        for(int p=1;p<=10;p++)canonical.append('|').append(draw.getNumberAtPosition(p));
        String blob=StrategyRepositorySU1.blob(db,canonical.toString(),"SU1_CANONICAL_DRAW_V1",completed);
        int count=0;
        for(Cohort c:page.rows){
            String o=opportunity(db,c,draw.issue,draw.openTime);
            try(Cursor old=db.rawQuery("SELECT target_issue,canonical_draw_hash,legacy_settlement_hash,source_epoch,opened_at,"+
                    "completed_at FROM su1_opportunity_outcome WHERE opportunity_id=?",new String[]{o})){
                if(old.moveToFirst()){
                    if(!draw.issue.equals(old.getString(0))||!blob.equals(old.getString(1))||!legacy.equals(old.getString(2))||
                            !c.epoch.equals(old.getString(3))||draw.openTime!=old.getLong(4)||completed!=old.getLong(5))
                        throw new IllegalStateException("SU1_OUTCOME_ORIGINAL_CONFLICT");
                }else StrategyRepositorySU1.row(db,"su1_opportunity_outcome","opportunity_id",o,
                        "target_issue",Long.parseLong(draw.issue),"canonical_draw_hash",blob,"legacy_settlement_hash",legacy,
                        "source_epoch",c.epoch,"opened_at",draw.openTime,"completed_at",completed);
            }
            try(Cursor rows=db.rawQuery("SELECT p.prediction_id,p.position,p.prediction_mask,p.strategy_id,p.captured_at,"+
                    "p.target_issue,p.input_through_sequence,p.trained_through_sequence FROM su1_prediction p "+
                    "WHERE p.opportunity_id=? AND NOT EXISTS(SELECT 1 FROM su1_settlement s WHERE s.prediction_id=p.prediction_id) "+
                    "ORDER BY p.prediction_id LIMIT 3",new String[]{o})){
                int seen=0;
                while(rows.moveToNext()){
                    String prediction=rows.getString(0),strategy=rows.getString(3);
                    long seq=LiveShadowLoopSU1.sequence(draw.issue);
                    if(++seen>2||!strategy.equals(c.child)&&!strategy.equals(c.parent)||
                            !HashingSU1.fields("SU1_PREDICTION_V1",o,strategy).equals(prediction)||
                            rows.getLong(4)>=draw.openTime||rows.getLong(4)<c.created||!draw.issue.equals(rows.getString(5))||
                            rows.getLong(6)>=seq||rows.getLong(7)>=seq)
                        throw new IllegalStateException("SU1_LABEL_WITHOUT_ORIGINAL");
                    int actual=draw.getNumberAtPosition(rows.getInt(1)),hit=(rows.getInt(2)&(1<<(actual-1)))!=0?1:0;
                    String label=HashingSU1.fields("SU1_LABEL_V1",prediction,blob,legacy,String.valueOf(actual));
                    StrategyRepositorySU1.row(db,"su1_settlement","settlement_id",HashingSU1.fields("SU1_SETTLEMENT_V1",label),
                            "prediction_id",prediction,"target_issue",Long.parseLong(draw.issue),"canonical_draw_hash",blob,
                            "legacy_settlement_hash",legacy,"actual",actual,"hit",hit,"label_hash",label,"committed_at",completed);
                    count++;
                }
            }
        }
        page.advance(db,page.rows.get(page.rows.size()-1),false);
        return count;
    }
    public static int recover(DbStore store){
        if(!StrategySchemaSU1.ready(store.readable()))return 0;
        int n=0;
        for(int i=0;i<6;i++){
            CooperativeContinuationR26.poll();
            if(SettlementExecutionGateR819.isActive()||RealtimePressureGateR811.isUnderPressure())break;
            String[] row=next(store.readable());
            if(row==null)break;
            Models.Draw draw=store.getDrawByIssue(row[0]);
            if(draw==null||!draw.isValid()||draw.dirty!=0)break;
            n+=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU1_CONFIRM_RECOVER",db->{
                long at=Long.parseLong(row[2]);
                LiveShadowLoopSU1.settleWithin(db,draw,row[1],at);
                return settle(db,draw,row[1],at,Phase.RECOVER);
            });
        }
        return n;
    }
}
