package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.RetentionArchiveProtocolCP12.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.*;
import static com.ethk3.novaonepro.SettlementArchiveR35.*;
import static com.ethk3.novaonepro.SourceHistory35Test.add;

public final class SettlementArchive35Test {
    private static String hash(String value){return V51ChecksumEngine.sha256(value);}
    static final class Cold implements AutoCloseable {
        final File root;
        final SQLiteDatabase db=SQLiteDatabase.create(null);
        final Models.Draw d=rows(BASE,1).get(0);
        final List<File> generated=new ArrayList<>();
        Cold()throws Exception{
            root=new File(System.getProperty("java.io.tmpdir"),"cp12-original-"+UUID.randomUUID());
            assertTrue(new File(root,CAS_DIRECTORY).mkdirs());
            SettlementRepair35Test.install(db);
            SettlementArchiveRecoveryR35.DOMAIN.ensure(db);
            tx(db,()->{
                db.execSQL("CREATE TABLE IF NOT EXISTS "+A+"(archive_id TEXT PRIMARY KEY,source_table TEXT NOT NULL,"
                        +"first_issue TEXT NOT NULL,last_issue TEXT NOT NULL,row_count INTEGER NOT NULL,archive_hash TEXT NOT NULL UNIQUE,"
                        +"relative_path TEXT NOT NULL,state TEXT NOT NULL,source_schema_hash TEXT NOT NULL,manifest_hash TEXT NOT NULL,"
                        +"summary_json TEXT NOT NULL,summary_hash TEXT NOT NULL,created_at INTEGER NOT NULL,verified_at INTEGER,expires_at INTEGER)");
                db.execSQL("CREATE TABLE IF NOT EXISTS "+M+"(archive_id TEXT,source_table TEXT,source_key_hash TEXT,row_hash TEXT,"
                        +"key_canonical BLOB,source_rowid INTEGER,source_generation INTEGER,PRIMARY KEY(archive_id,source_table,source_key_hash))");
                add(db,d,true);
                SettlementRepair35Test.freeze(db,d,d.openTime-55000L);
            });
        }
        Receipt archive(String table)throws Exception{
            var fields=new ArrayList<>(Arrays.asList(SettlementArchiveR35.fields(table)));
            if(table.equals(D))fields.add("raw_json");
            Object[] row=new Object[fields.size()];long source;
            try(var c=db.rawQuery("SELECT rowid,"+String.join(",",fields)+" FROM "+table,null)){
                assertTrue(c.moveToFirst());source=c.getLong(0);
                for(int i=0;i<row.length;i++){
                    if(!c.isNull(i+1))row[i]=c.getType(i+1)==RetentionRowCodecCP5.INTEGER?
                            Long.valueOf(c.getLong(i+1)):c.getString(i+1);
                }
                assertFalse(c.moveToNext());
            }
            if(table.equals(D))row[row.length-1]=String.join("",Collections.nCopies(5000,"ignored raw bytes "));
            String schema=hash("shape:"+table),snapshot=hash("snapshot");
            var shape=new RetentionRowCodecCP5.TableShape(table,schema,"UTF-8",fields,Collections.singletonList(fields.get(0)),snapshot);
            class Source implements RetentionRowCodecCP5.RowSource{
                boolean done;
                public boolean next(){if(done)return false;done=true;return true;}
                public byte[] canonicalKey()throws IOException{return RetentionRowCodecCP5.primaryKey(shape,this);}
                public int type(int i){return row[i] instanceof Long?1:row[i]==null?0:3;}
                public long length(int i){return type(i)==0?0:type(i)==1?8:bytes(i).length;}
                public long scalarBits(int i){return (Long)row[i];}
                byte[] bytes(int i){return ((String)row[i]).getBytes(StandardCharsets.UTF_8);}
                public int readBytes(int i,long start,byte[] buffer,int max){
                    byte[] src=bytes(i);int size=(int)Math.min(max,src.length-start);
                    System.arraycopy(src,(int)start,buffer,0,size);return size;
                }
            }
            ByteArrayOutputStream stream=new ByteArrayOutputStream();
            var digest=RetentionRowCodecCP5.writeTable(shape,new Source(),stream,()->{});
            File cas=casFile(root,digest.rawSha256);generated.add(cas);
            try(var out=new FileOutputStream(cas)){stream.writeTo(out);out.getFD().sync();}
            var page=new Page(table,TARGET,P+60000L,schema,hash("release"),hash("registry"),Collections.singletonList(new RowVersion(source,3L)));
            Member[] member={null};
            RetentionRowCodecCP5.readVerify(new ByteArrayInputStream(stream.toByteArray()),new RetentionRowCodecCP5.RowConsumer(){
                byte[] key;
                public void beginTable(RetentionRowCodecCP5.TableShape s){}
                public void beginRow(long i,byte[] bytes){key=bytes;}
                public void cellHeader(int i,int type,long length){}
                public void cellBytes(int i,byte[] b,int at,int count){}
                public void endRow(String sha){member[0]=new Member(source,3L,key,sha);}
                public void endTable(RetentionRowCodecCP5.ArchiveDigest total){}
            },()->{});
            var receipt=new Receipt(page,digest.rawSha256,digest.byteCount,snapshot,digest.rowHashChainRoot,P+80000L,Collections.singletonList(member[0]));
            String summary=new org.json.JSONObject().put("revision","RETENTION_PAGE_CP12_1").put("requestId",page.requestId)
                    .put("cutoffIssue",TARGET).put("rowCount",1).toString();
            tx(db,()->{
                db.execSQL("INSERT INTO "+A+"(archive_id,source_table,first_issue,last_issue,row_count,archive_hash,relative_path,state,"
                        +"source_schema_hash,manifest_hash,summary_json,summary_hash,created_at,verified_at,expires_at)"
                        +" VALUES(?,?,'','',1,?,?,'PRUNED',?,?,?,?,?,?,?)",new Object[]{receipt.archiveId,table,receipt.archiveHash,receipt.relativePath,
                        schema,receipt.manifestHash,summary,sha(summary.getBytes(StandardCharsets.UTF_8)),P+80000L,P+80000L,P+90000L});
                db.execSQL("INSERT INTO "+M+" VALUES(?,?,?,?,?,?,?)",new Object[]{receipt.archiveId,table,member[0].keyHash,
                        member[0].rowHash,member[0].key(),source,3L});
            });
            return receipt;
        }
        public void close(){
            db.close();for(File f:generated)if(f.isFile())assertTrue(f.delete());
            assertTrue(new File(root,CAS_DIRECTORY).delete());assertTrue(root.delete());
        }
    }
    @Test public void noIssueRangeRequiredButEveryOriginalByteAndLinkIsRequired()throws Exception{
        try(var c=new Cold()){
            for(String name:new String[]{D,C,O}){
                var receipt=c.archive(name);
                var page=SettlementArchiveR35.open(c.db,c.root,receipt.archiveId,()->{});
                assertEquals(1,page.rows.size());assertEquals(BASE,page.rows.get(0).target);
                assertEquals(receipt.byteCount,page.length);
                assertEquals(receipt.members.get(0).rowHash,page.rows.get(0).index.rowHash);
                assertEquals(receipt.manifestHash,page.meta.manifest);
                assertThrows(InterruptedIOException.class,()->SettlementArchiveR35.open(c.db,c.root,receipt.archiveId,
                        ()->{throw new InterruptedIOException("cancelled");}));
                if(name.equals(D)){
                    assertEquals(P,page.rows.get(0).integer("open_time"));assertTrue(page.length>90000L);
                }
                System.out.println("SYNTHETIC verified SCROW "+name+" target="+BASE+" size="+page.length);
            }
        }
        for(String problem:new String[]{"missing","damage","generation","key","member","summary","manifest","row","path","expired"}){
            try(var c=new Cold()){
                Receipt receipt=c.archive(D);File f=casFile(c.root,receipt.archiveHash);
                switch(problem){
                    case "missing":assertTrue(f.delete());break;
                    case "damage":try(var out=new RandomAccessFile(f,"rw")){out.seek(70000);out.writeByte(0);}break;
                    case "generation":c.db.execSQL("UPDATE "+M+" SET source_generation=4");break;
                    case "key":c.db.execSQL("UPDATE "+M+" SET key_canonical=x'00'");break;
                    case "member":c.db.execSQL("DELETE FROM "+M);break;
                    case "row":c.db.execSQL("UPDATE "+M+" SET row_hash=?",new Object[]{hash(problem)});break;
                    case "manifest":c.db.execSQL("UPDATE "+A+" SET manifest_hash=?",new Object[]{hash(problem)});break;
                    case "summary":c.db.execSQL("UPDATE "+A+" SET summary_json='{}'");break;
                    case "path":c.db.execSQL("UPDATE "+A+" SET relative_path='../ignored'");break;
                    case "expired":c.db.execSQL("UPDATE "+A+" SET state='EXPIRED_SUMMARIZED'");break;
                }
                var error=assertThrows(IOException.class,()->SettlementArchiveR35.open(c.db,c.root,receipt.archiveId,()->{}));
                System.out.println("SYNTHETIC withheld SCROW "+problem+" "+error.getMessage());
            }
        }
    }
    private static final long NOW=P+150000L;
    static int apply(SQLiteDatabase db,SettlementArchiveR35 page,boolean commit)throws IOException{
        db.beginTransaction();
        try{
            int n=SettlementArchiveRecoveryR35.apply(db,page,NOW);
            if(commit)db.setTransactionSuccessful();
            return n;
        }finally{db.endTransaction();}
    }
    static SettlementArchiveR35 read(Cold c,Receipt receipt)throws IOException{
        return SettlementArchiveR35.open(c.db,c.root,receipt.archiveId,()->{});
    }
    @Test public void coldOriginalAndConfirmationReattachOnlyToOutstandingConsumer()throws Exception{
        try(var c=new Cold()){
            var db=c.db;
            var original=SettlementTruthR35.read(db,BASE);
            var ad=c.archive(D);var ac=c.archive(C);
            assertTrue(SettlementArchiveRecoveryR35.protectedPage(db,C,ac.archiveId));
            tx(db,()->{db.execSQL("DELETE FROM "+D);db.execSQL("DELETE FROM "+C);});
            assertEquals(0,SettlementRepair35Test.page(db,true,4));
            for(int n=0;n<2;n++){
                String key=SettlementArchiveRecoveryR35.next(db,NOW);
                assertFalse(key.isEmpty());
                assertEquals(0,apply(db,SettlementArchiveR35.open(db,c.root,key,()->{}),true));
            }
            assertTrue(SettlementArchiveRecoveryR35.protectedPage(db,D,ad.archiveId));
            assertEquals(ad.archiveId,SettlementArchiveRecoveryR35.next(db,NOW));
            assertEquals(1,apply(db,read(c,ad),false)); // failure after dependent insert, before COMMIT
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DrawDependencyInputCP12.TABLE));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+SettlementArchiveRecoveryR35.B));
            assertEquals(1,apply(db,read(c,ad),true));
            assertEquals(0,apply(db,read(c,ad),true));
            assertEquals(0,SettlementRepair35Test.page(db,true,4));
            assertEquals(ac.archiveId,SettlementArchiveRecoveryR35.next(db,NOW));
            assertEquals(1,apply(db,read(c,ac),true));
            assertEquals("",SettlementArchiveRecoveryR35.next(db,NOW));
            assertEquals(original.input,SettlementTruthR35.read(db,BASE).input);
            assertEquals("0",text(db,"SELECT COUNT(*) FROM draws"));
            assertEquals(1,SettlementRepair35Test.page(db,true,4));
            assertEquals(0,SettlementRepair35Test.page(db,true,4));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+T+" WHERE status='PENDING' AND draw_hash='"+original.hash+"'"));
            assertEquals("2",text(db,"SELECT COUNT(*) FROM "+SettlementArchiveRecoveryR35.B+" WHERE input='"+original.input+"'"));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R811_DRAW_PROVENANCE));
            System.out.println("SYNTHETIC CP12 verified cold recovery original="+original.input+" hot=0 canonical=1 task=1 label=0");
        }
    }
    @Test public void staleOrRevisedOrUnneededBytesCannotRecreateHistoryOrAPrediction()throws Exception{
        for(String fault:new String[]{"version","revised","unneeded","overlap","unconfirmed","terminal","missing"}){
            try(var c=new Cold()){
                SQLiteDatabase db=c.db;
                String table=fault.equals("unconfirmed")?C:fault.equals("terminal")?O:D;
                if(table.equals(C))db.execSQL("UPDATE "+C+" SET status='DRAW_CONFLICT_HARD_BLOCK',conflict_count=1");
                if(table.equals(O))db.execSQL("UPDATE "+O+" SET settled=1");
                var receipt=c.archive(table);
                var page=read(c,receipt);
                if(!fault.equals("overlap"))db.execSQL("DELETE FROM "+table);
                assertEquals(0,apply(db,page,true));
                boolean fail=true;
                switch(fault){
                    case "version":db.execSQL("UPDATE "+M+" SET source_generation=19");break;
                    case "revised":db.execSQL("UPDATE "+C+" SET canonical_draw_hash=?",new Object[]{hash("revised")});break;
                    case "overlap":db.execSQL("UPDATE draws SET fetch_time=fetch_time+1");fail=false;break;
                    case "unneeded":
                        db.execSQL("DELETE FROM "+O);fail=false;
                        assertFalse(SettlementArchiveRecoveryR35.protectedPage(db,D,receipt.archiveId));break;
                    case "terminal":
                        SettlementRepair35Test.freeze(db,c.d,c.d.openTime-55000L);
                        assertTrue(SettlementArchiveRecoveryR35.priorTerminal(db,BASE));
                        assertEquals(0,SettlementRepair35Test.page(db,true,4));fail=false;break;
                    case "missing":
                        tx(db,()->SettlementArchiveRecoveryR35.failure(db,receipt.archiveId,NOW,"BYTES_MISSING"));
                        assertEquals("",SettlementArchiveRecoveryR35.next(db,NOW+59999));
                        assertEquals(receipt.archiveId,SettlementArchiveRecoveryR35.next(db,NOW+60000));
                        continue;
                }
                if(fail)assertThrows(IOException.class,()->apply(db,page,true));
                else assertEquals(0,apply(db,page,true));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DrawDependencyInputCP12.TABLE));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM "+T));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM "+SettlementArchiveRecoveryR35.B));
            }
        }
    }
}
