package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;

/** Cold, lossless execution pages. Compress on a cooperative worker. Replace
 * only the exact set of verified originals in the single writer. A hard
 * bound pauses new research grants without deleting audit keys or pausing
 * ordinary work, realtime decisions or Health. */
final class GrantPacketR24 {
    static final String PAGE="r24_grant_packet";
    static final int ROWS=96,MAX_BYTES=262144,MAX_PACKED=65536,MAX_PRINCIPALS=32768;
    static final String FIELDS="fence,seq,granted,pressure,parallelism,heat,cpu_ns,units,outcome,artifact,executed,proof";
    static final String PACKED="first_fence,first_seq,last_fence,last_seq,n,proof,CASE WHEN length(original)<=65536 THEN original END";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(id INTEGER PRIMARY KEY,grant_id INTEGER NOT NULL,first_fence INTEGER NOT NULL,"+
                "first_seq INTEGER NOT NULL,last_fence INTEGER NOT NULL,last_seq INTEGER NOT NULL,n INTEGER NOT NULL,"+
                "proof TEXT NOT NULL,original BLOB NOT NULL,UNIQUE(grant_id,first_fence,first_seq),FOREIGN KEY(grant_id) REFERENCES "+TABLE+"(id))");
        // A packet CAS compares immutable execution digests. No in-place
        // correction can alter bytes under an existing digest.
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_use_immutable BEFORE UPDATE ON "+EXEC+
                " BEGIN SELECT RAISE(ABORT,'IMMUTABLE_R24_GRANT_EXECUTION'); END");
    }
    static boolean room(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT coalesce(max(id),0) FROM "+TABLE,null)){
            if(!c.moveToFirst()||c.getLong(0)>=MAX_PRINCIPALS-120)return false;
        }
        // Check once per refresh, never on the hot dispatch path.
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+EXEC+" LIMIT 1 OFFSET 4095",null)){return !c.moveToFirst();}
    }
    static final class Row{
        final long fence,seq,units,executed;
        final int granted,pressure,workers;
        final String heat,outcome,artifact,digest;
        final Long cpu;
        static long n(List<?> a,int index){
            Object value=a.get(index);
            require(value instanceof Long||value instanceof Integer,"EXECUTION_INTEGER");
            return ((Number)value).longValue();
        }
        Row(GrantR24 g,List<?> raw){
            require(raw.size()==12,"ROW_LENGTH");
            fence=n(raw,0);seq=n(raw,1);
            granted=Math.toIntExact(n(raw,2));pressure=Math.toIntExact(n(raw,3));workers=Math.toIntExact(n(raw,4));
            heat=(String)raw.get(5);cpu=raw.get(6)==null?null:n(raw,6);units=n(raw,7);outcome=(String)raw.get(8);
            artifact=(String)raw.get(9);executed=n(raw,10);digest=(String)raw.get(11);
            require(fence>=0&&seq>0&&(pressure==1||pressure==0)&&granted==(pressure==1?PRESSURE:g.request)
                    &&workers>0&&heat!=null&&heat.length()<=96&&(cpu==null||cpu>=0)&&units>=0&&
                    (units>0)=="PROGRESS".equals(outcome)&&Arrays.asList("PROGRESS","PARKED","FAILED","DEPENDENCY_OR_IDLE").contains(outcome)
                    &&(artifact==null||(artifact.length()<=256&&units>0))&&executed>0&&
                    ExecutionGrantR24.proof(g.token,fence,seq,granted,pressure,workers,heat,cpu,units,outcome,artifact,executed).equals(digest),
                    "EXECUTION_DIGEST");
        }
        String key(){return fence+"/"+seq;}
        List<Object> values(){return Arrays.asList(fence,seq,granted,pressure,workers,heat,cpu,units,outcome,artifact,executed,digest);}
    }
    static Row raw(Cursor c,GrantR24 g){
        List<Object> values=new ArrayList<>(12);
        for(int i=0;i<12;i++){
            if(c.isNull(i))values.add(null);
            else if(i==5||i==8||i==9||i==11)values.add(c.getString(i));
            else{
                require(c.getType(i)==Cursor.FIELD_TYPE_INTEGER,"ROW_STORAGE");
                values.add(c.getLong(i));
            }
        }
        return new Row(g,values);
    }
    private static byte[] encode(List<List<Object>> rows){
        byte[] data=JsonR27.write(rows).getBytes(StandardCharsets.UTF_8);
        require(data.length<=MAX_BYTES,"PAGE_LENGTH");
        try(ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            try(DeflaterOutputStream dst=new DeflaterOutputStream(bytes)){dst.write(data);}
            require(bytes.size()<=MAX_PACKED,"PAGE_PACKED_LENGTH");
            return bytes.toByteArray();
        }catch(IOException failure){throw new IllegalStateException("R24_GRANT_DEFLATE",failure);}
    }
    private static String seal(GrantR24 g,byte[] bytes){
        return hash("R16_PACKET_1",g.token,HashingSU1.bytes(bytes));
    }
    static List<Row> open(Cursor c,GrantR24 g){
        byte[] bytes=c.getBlob(6);
        require(bytes!=null&&seal(g,bytes).equals(c.getString(5)),"PACKET_DIGEST");
        List<Row> rows=new ArrayList<>();
        try(InflaterInputStream src=new InflaterInputStream(new ByteArrayInputStream(bytes));
            ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];
            for(int n;(n=src.read(b))!=-1;){
                require(out.size()+n<=MAX_BYTES,"EXPANSION_LIMIT");out.write(b,0,n);
            }
            List<?> values=(List<?>)JsonR27.parse(new String(out.toByteArray(),StandardCharsets.UTF_8));
            require(!values.isEmpty()&&values.size()<=ROWS&&values.size()==c.getLong(4),"PACKET_COUNT");
            Row prev=null;
            for(Object v:values){
                Row r=new Row(g,(List<?>)v);
                require(prev==null||r.fence>prev.fence||r.fence==prev.fence&&r.seq>prev.seq,"PACKET_ORDER");
                rows.add(r);prev=r;
            }
            require(rows.get(0).fence==c.getLong(0)&&rows.get(0).seq==c.getLong(1)&&
                    prev.fence==c.getLong(2)&&prev.seq==c.getLong(3),"PACKET_KEYS");
        }catch(IOException failure){throw new IllegalArgumentException("R24_GRANT_PACKET",failure);}
        return rows;
    }
    static boolean duplicate(SQLiteDatabase db,GrantR24 g,long fence,long seq,String digest){
        String a=Long.toString(fence);
        try(Cursor q=db.rawQuery("SELECT "+PACKED+" FROM "+PAGE+" WHERE grant_id=? AND (first_fence<? OR "+
                "(first_fence=? AND first_seq<=?)) ORDER BY first_fence DESC,first_seq DESC LIMIT 1",
                new String[]{Long.toString(g.id),a,a,Long.toString(seq)})){
            if(!q.moveToFirst()||q.getLong(2)<fence||q.getLong(2)==fence&&q.getLong(3)<seq)return false;
            for(Row r:open(q,g))if(r.fence==fence&&r.seq==seq){
                require(digest.equals(r.digest),"SEALED_EXECUTION_CONFLICT");
                return true;
            }
            throw new IllegalArgumentException("R24_LATE_EXECUTION_IN_SEALED_RANGE");
        }
    }
    // Two workers may stage the same first execution before either publishes.
    // A previously sealed common prefix wins. Never consume the other worker's tail.
    static final class Pending{
        final String receipt;
        final ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        private static final String ID="grant_id=? AND first_fence=? AND first_seq=?";
        Pending(GrantR24 g,List<Row> source){
            List<Row> rows=Collections.unmodifiableList(new ArrayList<>(source));
            List<List<Object>> data=new ArrayList<>(rows.size());
            List<Object> keys=new ArrayList<>();keys.add(g.id);
            for(Row r:rows){data.add(r.values());keys.add(r.digest);}
            byte[] packed=encode(data);receipt=seal(g,packed);
            Row f=rows.get(0),l=rows.get(rows.size()-1);
            String[] id={Long.toString(g.id),Long.toString(f.fence),Long.toString(f.seq)};
            // This check executes with the writer lock. The prepared compression
            // and execution proofs remain outside the normal write transaction.
            batch.guardBefore(db->{
                if(alreadySealed(db,g,id,rows,packed))return 0;
                try(Cursor q=db.rawQuery("SELECT fence,seq,proof FROM "+EXEC+
                        " WHERE grant_id=? ORDER BY fence,seq LIMIT "+rows.size(),new String[]{id[0]})){
                    for(Row r:rows)require(q.moveToNext()&&q.getLong(0)==r.fence&&q.getLong(1)==r.seq&&
                            r.digest.equals(q.getString(2)),"PAGE_CAS");
                }
                return 0;
            });
            batch.add("INSERT INTO "+PAGE+"(grant_id,first_fence,first_seq,last_fence,last_seq,n,proof,original) "+
                    "SELECT ?,?,?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM "+PAGE+" WHERE "+ID+")",
                    g.id,f.fence,f.seq,l.fence,l.seq,rows.size(),receipt,packed,g.id,f.fence,f.seq);
            keys.add(g.id);keys.add(f.fence);keys.add(f.seq);keys.add(receipt);
            batch.add("DELETE FROM "+EXEC+" WHERE grant_id=? AND proof IN ("+
                    String.join(",",Collections.nCopies(rows.size(),"?"))+") AND EXISTS(SELECT 1 FROM "+
                    PAGE+" WHERE "+ID+" AND proof=?)",keys.toArray());
            batch.guardAfter(db->{
                long removed;
                try(Cursor q=db.rawQuery("SELECT changes()",null)){
                    require(q.moveToFirst(),"PAGE_CAS");
                    removed=q.getLong(0);
                }
                require(removed==rows.size()||removed==0&&alreadySealed(db,g,id,rows,packed),"PAGE_CAS");
                return 0;
            });
        }

        private boolean alreadySealed(SQLiteDatabase db,GrantR24 g,String[] id,List<Row> rows,byte[] packed){
            long fence,seq;
            try(Cursor c=db.rawQuery("SELECT "+PACKED+" FROM "+PAGE+" WHERE "+ID,id)){
                if(!c.moveToFirst())return false;
                fence=c.getLong(2);seq=c.getLong(3);
                if(receipt.equals(c.getString(5))){
                    Row end=rows.get(rows.size()-1);
                    require(c.getLong(4)==rows.size()&&fence==end.fence&&seq==end.seq&&
                            Arrays.equals(packed,c.getBlob(6)),"PACKET_DIGEST");
                }else{
                    List<Row> other=open(c,g);
                    for(int i=0;i<Math.min(rows.size(),other.size());i++)
                        require(rows.get(i).digest.equals(other.get(i).digest),"SEALED_EXECUTION_CONFLICT");
                }
            }
            try(Cursor q=db.rawQuery("SELECT fence,seq FROM "+EXEC+" WHERE grant_id=? ORDER BY fence,seq LIMIT 1",
                    new String[]{id[0]})){
                require(!q.moveToFirst()||q.getLong(0)>fence||q.getLong(0)==fence&&q.getLong(1)>seq,
                        "SEALED_EXECUTION_OVERLAP");
            }
            return true;
        }
    }
    static Pending next(SQLiteDatabase db){
        try(Cursor cap=db.rawQuery("SELECT coalesce(max(id),0) FROM "+PAGE,null)){
            if(!cap.moveToFirst()||cap.getLong(0)>=32768)return null;
        }
        String sql="SELECT "+COLUMNS+" FROM "+TABLE+" g WHERE g.id IN (SELECT DISTINCT grant_id FROM "+EXEC+
                " ORDER BY grant_id LIMIT 64) AND (EXISTS(SELECT 1 FROM "+TABLE+" newer WHERE newer.session=g.session AND "+
                "newer.task=g.task AND newer.id>g.id) OR NOT EXISTS(SELECT 1 FROM r26_session s WHERE s.session_id=g.session AND "+
                "s.state='RUNNING') OR EXISTS(SELECT 1 FROM "+EXEC+" x WHERE x.grant_id=g.id LIMIT 1 OFFSET "+(ROWS-1)+
                ")) ORDER BY g.id LIMIT 1";
        GrantR24 g;
        try(Cursor c=db.rawQuery(sql,null)){if(!c.moveToFirst())return null;g=new GrantR24(c);}
        List<Row> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT "+FIELDS+" FROM "+EXEC+" WHERE grant_id=? ORDER BY fence,seq LIMIT "+ROWS,
                new String[]{Long.toString(g.id)})){
            while(c.moveToNext())rows.add(raw(c,g));
        }
        return rows.isEmpty()?null:new Pending(g,rows);
    }
}
