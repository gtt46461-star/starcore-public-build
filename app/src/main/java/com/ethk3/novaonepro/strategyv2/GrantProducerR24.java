package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;

/** A reviewed research child has one gate but may have several donors.
 * Only a single verified producer can own an efficiency numerator. */
final class GrantProducerR24 {
    static final String PRODUCER="r24_grant_producer";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PRODUCER+"(run TEXT PRIMARY KEY,grant_id INTEGER NOT NULL,fence INTEGER NOT NULL,"+
                "seq INTEGER NOT NULL,mixed INTEGER NOT NULL,commit_key TEXT NOT NULL,FOREIGN KEY(grant_id) REFERENCES "+TABLE+"(id))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_origin_use ON "+PRODUCER+"(grant_id,fence,seq)");
    }
    static void product(SQLiteDatabase db,RuntimeCoordinatorR26.Claim claim,String run,String key){
        ExecutionGrantR24 use=claim.executionR24;
        if(use==null||!ExplorationShareR24.research(claim.task)||"r27-evolution".equals(claim.task))return;
        require(use.g.session.equals(claim.owner)&&use.g.task.equals(claim.task)&&use.fence==claim.fence,"OBJECT_OWNER");
        db.execSQL("INSERT OR IGNORE INTO "+PRODUCER+" SELECT run_id,?,?,?,?,? FROM r30r1_analysis_run "+
                "WHERE run_id=? AND role='SELECT' AND status='COMMITTED' AND source_commit=?",
                new Object[]{use.g.id,use.fence,use.seq,use.mixed?1:0,key,run,BuildConfig.SOURCE_COMMIT_R26});
    }
    private static final String OWNER=" FROM "+PRODUCER+" x JOIN "+TABLE+" g ON g.id=x.grant_id "+
            "JOIN r344_research_object o ON o.source_commit=?1 AND o.owner=g.session AND o.task=g.task AND o.fence=x.fence "+
            "AND o.kind='RUN' AND o.object_id=x.run AND o.commit_key=x.commit_key "+
            "JOIN r31_commit_receipt t ON t.commit_key=x.commit_key AND t.payload_hash=o.payload_hash AND t.fence=x.fence "+
            "AND t.input_snapshot=o.input_hash AND t.owner_epoch=g.session AND t.task_id=g.task "+
            "JOIN r30r1_analysis_run a ON a.run_id=x.run AND a.source_commit=o.source_commit AND a.contract_hash=o.contract_hash "+
            "AND a.role='SELECT' AND a.status='COMMITTED' "+
            "JOIN r30r1_research_measure m ON m.run_id=x.run AND m.measure_key='CONSUMED_BY:'||?2 AND "+
            "m.kind='RESEARCH_SOURCE_CONSUMPTION' AND m.parent_hash=?3 "+
            "JOIN r30r1_consume c ON c.proposal_id=?2 AND c.child_policy_hash=?3 AND c.source_generation=?4 "+
            "WHERE g.session=?5 AND x.run=?6";
    static void bind(SQLiteDatabase db,String proposal,String child,int generation,String dataset,
                     RuntimeCoordinatorR26.Claim c,String run){
        if(c==null||c.executionR24==null||!"r27-evolution".equals(c.task))return;
        if(run!=null){
            // One producer and a real R31 committed run. Replace the default
            // evolution attribution, never copy one child into two windows.
            db.execSQL("INSERT OR REPLACE INTO "+CHILD+"(child,dataset,generation,grant_id,fence,seq,mixed,born) "+
                    "SELECT ?3,?7,?4,x.grant_id,x.fence,x.seq,x.mixed,(SELECT created_at FROM r27_policy WHERE policy_hash=?3 AND state='BORN')"+
                    OWNER+" AND a.dataset_hash=?7",new Object[]{BuildConfig.SOURCE_COMMIT_R26,proposal,child,generation,c.owner,run,dataset});
            try(Cursor q=db.rawQuery("SELECT changes()",null)){if(q.moveToFirst()&&q.getLong(0)==1)return;}
        }
        db.execSQL("UPDATE "+CHILD+" SET mixed=1 WHERE child=? AND dataset=? AND generation=?",
                new Object[]{child,dataset,generation});
    }
    static boolean original(SQLiteDatabase db,GrantR24 g,String child,int generation,long fence,long seq){
        try(Cursor q=db.rawQuery("SELECT x.run,c.proposal_id,c.receipt_hash,c.consumer_version FROM "+PRODUCER+
                " x JOIN r30r1_research_measure m ON m.run_id=x.run AND m.parent_hash=? "+
                "AND m.kind='RESEARCH_SOURCE_CONSUMPTION' JOIN r30r1_consume c ON c.proposal_id=substr(m.measure_key,13) "+
                "AND c.child_policy_hash=m.parent_hash AND c.source_generation=? WHERE x.grant_id=? AND x.fence=? AND x.seq=? LIMIT 2",
                new String[]{child,Integer.toString(generation),Long.toString(g.id),Long.toString(fence),Long.toString(seq)})){
            if(!q.moveToFirst())return false;
            String run=q.getString(0),proposal=q.getString(1);
            if(!hash(proposal+'|'+child+'|'+generation+'|'+q.getString(3)).equals(q.getString(2))||q.moveToNext())return false;
            try(Cursor r=db.rawQuery("SELECT 1"+OWNER+" AND x.grant_id=?7 AND x.fence=?8 AND x.seq=?9",
                    new String[]{BuildConfig.SOURCE_COMMIT_R26,proposal,child,Integer.toString(generation),g.session,run,
                            Long.toString(g.id),Long.toString(fence),Long.toString(seq)})){
                return r.moveToFirst();
            }
        }
    }
}
