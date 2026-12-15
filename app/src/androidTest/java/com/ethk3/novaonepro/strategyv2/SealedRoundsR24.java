package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.StrategyRepositorySU1.*;
import static org.junit.Assert.*;

/** Isolated lab only. The synthetic permutations deliberately follow the candidate.
 * This proves mechanics, never skill, quality or live earned eligibility. */
public final class SealedRoundsR24 {
    final DbStore store;
    final SQLiteDatabase db;
    final Deque<Models.Draw> past=new ArrayDeque<>();
    final Random random=new Random(29287230152L);
    long through=TargetIssueResolver.sequenceOrdinalSU1("202611010240");
    public String candidate;
    public SealedRoundsR24(DbStore store){
        this.store=store;db=store.readable();
        assertEquals(0,count(db,"SELECT count(*) FROM draws"));
        assertEquals(0,count(db,"SELECT count(*) FROM su1_strategy_version"));
        long now=System.currentTimeMillis()-250;
        for(int i=239;i>=0;i--){
            Models.Draw d=random(through-i,now-i*60000L);
            d.fetchTime=d.openTime+25;
            past.add(d);
        }
        assertEquals(240,store.saveDraws(new ArrayList<>(past)));
        while(past.size()>64)past.removeFirst();
        candidate=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_SU1_PLAN",w->{
            long at=System.currentTimeMillis();
            String campaign=beginCampaign(w,"LIVE_REFRESH",through,"{\"kind\":\"LAB_SYNTHETIC_CALIBRATION_ONLY\"}",at);
            // A predeclared structural parent is required for this positive
            // control. Recalibrating an identical action has no paired gain.
            String parent=candidate(w,"EXPERT(1)",1,false,"EXPERT_MIX",null,campaign,through,
                    HashingSU1.text("SYNTHETIC_PARENT_ONLY_"+through),-1,at);
            String id=candidate(w,"EXPERT(0)",1,false,"EXPERT_MIX",parent,campaign,through,
                    HashingSU1.text("SYNTHETIC_CONTROL_ONLY_"+through),-1,at);
            w.execSQL("UPDATE su1_campaign SET status='DONE',finished_at=? WHERE campaign_id=?",new Object[]{at,campaign});
            w.execSQL("UPDATE su1_runtime_control SET mode='SHADOW',contract_hash=?,updated_at=?,reason='SYNTHETIC' WHERE singleton=1",
                    new Object[]{ACTION,at});
            long first=TargetIssueResolver.firstFutureOrdinalSU1(past.getLast(),at);
            row(w,"su1_sealed_plan","campaign_id",campaign,"strategy_id",id,
                    "dev_first",through-239,"dev_last",through-120,"val_first",through-119,"val_last",through,
                    "first_sequence",first,"last_sequence",first+1439,"selected_at",at);
            return id;
        });
    }
    public String text(String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){
            assertTrue(sql,c.moveToFirst());String v=c.getString(0);
            assertNotNull(sql,v);assertFalse(sql,c.moveToNext());return v;
        }
    }
    public long first(){return Long.parseLong(text("SELECT first_sequence FROM su1_sealed_plan WHERE strategy_id=?",candidate));}
    public long next(){return through+1;}
    public String base(){return past.getLast().issue;}
    private Models.Draw random(long seq,long open){
        Models.Draw d=new Models.Draw();
        d.issue=TargetIssueResolver.fromSequenceOrdinalSU1(seq);d.openTime=open;
        for(int i=0;i<10;i++){int j=random.nextInt(i+1);d.numbers[i]=d.numbers[j];d.numbers[j]=i+1;}
        return d;
    }
    private EventFrameSU1 frame(long open){
        int i=0,n=past.size();long[] issues=new long[n],available=new long[n];int[][] values=new int[n][];
        for(Models.Draw d:past){issues[i]=Long.parseLong(d.issue);available[i]=d.fetchTime;values[i++]=d.numbers;}
        return new EventFrameSU1(Long.parseLong(TargetIssueResolver.fromSequenceOrdinalSU1(next())),
                open,System.currentTimeMillis(),"CANONICAL_PK10_V1",issues,available,values,EventFrameBuilderSU1.generation(db));
    }
    private EvidenceLoopSU1.Prediction selected;
    public void freeze(long open,boolean confirm){
        EventFrameSU1 f=frame(open);
        String issue=Long.toString(f.targetIssue);
        int[][] history=f.history();
        var cache=new ScoreHistoryCacheSU1(2048,f);
        var budget=new BudgetTokenSU1(5000,10000000,null);
        var predictions=new LinkedHashMap<String,EvidenceLoopSU1.Prediction>();
        var page=confirm?new Su1EvidenceQueueR24.Page(db,Su1EvidenceQueueR24.Phase.CAPTURE,issue):null;
        var ids=new LinkedHashSet<String>();ids.add(candidate);
        if(confirm){
            assertEquals(4,page.rows.size());
            for(var pair:page.rows){ids.add(pair.parent);ids.add(pair.child);}
        }
        try(var atoms=new AtomLiftSU1(history)){
            for(String id:ids)predictions.put(id,EvidenceLoopSU1.prepare(db,id,f,history,atoms,cache,budget));
        }
        selected=predictions.get(candidate);
        assertNotNull(selected);
        var payload=SnapshotPayloadSU1.prepare(f);
        var active=active(db);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_SU1_PREOPEN",w->{
            assertTrue(EventFrameBuilderSU1.unchanged(store,f));
            if(!confirm){
                Member m=null;
                for(var row:active)if(candidate.equals(row.id))m=row;
                assertNotNull(m);
                var prepared=new LiveShadowLoopSU1.Prepared(m,selected.position,selected.mask,"FROZEN",
                        Su1LiveScoreR24.encode(selected.position,selected.mask,selected.raw));
                assertEquals(1,LiveShadowLoopSU1.freezeWithin(w,f,payload,cache,Collections.singletonList(prepared)));
            }else{
                assertTrue(page.unchanged(w));snapshot(w,f,payload);
                for(var cohort:page.rows){
                    int saved=EvidenceLoopSU1.save(w,cohort,f,predictions);
                    assertEquals(issue+" "+cohort.id+" remainingMs="+(open-System.currentTimeMillis())+
                            " eligible="+EvidenceLoopSU1.eligible(w,cohort,f),2,saved);
                }
                page.advance(w,page.rows.get(page.rows.size()-1),false);
            }
            return 0;
        });
    }
    public Models.Draw generateAfterOpening(long open,int turn){
        assertTrue(System.currentTimeMillis()>=open);
        Models.Draw d=random(next(),open);d.fetchTime=System.currentTimeMillis();
        if(turn>=0){
            // Intentional positive control. Use random permutations constrained to 4/5 hits.
            int pos=selected.position-1;
            while((((selected.mask>>(d.numbers[pos]-1))&1)==1)!=(turn%5!=0))d=random(next(),open);
            d.fetchTime=System.currentTimeMillis();
        }
        return d;
    }
    public void accept(Models.Draw d,SettlementTaskStoreR36.Terminal t,boolean confirm,boolean evaluated){
        if(evaluated){
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_SU1_POSTOPEN",w->{
                if(!confirm)LiveShadowLoopSU1.settleWithin(w,d,t.settlementHash,t.completedAt);
                else EvidenceLoopSU1.settleWithin(w,d,t.settlementHash,t.completedAt);
                return 0;
            });
            if(!confirm)assertEquals("1",text("SELECT count(*) FROM su1_live_shadow WHERE strategy_id=? "+
                    "AND sequence_ordinal=? AND hit IS NOT NULL",candidate,""+next()));
            else assertEquals("8",text("SELECT count(*) FROM su1_prediction p JOIN su1_settlement s "+
                    "ON s.prediction_id=p.prediction_id WHERE p.target_issue=?",d.issue));
        }
        past.add(d);past.removeFirst();through++;selected=null;
    }
}
