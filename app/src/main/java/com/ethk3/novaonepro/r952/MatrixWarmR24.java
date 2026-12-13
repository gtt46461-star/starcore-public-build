package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.CheckpointCP4;

/** Evictable immutable draw projections only. No chart, stored forecast,
 * post-draw label, teacher or non-draw receipt can be offered to this cache. */
final class MatrixWarmR24 {
    private static final String AFTER="r24_draw_projection_cursor", STATUS="r24_draw_projection_status";
    private MatrixWarmR24(){}
    static void check(long deadline){
        ResearchWorkBudgetR927.checkpoint();
        if(Thread.currentThread().isInterrupted()||System.nanoTime()>=deadline)throw new Expired();
    }
    static final class Expired extends IllegalStateException {
        Expired(){super("MATRIX_PREFIX_DEADLINE");}
    }
    private static final class Saved {
        final CheckpointCP4 cp;
        final String proof;
        Saved(String key,CheckpointCP4 cp){this.cp=cp;proof=bind(key,cp);}
        static String bind(String key,CheckpointCP4 cp){
            return hash(key+'|'+cp.payloadHash+'|'+cp.lastReceipt+'|'+cp.throughIssue+'|'+cp.sampleCount);
        }
    }

    /** Caller holds the mandatory projection scratch reservation for the whole read. */
    static CheckpointCP4 capture(Spec s,PITSnapshotContractR952 pit,long end,MemoryBudgetCP4 memory){
        check(end);
        if(!MatrixHistoricalDrawCP12.drawable(s.type))throw new IllegalArgumentException("MATRIX_PREFIX_RECEIPT_REQUIRED");
        int rows=new MatrixHistoricalDrawCP12.Partition(s.type,s.partition).required(s.type,s.window);
        String key=key(s,pit.targetIssue,rows,pit.visiblePrefixR24(rows,end));
        check(end);
        CheckpointCP4 cp=reuse(memory,key,s,pit.lastIssue);
        if(cp==null){
            cp=MatrixHistoricalDrawCP12.replayR24(s,pit,end);
            remember(memory,key,cp,end);
        }
        check(end);
        return cp;
    }
    static String key(Spec s,String target,int rows,String content){
        return hash("R24_MATRIX_DRAW_PREFIX_1|"+s.matrixId+'|'+SCHEMA_HASH+'|'+AtomRegimePolicyCP12.POLICY_HASH
                +'|'+target+'|'+rows+'|'+content);
    }
    static boolean remember(MemoryBudgetCP4 memory,String key,CheckpointCP4 cp,long end){
        Saved offered=new Saved(key,cp);
        check(end);
        return memory.rememberR24(key,offered,4096L+cp.payloadLengthR24());
    }
    static CheckpointCP4 reuse(MemoryBudgetCP4 memory,String key,Spec spec,String through){
        Saved found=memory.lookupR24(key,Saved.class);
        if(found==null)return null;
        CheckpointCP4 cp=found.cp;
        if(!spec.matrixId.equals(cp.matrixId)||!SCHEMA_HASH.equals(cp.schemaHash)
                ||!through.equals(cp.throughIssue)||!cp.payloadHash.equals(bytesHash(cp.payload()))
                ||!found.proof.equals(Saved.bind(key,cp)))throw new IllegalStateException("MATRIX_PREFIX_DIGEST");
        return cp;
    }
    static Spec next(SQLiteDatabase db,String after,long end){
        if(db.inTransaction())throw new IllegalStateException("MATRIX_PREFIX_IN_WRITER");
        for(int pass=0;pass<2;pass++){
            if(pass==1&&after.isEmpty())break;
            try(Cursor c=db.rawQuery("SELECT matrix_id,matrix_type,partition_key,window_size,spec_manifest_hash,schema_hash "
                    +"FROM research_matrix_spec_cp12 WHERE matrix_id>? AND matrix_type IN "
                    +"('ConditionalTransitionMatrix','TransitionMatrix','FrequencyMatrix','OmissionMatrix','DriftMatrix') "
                    +"ORDER BY matrix_id LIMIT 128",new String[]{pass==0?after:""})){
                while(c.moveToNext()){
                    check(end);
                    Type type=Type.valueOf(c.getString(1));
                    String part=c.getString(2);
                    try{
                        if(!SCHEMA_HASH.equals(c.getString(5))||MatrixRegistrationR75.spec(type,part).matrixId.equals(c.getString(0)))
                            continue; // R75 calendar projections have their own independent consumer.
                        Spec s=new Spec(type,part,c.getInt(3),c.getString(4));
                        if(!s.matrixId.equals(c.getString(0)))continue;
                        new MatrixHistoricalDrawCP12.Partition(type,part).required(type,s.window);
                        return s;
                    }catch(IllegalArgumentException invalid){
                        // The source scanner owns diagnostics for damaged registrations.
                    }
                }
            }
        }
        return null;
    }

    /** Opportunistic work in the remaining MATRIX quantum, after the real inbox. */
    static void warm(DbStore store,long end){
        if(System.nanoTime()+65_000_000L>=end||RealtimePressureGateR811.hasActiveCriticalWork()
                ||SettlementExecutionGateR819.isActive())return;
        SQLiteDatabase db=store.readable();
        MemoryBudgetCP4 memory=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget();
        Spec spec=null;
        String target="",status;
        try{
            spec=next(db,store.getState(AFTER,""),end);
            if(spec==null)return;
            TargetIssueResolver.Resolution next=TargetIssueResolver.next(store.getLatestDrawIssue());
            if(!next.valid)return;
            target=next.targetIssue;
            try(MemoryBudgetCP4.Lease preparation=memory.acquire(1572864L+2L*5000*MatrixOfflineR24.ROW)){
                status=MatrixOfflineR24.step(db,spec,target,end,MatrixOfflineR24.PAGE,memory);
            }
        }catch(Expired elapsed){
            status=elapsed.getMessage();
        }catch(IllegalArgumentException|IllegalStateException invalid){
            String code=invalid.getMessage();
            if(code==null||!code.matches("[A-Z0-9_]{1,96}"))throw invalid;
            status=code;
        }
        if(spec==null||Thread.currentThread().isInterrupted())return;
        String value=target+'|'+spec.matrixId+'|'+status;
        if(!value.equals(store.getState(STATUS,""))){
            store.setState(STATUS,value);
            if(!status.startsWith("READ|")&&!status.startsWith("PROJECT|")&&!status.equals("MATRIX_PREFIX_DEADLINE"))
                store.setState(AFTER,spec.matrixId);
        }
    }
}
