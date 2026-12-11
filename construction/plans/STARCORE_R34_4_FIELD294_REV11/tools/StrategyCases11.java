package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BusinessCases11;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;

public final class StrategyCases11 {
    private static PolicySpecR27 spec(PolicyAstR27.Node node) {
        return new PolicySpecR27(node,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,IdeaFamilyR27.meta("I04","PROBE",1,1,"controlled SELECT ablation"));
    }

    private static void pruning(Map<String,Object> out) {
        PolicyAstR27.Node cross=PolicyAstR27.leaf("cross",2,1);
        PolicyAstR27.Node other=PolicyAstR27.leaf("repeat");
        PolicySpecR27 parent=spec(PolicyAstR27.op("add",cross,other));
        PolicySpecR27 child=spec(other);
        out.put("pruneParentAndChildLegal",FailureProfileR30.legal(parent)&&FailureProfileR30.legal(child));
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(1400,956,null).planted(.95,482);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data)) {
            EvolutionLoopR27 loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->0);
            EvalContextR27 context=loop.context();
            double base=loss(context,parent),after=loss(context,child);
            out.put("parentSelectLoss",base);out.put("removedSelectLoss",after);
            out.put("parentRelativeLoss",(after-base)/Math.abs(base));
            out.put("reportedPruneLossWithoutChampionTrace",loop.pruneContribution(child,0));
            context.close();
        }
        PolicyAstR27.Node left=PolicyAstR27.leaf("freq",1,32), right=PolicyAstR27.leaf("freq",1,128);
        PolicySpecR27 branch=spec(PolicyAstR27.op("if",PolicyAstR27.leaf("regime",128),PolicyAstR27.constant(.1),left,right));
        Set<String> measured=new LinkedHashSet<>();
        MutationOpsR27.mutate(branch,"M_PRUNE",new StatsR27.SplitMix(6),null,(p,i)->{measured.add(p.ast.toString());return 0;});
        out.put("ifProgramLegal",FailureProfileR30.legal(branch));
        out.put("ifPruneCompared",new ArrayList<>(measured));
        out.put("ifValueArms",Arrays.asList(left.toString(),right.toString()));
    }

    private static double loss(EvalContextR27 c,PolicySpecR27 s) {
        return ReplayScoreR27.of(SplitR27.SELECT,c.selectTrace(s,c.temperature(s)),c.split.selectFrom,c.split.selectTo).logloss;
    }

    private static void calibration(Map<String,Object> out) {
        List<CalibrationRowsR27.Row> rows=new ArrayList<>();
        for(int i=1;i<=120;i++) rows.add(new CalibrationRowsR27.Row(String.valueOf(i),"REPLAY",0,0,.3,i%3==0?1:0,1,true,true,i));
        for(int i=122;i<722;i++) rows.add(new CalibrationRowsR27.Row(String.valueOf(i),"FUTURE",1000,20000,.3,i%3==0?1:0,1,true,true,i));
        CalibrationRowsR27.Result fit=CalibrationRowsR27.fitRolling(rows);
        List<Object> evaluations=new ArrayList<>();
        for(CalibrationRowsR27.Evaluation e:fit.evaluations)evaluations.add(e.json());
        Map<String,Object> quality=new LinkedHashMap<>(fit.quality);
        quality.put("policyHash",StatsR27.sha256("policy"));quality.put("datasetHash",StatsR27.sha256("dataset"));
        quality.put("state",fit.state);quality.put("reason",fit.reason);quality.put("rollingEvaluations",evaluations);
        int bytes=JsonR27.write(quality).getBytes(StandardCharsets.UTF_8).length;
        out.put("calibrationRows",fit.validationRows);out.put("calibrationJsonBytes",bytes);
        out.put("calibrationAdmittedAsSubmitted",BusinessCases11.admits(bytes,false));
        out.put("samePayloadAdmittedWithBoundedFlag",BusinessCases11.admits(bytes,true));
        double[] vector=new double[10];Arrays.fill(vector,.1);
        byte[] good=StoreR27.pack(vector); List<Integer> lengths=new ArrayList<>();
        for(int extra=0;extra<=8;extra++)lengths.add(StoreR27.unpack(Arrays.copyOf(good,good.length+extra)).length);
        out.put("decodedDoublesFor80Through88Bytes",lengths);
    }

    private static void holdout(Map<String,Object> out) throws Exception {
        try(Connection con=DriverManager.getConnection("jdbc:sqlite::memory:")) {
            SQLiteDatabase db=new SQLiteDatabase(con);
            db.execSQL(HoldoutLedgerR27.CONFIRM_DDL);
            db.execSQL("CREATE TABLE r27_holdout_exposure(block_id INTEGER,policy_hash TEXT,looked_at INTEGER,PRIMARY KEY(block_id,policy_hash))");
            for(int i=0;i<63;i++)db.execSQL("INSERT INTO r30_confirm_read VALUES(?,?,7,0,720,1,0)",new Object[]{"p"+i,"d"});
            List<Integer> budgets=new ArrayList<>(); List<HoldoutLedgerR27> readers=new ArrayList<>();
            for(int i=0;i<2;i++){
                HoldoutLedgerR27 ledger=new HoldoutLedgerR27();ConfirmReadStoreR30.restore(db,ledger);
                budgets.add(ledger.remaining(7));readers.add(ledger);
                ledger.setConfirmPersistence(read->{
                    ResearchWriteQueueR27.Batch b=ConfirmReadStoreR30.reservation(read);
                    try {con.setAutoCommit(false);b.before.call(db);
                        for(ResearchWriteQueueR27.Op op:b.ops)db.execSQL(op.sql,op.args);
                        con.commit();
                    } catch(Exception ex){throw new IllegalStateException(ex);}
                    finally{try{con.setAutoCommit(true);}catch(Exception ex){throw new IllegalStateException(ex);}}
                });
            }
            for(int i=0;i<2;i++)readers.get(i).confirm("new"+i,"d",7,0,720);
            HoldoutLedgerR27 finalState=new HoldoutLedgerR27();ConfirmReadStoreR30.restore(db,finalState);
            out.put("twoOriginalHoldoutBudgets",budgets);out.put("durableDistinctHoldoutAfterBoth",finalState.exposures(7));
        }
    }

    public static void main(String[] args) throws Exception {
        Class.forName("org.sqlite.JDBC");
        Map<String,Object> values=new LinkedHashMap<>(BusinessCases11.run());
        pruning(values);calibration(values);holdout(values);
        System.out.println(JsonR27.write(values));
    }
}
