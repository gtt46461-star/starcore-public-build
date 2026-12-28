package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.util.*;
import static com.ethk3.novaonepro.CardLedgerR35.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFactoryR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.hash;

/** Freeze numeric pages before acquiring the existing writer. Publication,
 * predecessor comparison and the ordinary evolution cursor share a commit. */
final class CardPublicationR35 {
    private static final String INSERT="INSERT INTO "+EPOCH+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
    private static String series(CardWindowR35 w,String source,int slots){
        return hash(ABI,w.initial,w.probe,source,slots);
    }
    static final class Tail {
        final String receipt,series;
        final long last;
        Tail(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT receipt,series,last FROM "+EPOCH+" ORDER BY last DESC LIMIT 1",null)){
                if(c.moveToFirst()){receipt=c.getString(0);series=c.getString(1);last=c.getLong(2);}
                else{receipt=series="";last=-1;}
            }
        }
    }
    static final class Prepared {
        final List<CardPacketR35> packets=new ArrayList<>();
        final Object[] header;
        final String receipt;
        Prepared(CardFactoryR35 f){
            require(f.next!=null&&f.trials.size()==(f.field==null?0:2*f.slots));
            List<String> keys=new ArrayList<>();
            for(int j=0;j<f.trials.size();j++){
                if((j&7)==0)CooperativeContinuationR26.poll();
                var body=new CardPacketR35(f.trials.get(j),j,f.slots);
                keys.add(body.digest);packets.add(body);
            }
            header=new Object[]{"",f.history.parentDigest,series(f.window,f.source,f.slots),f.round,f.source,
                    f.window.d.datasetHash,f.window.probe,f.period.prefix,f.window.initial,f.period.first,f.period.last,
                    f.episode,f.prior.key,f.next.key,f.firstUse==null?"":f.firstUse,f.outcome,f.slots,f.changed,
                    details(f),f.field==null?new byte[0]:f.field.checkpoint()};
            header[0]=receipt=seal(header,keys);
        }
        static String details(CardFactoryR35 f){
            Map<String,Object> details=new LinkedHashMap<>();
            details.put("scope","TRAIN_ONLY");details.put("formal",false);
            details.put("start",f.period.start);details.put("through",f.period.stop);
            details.put("read",f.prior.weight);details.put("next",f.next.weight);details.put("strikes",f.next.strikes);
            details.put("adaptive",f.selected);details.put("fixed",f.standard);details.put("earned",f.bonus);
            details.put("pairedAdaptive",f.adaptiveNet);details.put("pairedFixed",f.fixedNet);
            details.put("donors",f.nextParents);details.put("seed",f.seed);details.put("route",f.law());
            return JsonR27.write(details);
        }
        void append(ResearchWriteQueueR27.Batch batch){
            final String expected=(String)header[1];
            final long start=(long)header[9];
            batch.guardBefore(db->{
                CardLedgerR35.require(db);
                var tail=new Tail(db);
                if(!expected.equals(tail.receipt)||start<=tail.last)
                    throw new IllegalStateException("R35_CARD_STALE_PUBLICATION");
                return 0;
            });
            batch.add(INSERT,header);
            for(CardPacketR35 body:packets){
                Object[] row=body.args.clone();row[1]=receipt;batch.add(CardPacketR35.INSERT,row);
            }
            batch.guardAfter(db->{
                try(Cursor c=db.rawQuery("SELECT count(*) FROM "+TRIAL+" WHERE epoch=?",new String[]{receipt})){
                    require(c.moveToFirst()&&c.getInt(0)==packets.size());
                }
                require(receipt.equals(new Tail(db).receipt));
                return 0;
            });
        }
    }
    static String seal(Object[] header,List<String> keys){
        return hash("EPOCH",Arrays.asList(header).subList(1,19),StatsR27.sha256((byte[])header[19]),keys);
    }
    private static int[] vector(Object row){
        List<?> x=(List<?>)row;
        int[] result=new int[x.size()];
        for(int j=0;j<x.size();j++)result[j]=Math.toIntExact(((Number)x.get(j)).longValue());
        return result;
    }
    interface Visitor {
        void visit(int round,Object[] header,List<CardPacketR35.Recorded> trials);
    }
    static Object[] read(Cursor c){
        require(c.getColumnCount()==20);
        Object[] header=new Object[20];
        for(int i=0;i<19;i++){
            if(i==3||i>=8&&i<=10||i==16||i==17)header[i]=c.getLong(i);
            else header[i]=c.getString(i);
        }
        header[19]=c.getBlob(19);
        return header;
    }
    /** A rolling input can begin a different series. Keep the global
     * development watermark even if the probe population changed. */
    static int after(CardWindowR35 w,long last){
        int index=Arrays.binarySearch(w.d.ordinals,last);
        return Math.max(w.base,index>=0?index+1:-index-1);
    }
    // Close the database page before yielding, parsing or invoking a
    // visitor. Resume at the exact next immutable dispatch index.
    static List<Object[]> page(SQLiteDatabase db,String receipt,int offset,android.os.CancellationSignal cancel){
        List<Object[]> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT * FROM "+TRIAL+" WHERE epoch=? AND dispatch>=? ORDER BY dispatch LIMIT 8",
                new String[]{receipt,""+offset},cancel)){
            while(c.moveToNext())rows.add(CardPacketR35.frame(c,offset+rows.size(),receipt));
        }
        return rows;
    }
    static History open(SQLiteDatabase db,CardWindowR35 w,String source,int slots,Visitor visitor){
        CardLedgerR35.verify(db);
        String series=series(w,source,slots);
        Tail tail=new Tail(db);
        History h=new History(after(w,tail.last));
        h.parentDigest=tail.receipt;
        if(!series.equals(tail.series))return h;
        while(!tail.receipt.equals(h.parentDigest)||h.round==0){
            CooperativeContinuationR26.poll();
            Object[] head;
            try(Cursor c=db.rawQuery("SELECT * FROM "+EPOCH+" WHERE series=? AND round=?",
                    new String[]{series,""+(h.round+1)})){
                require(c.moveToFirst());
                head=read(c);
            }
            Map<?,?> details=(Map<?,?>)JsonR27.parse((String)head[18]);
            int start=Math.toIntExact(((Number)details.get("start")).longValue());
            if(h.round==0){
                String prior=(String)head[1];
                long previous=-1;
                if(!prior.isEmpty())try(Cursor p=db.rawQuery("SELECT last FROM "+EPOCH+" WHERE receipt=?",new String[]{prior})){
                    require(p.moveToFirst());previous=p.getLong(0);
                }
                require(after(w,previous)==start);
                h.next=start;h.parentDigest=prior;
            }
            require(h.next==start&&h.parentDigest.equals((String)head[1])&&h.round+1==(long)head[3]
                    &&slots==(long)head[16]&&source.equals((String)head[4])&&w.probe.equals((String)head[6])
                    &&w.initial==(long)head[8]&&h.plan.key.equals((String)head[12])
                    &&Arrays.equals(h.plan.weight,vector(details.get("read"))));
            var replay=new CardFactoryR35(w,h,source,slots);
            var range=replay.period;
            require(replay.episode.equals(head[11])&&range.prefix.equals((String)head[7])&&range.first==(long)head[9]
                    &&range.last==(long)head[10]&&range.stop==((Number)details.get("through")).longValue());
            byte[] bytes=(byte[])head[19];
            CardFieldR35 field=bytes.length==0?null:CardFieldR35.open(bytes,StatsR27.sha256(bytes));
            require((field!=null)==range.legal());
            if(field!=null)require(field.steps()==CardWindowR35.PRETRAIN&&field.through()==w.d.ordinals[range.head-1]);
            var identities=new ArrayList<String>();
            var records=new ArrayList<CardPacketR35.Recorded>();
            var qualified=new LinkedHashMap<String,CardTreeR35>();
            String receipt=(String)head[0];
            for(;;){
                CooperativeContinuationR26.poll();
                var page=page(db,receipt,records.size(),null);
                for(Object[] row:page){
                    CooperativeContinuationR26.poll();
                    require(field!=null&&records.size()<2*slots);
                    var t=new CardPacketR35.Recorded(row,records.size(),receipt,field,h,w,range,slots);
                    identities.add(t.digest);
                    if(records.isEmpty())require(t.execution.equals((String)head[14]));
                    records.add(t);
                    if("FEEDBACK".equals(t.arm)&&"DISTINCT_TRAIN_EFFECT".equals(t.reason)&&t.model.depth<4)
                        qualified.put(t.model.trial,t.model);
                }
                if(page.size()<8)break;
            }
            require(records.size()==(field==null?0:slots*2)&&receipt.equals(seal(head,identities)));
            replay.recover(field,records);
            require(Prepared.details(replay).equals(head[18])&&replay.next.key.equals(head[13])
                    &&(replay.firstUse==null?"":replay.firstUse).equals(head[14])
                    &&replay.outcome.equals(head[15])&&replay.changed==(long)head[17]);
            h.parents.clear();h.donors.clear();
            for(String key:replay.nextParents){
                CardTreeR35 donor=qualified.get(key);
                require(donor!=null&&h.parents.put(donor.trial,donor)==null&&h.donors.size()<8);
                h.donors.add(donor);
            }
            h.parentDigest=receipt;h.next=range.stop;h.round++;
            h.plan=replay.next;
            h.route=replay.law();
            if(h.route!=null)require(BoardProgramR24.structured(h.route));
            if(visitor!=null)visitor.visit(h.round,head,records);
        }
        require(h.round>0&&tail.receipt.equals(h.parentDigest)&&w.d.ordinals[h.next-1]==tail.last);
        return h;
    }
}
