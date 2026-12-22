package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;

/** A29. The development evaluator emits this from its real result,
 * including a failed or later retired child. No H_CONFIRM input here.
 * Replaying an old score cannot manufacture a training receipt. */
final class FormulaExecutionR24 {
    static final String TABLE="r24_formula_execution";
    static final String COLUMNS="policy,dataset,generation,train_from,train_to,select_from,select_to,train_n,"+
            "fit_n,changed_n,tau,select_n,acts,hits,trace,proof";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(policy TEXT NOT NULL,dataset TEXT NOT NULL,"+
                "generation INTEGER NOT NULL,train_from TEXT NOT NULL,train_to TEXT NOT NULL,select_from TEXT NOT NULL,"+
                "select_to TEXT NOT NULL,train_n INTEGER NOT NULL,fit_n INTEGER NOT NULL,changed_n INTEGER NOT NULL,"+
                "tau TEXT NOT NULL,select_n INTEGER NOT NULL,acts INTEGER NOT NULL,hits INTEGER NOT NULL,"+
                "trace TEXT NOT NULL,proof TEXT NOT NULL,PRIMARY KEY(policy,dataset,generation))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_formula_execution_conflict BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" x WHERE x.policy=NEW.policy AND x.dataset=NEW.dataset"+
                " AND x.generation=NEW.generation AND x.proof<>NEW.proof) BEGIN SELECT RAISE(ABORT,'R24_REPLAY_CONFLICT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_formula_execution_closed BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_REPLAY_CLOSED'); END");
    }
    static final class Record {
        final String policy,dataset,start,cut,first,last,tau,trace,proof;
        final int generation,train,fit,changed,scored,acts,hits;
        Record(String policy,String dataset,int generation,String start,String cut,String first,String last,
               int train,int fit,int changed,String tau,int scored,int acts,int hits,String trace){
            this.policy=policy;this.dataset=dataset;this.generation=generation;this.start=start;this.cut=cut;
            this.first=first;this.last=last;this.train=train;this.fit=fit;this.changed=changed;
            this.tau=tau;this.scored=scored;this.acts=acts;this.hits=hits;this.trace=trace;
            demand(generation>=0&&train>0&&fit>=0&&changed>=0&&fit<=train&&changed<=train
                    &&scored>=0&&acts>=0&&acts<=scored&&hits>=0&&hits<=acts);
            double temp=Double.parseDouble(tau);
            demand(Double.isFinite(temp)&&temp>0&&Double.toHexString(temp).equals(tau));
            demand(start.compareTo(cut)<=0&&cut.compareTo(first)<0&&first.compareTo(last)<=0);
            for(String v:new String[]{policy,dataset,trace})demand(v!=null&&v.matches("[a-f0-9]{64}"));
            proof=HashingSU1.fields(TABLE,policy,dataset,""+generation,start,cut,first,last,""+train,""+fit,
                    ""+changed,tau,""+scored,""+acts,""+hits,trace);
        }
        void append(ResearchWriteQueueR27.Batch batch){
            batch.add("INSERT OR IGNORE INTO "+TABLE+"("+COLUMNS+") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    policy,dataset,generation,start,cut,first,last,train,fit,changed,tau,scored,acts,hits,trace,proof);
        }
        static Record read(Cursor c){
            for(int i:new int[]{2,7,8,9,11,12,13})
                demand(c.getType(i)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(i)==c.getInt(i));
            var r=new Record(c.getString(0),c.getString(1),c.getInt(2),c.getString(3),c.getString(4),c.getString(5),
                    c.getString(6),c.getInt(7),c.getInt(8),c.getInt(9),c.getString(10),c.getInt(11),c.getInt(12),
                    c.getInt(13),c.getString(14));
            demand(r.proof.equals(c.getString(15)));
            return r;
        }
        boolean trained(){return fit>0||changed>0;}
        boolean used(){return scored>0;}
        String why(){
            if(!trained())return "EXECUTED_WITHOUT_FIT_OR_UPDATE";
            if(!used())return "TRAINED_NO_SELECT_PREDICTION";
            return acts==0?"PREDICTED_NO_ACT":"DEVELOPMENT_ACTION_ONLY";
        }
    }
    static void demand(boolean ok){if(!ok)throw new IllegalStateException("R24_DEVELOPMENT_EXECUTION");}

    static EvolutionLoopR27.ReplayResultR31 evaluate(EvalContextR27 ctx,PolicySpecR27 spec){
        long start=System.nanoTime();
        try(var observed=LearningStepsR24.begin(ctx,spec)){
            int[] fitted=new int[1];double tau;
            try(PolicyAstR27.ScopedScoresR31 scores=ctx.borrowScoresR24(spec,ctx.split.trainTo)){
                tau=ReplayEvaluatorR27.fitTemperatureScopedR31(spec,scores,ctx.labels,
                        ctx.split.trainFrom,ctx.split.trainTo,ctx.data,fitted);
            }
            ReplayEvaluatorR27.Trace trace = ctx.selectTrace(spec,tau);
            trace.fittedSamplesR24=fitted[0];
            if(observed!=null){
                demand(observed.count()>=trace.changedTrainingStepsR24);
                trace.changedTrainingStepsR24=observed.count();
            }
            return new EvolutionLoopR27.ReplayResultR31(tau, trace, (System.nanoTime() - start) / 1_000_000L);
        }
    }

    static Record measure(EvalContextR27 ctx,PolicySpecR27 spec,int generation,ReplayEvaluatorR27.Trace trace){
        SplitR27 s=ctx.split;
        // Old continuation bytes lack both counters. Do not infer them.
        if(s.trainTo<=s.trainFrom||s.selectTo<=s.selectFrom||trace==null||
                trace.fittedSamplesR24<0||trace.changedTrainingStepsR24<0)return null;
        demand(s.selectFrom==s.trainTo&&s.selectTo<=s.holdoutFrom&&trace.from==s.trainFrom
                &&trace.to==s.selectTo&&spec.position==trace.position&&trace.to<=ctx.data.size());
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException missing){throw new IllegalStateException(missing);}
        ByteBuffer row=ByteBuffer.allocate(48);
        int scored=0,acts=0,hits=0;
        for(int t=s.selectFrom;t<s.selectTo;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            row.clear();row.putLong(ctx.data.ordinals[t]);row.put((byte)(trace.skipped[t]?0:1));
            if(!trace.skipped[t]){
                demand(ctx.data.causal.label(t)&&!ctx.data.causal.placeholder(t));
                demand(trace.hit[t]==0||trace.hit[t]==1);
                if(trace.position==0)row.put((byte)trace.at(t));
                demand(Double.isFinite(trace.pHit[t])&&trace.pHit[t]>=0&&trace.pHit[t]<=1);
                row.put((byte)(trace.act[t]?1:0));row.put(trace.hit[t]);
                for(int k=0;k<3;k++)row.put((byte)trace.k3[3*t+k]);
                row.putDouble(trace.pHit[t]);row.putDouble(trace.pActual[t]);scored++;
                if(trace.act[t]){acts++;hits+=trace.hit[t];}
            }
            md.update(row.array(),0,row.position());
        }
        String[] issue=ctx.data.issues;
        return new Record(spec.policyHash(),ctx.data.datasetHash,generation,issue[s.trainFrom],issue[s.trainTo-1],
                issue[s.selectFrom],issue[s.selectTo-1],s.trainTo-s.trainFrom,trace.fittedSamplesR24,
                trace.changedTrainingStepsR24,Double.toHexString(trace.temperature),scored,acts,hits,HashingSU1.bytes(md.digest()));
    }
    private FormulaExecutionR24(){}
}
