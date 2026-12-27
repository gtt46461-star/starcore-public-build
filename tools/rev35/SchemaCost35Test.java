package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.lang.management.ManagementFactory;
import java.util.function.Supplier;
import org.junit.Test;
import static org.junit.Assert.*;

/** Test-host allocation measurement. Does not include native CursorWindow memory. */
public final class SchemaCost35Test {
    private static final int TURNS=5;
    private static long measure(Supplier<String> read,String reference,String phase) {
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        assertTrue(bean.isThreadAllocatedMemoryEnabled());
        long tid=Thread.currentThread().getId();
        long before=bean.getThreadAllocatedBytes(tid),start=System.nanoTime();
        for(int i=0;i<TURNS;i++)assertEquals(reference,read.get());
        long elapsed=System.nanoTime()-start;
        long allocated=bean.getThreadAllocatedBytes(tid)-before;
        System.out.println("R35_CATALOG "+phase+" turns="+TURNS+" perReadBytes="+allocated/TURNS
                +" meanUs="+elapsed/1000/TURNS+" hash="+reference);
        return allocated;
    }
    @Test public void repeatedSqlDoesNotRequireASecondCatalogSizedString(){
        try(var db=SQLiteDatabase.create(null)){
            var ct=new SchemaDomainCoordinatorR926.Contract("CRITICAL",414,new String[]{"root"});
            db.execSQL("CREATE TABLE root(x INTEGER PRIMARY KEY,y TEXT)");
            String literal="a|:b-跨期-𝟡 ".repeat(347);
            for(int i=0;i<144;i++)
                db.execSQL("CREATE TRIGGER g"+i+" AFTER INSERT ON root BEGIN SELECT '"+literal+i+"'; END");
            Supplier<String> reference=()->SchemaFingerprintAndroidTest.original(db,ct);
            Supplier<String> production=()->SchemaDomainCoordinatorR926.fingerprint(db,ct);
            String expected=reference.get();
            for(int i=0;i<3;i++)assertEquals(reference.get(),production.get());
            long old=measure(reference,expected,"same_catalog_full_text");
            long next=measure(production,expected,"writer");
            assertTrue("catalog heap allocation did not decrease",next<old);
        }
    }
}
