package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.sun.management.ThreadMXBean;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Objects;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

/** Independent oracle for the two R952 writer cuts. The captured database stays read-only. */
public final class SchemaFrames35Host {
    private static byte[] observed(SQLiteDatabase db) throws Exception {
        Method method=SchemaDomainCoordinatorR926.class.getDeclaredMethod(
                "extensionInspectionIdentity",SQLiteDatabase.class,Contract.class);
        method.setAccessible(true);
        return (byte[])method.invoke(null,db,criticalContract());
    }

    // Keep the original one-frame-per-row format independent of production SQL.
    private static byte[] expected(SQLiteDatabase db)throws Exception {
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        String[] columns={"type","name","tbl_name","sql"};
        StringBuilder record=new StringBuilder();
        for(String column:columns) {
            if(record.length()>0)record.append("||");
            record.append("typeof(").append(column).append(")||ifnull(length(CAST(").append(column)
                    .append(" AS BLOB)),0)||':'||ifnull(").append(column).append(",'')");
        }
        try(Cursor c=db.rawQuery("SELECT CAST("+record+" AS BLOB) FROM main.sqlite_master ORDER BY rowid",null)){
            while(c.moveToNext())sha.update(c.getBlob(0));
        }
        Contract critical=criticalContract();
        sha.update((byte)0xff);
        fields(db,sha,"SELECT revision,contract_hash,fingerprint,state FROM main."+TABLE_DOMAIN+
                " WHERE domain=?",new String[]{critical.domain});
        sha.update((byte)0xfe);
        fields(db,sha,"SELECT step_id,status FROM main."+TABLE_JOURNAL+
                " WHERE domain=? AND revision=? ORDER BY step_id",
                new String[]{critical.domain,String.valueOf(critical.revision)});
        return sha.digest();
    }

    private static void fields(SQLiteDatabase db,MessageDigest sha,String sql,String[] args) {
        try(Cursor c=db.rawQuery(sql,args)) {
            while(c.moveToNext())for(int i=0;i<c.getColumnCount();i++){
                sha.update((byte)c.getType(i));
                if(c.isNull(i))continue;
                byte[] bytes=c.getString(i).getBytes(StandardCharsets.UTF_8);
                sha.update(ByteBuffer.allocate(4).putInt(bytes.length).array());
                sha.update(bytes);
            }
        }
    }

    @Test public void multiplePagesGapsOversizedSqlAndDifferentEncodings()throws Exception {
        for(String encoding:new String[]{"UTF-8","UTF-16le","UTF-16be"}){
            // Android creates its metadata table before PRAGMA encoding can change
            // the default. Native runs supply freshly created, disposable encoded files.
            String fixtures=System.getenv("REV35_ENCODINGS");
            try(SQLiteDatabase db=fixtures==null ? SQLiteDatabase.create(null)
                    : SQLiteDatabase.openDatabase(new File(fixtures,encoding+".db").getPath(),null,0)){
                if(fixtures==null)db.execSQL("PRAGMA encoding='"+encoding+"'");
                ensureInfrastructure(db);
                try(Cursor c=db.rawQuery("PRAGMA encoding",null)){
                    assertTrue(c.moveToFirst());
                    assertEquals(encoding,c.getString(0));
                }
                db.beginTransaction();
                try {
                    db.execSQL("PRAGMA reverse_unordered_selects=ON");
                    for(int i=0;i<260;i++){
                        db.execSQL("CREATE TABLE \"雪 🧭:"+i+"\"(v UNIQUE)");
                        if(i%11==1)db.execSQL("DROP TABLE \"雪 🧭:"+i+"\"");
                        if(i%64==0)assertArrayEquals(expected(db),observed(db));
                    }
                    byte[] a=observed(db);
                    db.execSQL("CREATE VIEW lengthy AS SELECT '"+"💧".repeat(42_000)+"' AS lengthyvalue");
                    byte[] b=observed(db);
                    assertFalse(Arrays.equals(a,b));
                    assertArrayEquals(expected(db),b);
                    db.execSQL("PRAGMA writable_schema=ON");
                    db.execSQL("UPDATE sqlite_master SET sql=CAST(x'610062ff' AS BLOB) WHERE name='lengthy'");
                    db.execSQL("UPDATE sqlite_master SET rowid=-9223372036854775808 WHERE name='雪 🧭:0'");
                    db.execSQL("UPDATE sqlite_master SET rowid=9223372036854775807 WHERE name='lengthy'");
                    byte[] d=observed(db);
                    assertFalse(Arrays.equals(b,d));
                    assertArrayEquals(expected(db),d);
                } finally {db.endTransaction();}
                assertArrayEquals(expected(db),observed(db));
            }
        }
    }

    @Test public void capturedFramesAndAllocationCost()throws Exception {
        File f=new File(Objects.requireNonNull(System.getenv("REV35_DB"))).getCanonicalFile();
        String before=ReportArchiveCP4.hash(f);
        ThreadMXBean bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();
        long id=Thread.currentThread().getId();
        long[] times=new long[21],alloc=new long[times.length];
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertTrue(db.isReadOnly());
            byte[] ref=expected(db);
            for(int i=-3;i<times.length;i++){
                long start=bean.getCurrentThreadCpuTime(),bytes=bean.getThreadAllocatedBytes(id);
                byte[] current=observed(db);
                if(i>=0){
                    times[i]=bean.getCurrentThreadCpuTime()-start;
                    alloc[i]=bean.getThreadAllocatedBytes(id)-bytes;
                }
                assertArrayEquals(ref,current);
            }
            Arrays.sort(times);Arrays.sort(alloc);
            System.out.println("R35_CATALOG snapshot="+before+" identity="+java.util.HexFormat.of().formatHex(ref)
                    +" runs="+times.length+" cpuNs="+times[10]+" medianBytes="+alloc[10]);
        }
        assertEquals(before,ReportArchiveCP4.hash(f));
    }
}
