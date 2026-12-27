package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24.*;

/** Read only. A15 can recover an observed draw, never invent a freeze, an
 * action, a label or a prospective trial. No CSV/time-unknown input qualifies. */
final class RankSourcesR24 {
    final boolean pit,journal,pins;
    final SQLiteDatabase db;
    private final Map<String,ResearchInputPinR30R1.Pin> opened=new LinkedHashMap<>();
    private String recovery;
    final Set<String> pinsUsed=new TreeSet<>();
    RankSourcesR24(SQLiteDatabase db){
        this.db=db;
        pit=has(db,"r30_pit_violation");journal=has(db,"r31_source_event");
        pins=has(db,"r27_replay_dataset")&&has(db,"r30r1_analysis_run");
    }
    static Opened original(ReplayDatasetR27.Row row,RankedResultR24 result){
        if(!row.provenanceRecorded||!(ReplayDatasetR27.READER_ABI_R31.equals(row.readerAbi)
                ||ReplayDatasetR27.READER_ABI_R35.equals(row.readerAbi))
                ||!"DRAW_FIRST_SEEN".equals(row.knowledgeScope)||row.ordinal!=result.ordinal
                ||!result.issue.equals(row.issue)||row.openTime<=0||row.knownAt<=0)return null;
        return new Opened(row.issue,row.openTime,row.knownAt,row.numbers.clone());
    }
    private Opened pinned(RankedResultR24 result){
        recovery="UNRECOVERABLE";
        if(!pins)return null;
        String sql="SELECT d.dataset_hash FROM r27_replay_dataset d WHERE d.from_issue<=? AND d.to_issue>=? "+
                "AND EXISTS(SELECT 1 FROM r30r1_analysis_run p WHERE p.dataset_hash=d.dataset_hash "+
                "AND p.status='INPUT_DATASET_PINNED') ORDER BY d.built_at DESC,d.dataset_hash LIMIT 4";
        try(Cursor ids=db.rawQuery(sql,new String[]{result.issue,result.issue})){
            while(ids.moveToNext()){
                String dataset=ids.getString(0);
                CooperativeContinuationR26.poll();
                if(!opened.containsKey(dataset)){
                    if(opened.size()>=4){recovery="PIN_READ_BUDGET";continue;}
                    ResearchInputPinR30R1.Pin p=ResearchInputPinR30R1.load(db,dataset);
                    if(p!=null){
                        ReplayDatasetR27 data=p.data;
                        if(data.rejectedRows!=0||p.recordedAt<=0||!dataset.equals(data.datasetHash))
                            throw new IllegalStateException("R24_RANK_PIN_IDENTITY");
                        // Verify retained header, canonical split, readback and original contract.
                        ReplayPinReadbackR24.verify(db,data,p.revision,false);
                    }
                    opened.put(dataset,p);
                }
                ResearchInputPinR30R1.Pin pin=opened.get(dataset);if(pin==null)continue;
                int i=Arrays.binarySearch(pin.data.ordinals,result.ordinal);
                if(i<0)continue;
                Opened source=original(pin.data.rowR31(i),result);
                if(source==null){recovery="PIN_NO_OBSERVED_DRAW";continue;}
                if(source.known>pin.recordedAt){recovery="PIN_TIMING";return null;}
                pinsUsed.add(pin.contract);return source;
            }
        }catch(RuntimeException error){
            recovery="PIN_"+ChartFactsR24.failure(error);
        }
        return null;
    }
    RankedResultR24 check(Cursor q,long at,ResearchWriteQueueR27.Batch repairs){
        RankedResultR24 r=new RankedResultR24(q);
        r.revision=q.getLong(31);
        if(q.getInt(30)!=0){r.reason="PIT_VIOLATION";return r;}
        if(!q.isNull(29)){r.reason="REVOKED";return r;}
        if(!r.eligible(at))return r;
        String stored=q.getString(28);
        boolean live=!q.isNull(14);
        Opened draw;
        if(live)draw=Opened.live(q);
        else if(stored!=null)draw=Opened.fromReceipt(stored,r.issue);
        else {
            draw=pinned(r);
            if(draw==null){r.reason=recovery;return r;}
        }
        if(r.resolve(draw,stored)){
            if(stored==null&&repairs!=null&&repairs.ops.size()<8)r.save(repairs,pit,live,journal,new LiveInputR24(db));
        }else if(live&&stored!=null&&repairs!=null&&repairs.ops.size()<8){
            // An observed correction must not resurrect the old result on hot rollover.
            // Recheck the original and the exact observed new version in the writer.
            if(draw!=null&&ReplayDatasetR27.legal(draw.draw.numbers)){
                List<Object> args=new ArrayList<>(Arrays.asList(REVOKED+r.policy,Long.toString(r.ordinal),
                        JsonR27.write(Collections.singletonMap("superseded",StatsR27.sha256(stored))),at,
                        PREFIX+r.policy,Long.toString(r.ordinal),stored,r.issue,draw.draw.openTime,draw.known));
                String sql=INSERT+"SELECT ?,?,?,? FROM r27_chart_cache k,draws d WHERE k.panel_id=? AND k.key=? "+
                        "AND k.payload_json=? AND d.issue=? AND d.open_time=? AND d.first_seen_at=?";
                for(int i=0;i<10;i++){sql+=" AND d.n"+(i+1)+"=?";args.add(draw.draw.numbers[i]);}
                repairs.add(sql,args.toArray());
            }
        }
        return r;
    }
}
