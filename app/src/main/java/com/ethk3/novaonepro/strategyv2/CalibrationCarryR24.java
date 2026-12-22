package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationRowsR27.Row;

/**
 * The live lane cannot replay H_SELECT. It can advance an already fitted
 * calendar with sealed pages from the previous publication. Old input is
 * authenticated before any row is used. A changed source, missing page or
 * damaged byte sends work back to the independent calibration worker.
 */
final class CalibrationCarryR24 {
    static final String TABLE="r27_calibration_tail_r24",FORMAT="R24_CAUSAL_PAGES_1";
    static final int PAGE=32,LIMIT=5000,MAX_PAGES=1+(LIMIT+PAGE-2)/PAGE+1;
    // One extra row preserves the original one-period embargo at the left edge.
    static final int TRAIN=CalibrationRowsR27.FIT+CalibrationRowsR27.EMBARGO;
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id TEXT NOT NULL,slot INTEGER NOT NULL,"+
                "lo INTEGER NOT NULL,hi INTEGER NOT NULL,original TEXT NOT NULL,payload BLOB NOT NULL,"+
                "PRIMARY KEY(id,slot))");
    }

    static final class Page {
        final long slot,lo,hi;
        final String original,commitment;
        final byte[] payload;
        Page(long slot,long lo,long hi,String original,byte[] payload){
            need(slot>=-1&&lo>=0&&hi>=lo&&original!=null&&original.length()==64&&
                    payload!=null&&payload.length>=4&&payload.length<=4096,"CALIBRATION_PAGE_SHAPE");
            this.slot=slot;this.lo=lo;this.hi=hi;this.original=original;this.payload=payload;
            commitment=hash(FORMAT,slot,lo,hi,original,StatsR27.sha256(payload));
        }
        static Page pack(long slot,long lo,long hi,String original,List<Row> rows){
            try{
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                DataOutputStream out=new DataOutputStream(bytes);
                int first=slot<0?Math.max(0,rows.size()-TRAIN):0;
                out.writeInt(rows.size()-first);
                for(int i=first;i<rows.size();i++){
                    Row r=rows.get(i);
                    need(r.identityMatches&&r.ordinal>0&&LiveInputR24.exact(r.issue,r.ordinal)
                            &&(slot<0?"REPLAY":"FUTURE").equals(r.source),"CALIBRATION_PAGE_IDENTITY");
                    if(slot<0)out.writeLong(r.ordinal);
                    else{
                        need(hi-i==r.ordinal,"CALIBRATION_PAGE_ORDER");
                        out.writeLong(r.frozenAt);out.writeLong(r.openTime);
                    }
                    out.writeDouble(r.score);out.writeByte(r.hit);out.writeByte(r.position);
                    out.writeBoolean(r.evaluationPresent);out.writeBoolean(r.predeclaredAct);
                }
                out.flush();
                return new Page(slot,lo,hi,original,bytes.toByteArray());
            }catch(IOException impossible){throw new AssertionError(impossible);}
        }
        void decode(List<Row> to,int position,long first,long replayCount) {
            try{
                DataInputStream in=new DataInputStream(new ByteArrayInputStream(payload));
                int n=in.readInt();
                need(n>=0&&(slot<0?n==Math.min(TRAIN,replayCount):n<=PAGE&&n==hi-lo+1),"CALIBRATION_PAGE_COUNT");
                long previous=-1;
                for(int i=0;i<n;i++){
                    long ordinal=slot<0?in.readLong():hi-i;
                    long frozen=slot<0?0:in.readLong(),open=slot<0?0:in.readLong();
                    double score=in.readDouble();int y=in.readByte(),pos=in.readByte();
                    boolean valid=in.readBoolean(),act=in.readBoolean();
                    need((position==0?pos>=1&&pos<=10:position==pos)&&ordinal>0&&(slot<0?
                            ordinal>previous&&ordinal<first&&valid&&act&&Double.isFinite(score)&&y>=0&&y<=1:
                            ordinal>=first&&ordinal>=lo&&ordinal<=hi),"CALIBRATION_PAGE_BOUNDS");
                    to.add(new Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal),slot<0?"REPLAY":"FUTURE",
                            frozen,open,score,y,pos,valid,true,ordinal,act));
                    previous=ordinal;
                }
                need(in.read()==-1,"CALIBRATION_PAGE_EXTRA");
            }catch(IOException broken){throw new Gap("CALIBRATION_PAGE_IO");}
        }
    }

    final TreeMap<Long,Page> pages=new TreeMap<>();
    final List<Page> dirty=new ArrayList<>();
    final List<Row> rows=new ArrayList<>();
    int refreshed;

    /** A background turn can run between ingestion and payment. Include
     * actual active receipt heads so a newly paid label reopens the work. */
    static String watermark(SQLiteDatabase db){
        StringBuilder out=new StringBuilder();
        out.append(epoch(db)).append('|').append(PairedFenceR24.epoch(db));
        try(Cursor c=db.rawQuery("SELECT s.policy_hash,e.last_ordinal,e.n,s.semantic_abi FROM r27_live_shadow s"+
                " JOIN r27_eprocess e ON e.policy_hash=s.policy_hash WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1')"+
                " ORDER BY s.global_index",null)){
            while(c.moveToNext())out.append('|').append(c.getString(0)).append(':').append(c.getLong(1))
                    .append(':').append(c.getLong(2)).append(':').append(c.getString(3));
        }
        return StatsR27.sha256(out.toString());
    }

    static boolean alreadyReviewed(SQLiteDatabase db,String policy){
        try{
            var current=new Head(db,policy);
            if(current.blocked||current.input==null)return false;
            var probe=new LinkedHashMap<String,Object>();
            probe.put("updatedAt",current.published);
            return CalibrationVersionR24.bind(db,policy,probe);
        }catch(Gap pending){return false;}
    }

    /** Eligible warm publications stay in the existing worker, queue, claim
     * and model domain. There is no selectTrace or historical fallback here. */
    static long advance(SQLiteDatabase db,long head,long deadline,QualificationInboxR29.Commit writer)throws Exception {
        if(DecisionClockR24.locked(db,head+1))return 0;
        long updated=0;
        for(var owner:LiveShadowsR27.shadows(db,"('ACTIVE','ACTIVE_REPAIR1')")){
            CooperativeContinuationR26.poll();
            if(System.currentTimeMillis()>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS||ResearchWriteQueueR27.p0Writing())break;
            var st=StoreR27.readEprocess(db,owner.id);
            if(st==null||!SequentialQualificationR27.QUALIFIED.equals(st.state)||st.acts<CertificateGateR27.MIN_ACTS||
                    st.lastOrdinal!=head)continue;
            if(alreadyReviewed(db,owner.id))continue;
            var b=new ResearchWriteQueueR27.Batch();
            String status=CalibrationVersionR24.append(db,b,owner,null);
            if(!"PUBLISHED".equals(status))continue;
            b.guardBefore(current->!DecisionClockR24.locked(current,head+1)&&
                    LiveShadowsR27.sameDrawHead(current,TargetIssueResolver.fromSequenceOrdinalSU1(head),deadline)&&
                    System.currentTimeMillis()<deadline-LiveShadowsR27.FREEZE_MARGIN_MS?0:-1);
            try{if(writer.commit("CALIBRATION",b))updated++;}
            catch(IllegalStateException lost){
                if(!QualificationInboxR29.precondition(lost)&&!(lost instanceof Gap))throw lost;
            }
        }
        return updated;
    }

    private static String root(SortedMap<Long,Page> pages){
        var commits=new ArrayList<String>();
        for(Page p:pages.values())commits.add(p.commitment);
        return hash(FORMAT,commits);
    }
    static TreeMap<Long,Page> load(SQLiteDatabase db,Source source,Map<?,?> prior){
        TreeMap<Long,Page> result=new TreeMap<>();
        try(Cursor c=db.rawQuery("SELECT slot,lo,hi,original,CASE WHEN length(payload)<=4096 THEN payload END FROM "+
                TABLE+" WHERE id=? ORDER BY slot LIMIT "+(MAX_PAGES+1),new String[]{source.policy})){
            while(c.moveToNext()){
                Page p=new Page(c.getLong(0),c.getLong(1),c.getLong(2),c.getString(3),c.getBlob(4));
                result.put(p.slot,p);
            }
        }
        need(result.size()<=MAX_PAGES&&result.containsKey(-1L)&&root(result).equals(prior.get("validation"))&&
                result.get(-1L).original.equals(prior.get("fitHash")),"CALIBRATION_PAGE_SEAL");
        return result;
    }

    CalibrationCarryR24(SQLiteDatabase db,Source source,int position,List<Row> train,Map<String,Object> refs,Map<?,?> prior){
        var paid=source.prefix;
        boolean warm=prior!=null;
        TreeMap<Long,Page> previous=warm?load(db,source,prior):new TreeMap<>();
        Page history=warm?previous.get(-1L):Page.pack(-1,0,0,(String)refs.get("fitHash"),train);
        if(warm)history.decode(rows,position,paid.first,(Long)refs.get("fitRowsAvailable"));
        else {rows.addAll(train);dirty.add(history);}
        pages.put(-1L,history);
        long lower=Math.max(paid.first,paid.through-LIMIT+1);
        long upper=paid.through;
        for(long i=(upper-paid.first)/PAGE;i>=0;i--){
            CooperativeContinuationR26.poll();
            long start=paid.first+i*PAGE;
            long lo=Math.max(lower,start),hi=Math.min(upper,start+PAGE-1);
            if(hi<lo)break;
            Page p=previous.get(i);
            if(p!=null&&p.lo==lo&&p.hi==hi){
                p.decode(rows,position,paid.first,0);
            }else{
                // The upper partial page and the sliding left page can change.
                // Never turn a hot invocation into a historical rebuild.
                refreshed+=Math.toIntExact(hi-lo+1);
                need(!warm||refreshed<=2*PAGE,"CALIBRATION_PAGE_BACKLOG");
                ArrayList<Row> edge=new ArrayList<>();
                String proof=LiveShadowsR27.readWindowR24(db,source.policy,position,paid,edge,true,lo,hi);
                need(proof!=null,"WAIT_CALIBRATION_FREEZE_OR_RECEIPT");
                p=Page.pack(i,lo,hi,proof,edge);
                dirty.add(p);rows.addAll(edge);
            }
            pages.put(i,p);
        }
        need(pages.size()<=MAX_PAGES&&pages.size()>=2,"CALIBRATION_PAGE_SHAPE");
        refs.put("pageFormat",FORMAT);
        refs.put("paidEpoch",source.paidEpoch);
        refs.put("validation",root(pages));
    }

    void append(ResearchWriteQueueR27.Batch b,String policy){
        long lo=pages.higherKey(-1L),hi=pages.lastKey();
        b.add("DELETE FROM "+TABLE+" WHERE id=? AND slot<>-1 AND (slot<? OR slot>?)",policy,lo,hi);
        // Maximum 12 * 6 bind variables per statement, only changed pages.
        for(int base=0;base<dirty.size();base+=12){
            StringJoiner sql=new StringJoiner(",","INSERT OR REPLACE INTO "+TABLE+" VALUES ","");
            List<Object> values=new ArrayList<>();
            for(int i=base;i<Math.min(dirty.size(),base+12);i++){
                Page p=dirty.get(i);sql.add("(?,?,?,?,?,?)");
                Collections.addAll(values,policy,p.slot,p.lo,p.hi,p.original,p.payload);
            }
            b.add(sql.toString(),values.toArray());
        }
    }
}
