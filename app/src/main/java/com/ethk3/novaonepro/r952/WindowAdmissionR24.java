package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.WindowIndexR24.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;

/** EN01. Preflight the selected cutoff, never search for favourable labels.
 * This index screens for metadata gaps. The original authority verifier and
 * typed historical extractor still have to authenticate every consumed row. */
final class WindowAdmissionR24 {
    private WindowAdmissionR24(){}
    static final String TABLE="r24_training_window";
    static final String[] PHASES={"WARMUP","TRAIN","EMBARGO","VALIDATION"};
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(owner TEXT NOT NULL,phase TEXT NOT NULL,"
                +"ast_hash TEXT NOT NULL,cutoff TEXT NOT NULL,protocol TEXT NOT NULL,history_generation INTEGER NOT NULL,"
                +"canonical_generation INTEGER NOT NULL,witness_generation INTEGER NOT NULL,expected INTEGER NOT NULL,"
                +"clean INTEGER NOT NULL,confirmed INTEGER NOT NULL,predraw_required INTEGER NOT NULL,predraw_present INTEGER NOT NULL,"
                +"completed_required INTEGER NOT NULL,completed_present INTEGER NOT NULL,available INTEGER NOT NULL,"
                +"first_gap TEXT NOT NULL,missing TEXT NOT NULL,longest_confirmed INTEGER NOT NULL,longest_completed INTEGER NOT NULL,"
                +"outcome TEXT NOT NULL,checked_at INTEGER NOT NULL,PRIMARY KEY(owner,phase),"
                +"CHECK(available BETWEEN 0 AND expected AND clean>=confirmed AND clean<=expected AND confirmed>=available"
                +" AND predraw_present<=predraw_required AND completed_present<=completed_required))");
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(FeatureProofR24.exists(db,TABLE))out.put("windowMetadataOnly",TrainingEvidenceR24.rows(db,
                "SELECT * FROM "+TABLE+" ORDER BY checked_at DESC,owner,phase LIMIT 192"));
    }
    static final class Part {
        int n,clean,confirmed,needWitness,witness,needSettlement,settled,available;
        String firstGap="",missing="";
        void add(long at,int flags,boolean bound,boolean needs,boolean present){
            n++;
            if((flags&CLEAN)!=0)clean++;
            if((flags&AUTHORITY)!=0)confirmed++;
            if(bound){needSettlement++;if((flags&COMPLETE)!=0)settled++;}
            if(needs){needWitness++;if(present)witness++;}
            String gap=(flags&CLEAN)==0?"WAIT_HISTORY":(flags&AUTHORITY)==0?"WAIT_AUTHORITATIVE_DRAW":
                    bound&&(flags&COMPLETE)==0?"WAIT_AUTHORITATIVE_SETTLEMENT":
                    needs&&!present?"WAIT_BOUND_FEATURE_HISTORY":"";
            if(gap.isEmpty())available++;
            else if(firstGap.isEmpty()){firstGap=issue(at);missing=gap;}
        }
    }
    static final class Plan {
        final WindowClockR24 clock;
        final String cutoff,ast,kind;
        final boolean bound;
        final Part[] parts={new Part(),new Part(),new Part(),new Part()};
        final int longestConfirmed,longestCompleted,readRows,rows;
        String reason="",historyDetail="";
        String proposalWait(){
            return historyDetail.isEmpty()?reason:historyDetail;
        }
        Plan(WindowClockR24 clock,String cutoff,String ast,boolean bound,boolean rolling,WindowIndexR24 index,int rows){
            this.clock=clock;this.cutoff=cutoff;this.ast=ast;this.bound=bound;this.rows=rows;
            kind=(rolling?"ROLLING_":"CP12_")+(bound?"STRICT_BOUND":"DRAW_ONLY");
            longestConfirmed=index.longest(false);longestCompleted=index.longest(true);readRows=index.reads;
        }
        boolean current(SQLiteDatabase db){return clock.same(WindowClockR24.read(db),bound);}
        void requireCurrent(SQLiteDatabase db){
            if(!current(db))throw new DevelopmentProductionCP12.Wait("TRAIN_HISTORY_CHANGED");
        }
        void requireReady(){
            if(!reason.isEmpty())throw new DevelopmentProductionCP12.Wait(reason);
        }
        // One current snapshot per owner and family. This never writes an
        // authority, action, settlement or eligibility record.
        void record(SQLiteDatabase db,String owner){
            if(!db.inTransaction())throw new IllegalStateException("R24_WINDOW_WRITER");
            requireCurrent(db);
            long now=System.currentTimeMillis();
            for(int i=0;i<4;i++){
                Part p=parts[i];
                db.execSQL("INSERT OR REPLACE INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{owner,PHASES[i],ast,cutoff,kind,clock.generation,clock.canonical,clock.witness,
                                p.n,p.clean,p.confirmed,p.needWitness,p.witness,p.needSettlement,p.settled,p.available,
                                p.firstGap,p.missing,longestConfirmed,longestCompleted,reason.isEmpty()?"METADATA_PRESENT":reason,now});
            }
        }
        void waitIfMissing(DbStore store,String owner){
            if(reason.isEmpty())return;
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_WINDOW_WAIT",tx->{
                record(tx,owner);return true;
            });
            requireReady();
        }
        void verifySelected(List<Models.Draw> history){
            if(history.size()!=rows||!cutoff.equals(history.get(rows-1).issue))
                throw new DevelopmentProductionCP12.Wait("TRAIN_HISTORY_CHANGED");
        }
    }
    static boolean bound(Program p){
        return !p.manifest.bindingHashes.isEmpty()||!p.ast.graphSpec.experts.isEmpty()
                ||MatrixHistoricalDrawCP12.requiresStoredReceiptsCP12(p)||!p.manifest.summarySpecRefs.isEmpty();
    }
    static Plan check(SQLiteDatabase db,Program p,String cutoff,boolean rolling,boolean minimum){
        boolean stored=!p.manifest.bindingHashes.isEmpty()||!p.ast.graphSpec.experts.isEmpty()
                ||MatrixHistoricalDrawCP12.requiresStoredReceiptsCP12(p);
        Set<String> epochs=new TreeSet<>();
        for(LongSummaryBindingsR80.Ref ref:p.manifest.summarySpecRefs)epochs.add(ref.epochHash);
        return inspect(db,p.ast.structuralHash,cutoff,p.manifest.requiredHistory,stored,epochs,rolling,minimum);
    }
    static Plan inspect(SQLiteDatabase db,String ast,String cutoff,int required,boolean stored,Set<String> epochs,
                        boolean rolling,boolean minimum){
        boolean bound=stored||!epochs.isEmpty();
        int limit=DevelopmentProductionCP12.historyReadLimitR72(required,bound||minimum);
        int least=Math.max(20,required)+421;
        WindowClockR24 clock=WindowClockR24.read(db);
        long last=TargetIssueResolver.sequenceOrdinalSU1(cutoff);
        WindowIndexR24 index=WindowIndexR24.snapshot(db,clock,last-limit+1,last,rolling);
        // CP12 selects the entire contiguous clean suffix for unbound
        // graphs. A canonical or witness gap may never move the split.
        int suffix=0;
        while(suffix<limit&&(index.mask(last-suffix)&CLEAN)!=0)suffix++;
        int rows=Math.max(least,suffix);
        long first=last-rows+1;
        DevelopmentInputCP9.Split split=DevelopmentInputCP9.splitR24(rows,required);
        Plan plan=new Plan(clock,cutoff,ast,bound,rolling,index,rows);
        BitSet witness=stored?predraw(db,index,first,split):null;
        for(String epoch:epochs){
            BitSet dates=summary(db,index,first,split,epoch);
            if(witness==null)witness=dates;else witness.and(dates);
        }
        for(int i=0;i<rows;i++){
            int part=i<split.trainFirst?0:i<split.trainEnd?1:i<split.validationFirst?2:3;
            boolean needs=bound&&(part==1||part==3);
            plan.parts[part].add(first+i,index.mask(first+i),bound,needs,!needs||witness.get(i));
        }
        for(Part part:plan.parts)if(!part.missing.isEmpty()){plan.reason=part.missing;break;}
        if(suffix<least){
            // Preserve the public R342 waiting contract without rescanning the
            // complete prefix. The older neighbour is a single indexed seek.
            plan.reason="WAIT_HISTORY";
            String later=suffix==0?cutoff:issue(last-suffix+1);
            String source=rolling?DrawDependencyInputCP12.SOURCE:DbHelper.TABLE_DRAWS;
            String field="oldest="+(suffix==0?"null":later);
            try(Cursor c=db.rawQuery("SELECT issue FROM "+source+
                    " WHERE dirty=0 AND issue<? ORDER BY issue DESC LIMIT 1",new String[]{later})){
                if(c.moveToFirst())field="gap="+c.getString(0)+"/"+later;
            }
            plan.historyDetail="WAIT_HISTORY|required="+least+"|actual="+suffix+"|"+field+"|cutoff="+cutoff;
        }
        plan.requireCurrent(db);
        index.release(db);
        return plan;
    }
    private static BitSet predraw(SQLiteDatabase db,WindowIndexR24 index,long first,DevelopmentInputCP9.Split s){
        BitSet dates=new BitSet(s.validationEnd);
        if(first+s.validationEnd<=1)return dates;
        // This is deliberately a necessary metadata check. Proof of an
        // individual teacher/atom requires its exact historical extractor.
        try(Cursor c=db.rawQuery("SELECT p.target_issue,min(p.captured_at) FROM "+WindowClockR24.PRE+" p"
                +" JOIN "+ResearchEvaluationRunR967.ALL+" f ON f.candidate_id=p.candidate_id"
                +" WHERE p.target_issue>=? AND p.target_issue<=? AND length(p.context_hash)=64"
                +" AND p.captured_at>0 AND f.trained_until_issue<p.target_issue GROUP BY p.target_issue",
                new String[]{issue(Math.max(1,first+s.trainFirst)),issue(first+s.validationEnd-1)})){
            while(c.moveToNext()){
                long at=TargetIssueResolver.sequenceOrdinalSU1(c.getString(0));
                if(at>=first&&at<first+s.validationEnd&&c.getLong(1)<index.open(at))dates.set((int)(at-first));
            }
        }
        return dates;
    }
    private static BitSet summary(SQLiteDatabase db,WindowIndexR24 index,long first,DevelopmentInputCP9.Split s,String epoch){
        BitSet dates=new BitSet(s.validationEnd);
        if(first+s.validationEnd<=2||!LongScaleSummaryR80.activeEpoch(db,epoch))return dates;
        try(Cursor c=db.rawQuery("SELECT a.through_issue,p.available_at FROM "+LongScaleSummaryR80.SNAPSHOT+" a JOIN "
                +LongScaleSummaryR80.PUBLICATION+" p ON p.snapshot_hash=a.snapshot_hash"
                +" WHERE a.epoch_hash=? AND a.through_issue>=? AND a.through_issue<=?",
                new String[]{epoch,issue(Math.max(1,first+s.trainFirst-1)),issue(first+s.validationEnd-2)})){
            while(c.moveToNext()){
                long at=TargetIssueResolver.sequenceOrdinalSU1(c.getString(0))+1;
                if(at>=first&&at<first+s.validationEnd&&c.getLong(1)>0&&c.getLong(1)<index.open(at))
                    dates.set((int)(at-first));
            }
        }
        return dates;
    }
}
