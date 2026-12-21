package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Only the archived import relation is populated. This test never
 * opens a business database or creates predictions, grants or orders. */
@RunWith(AndroidJUnit4.class)
public final class PathHistoryR24AndroidTest {
    @Test public void committedImportCursorIsOrderedBoundedAndClosesAcrossAReopen()throws Exception{
        var path=ResearchDutyR24AndroidTest.file();
        long start=TargetIssueResolver.sequenceOrdinalSU1("202611240030");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                ResearchDutyR24AndroidTest.tx(db,()->{
                    db.execSQL(HistoryImportR27.DDL);
                    HistoryImportR27.ensureR31PublicationSchema(db);
                    db.execSQL("INSERT INTO r31_history_import_run(job_id,source_hash,parser_abi,source_path,source_bytes,"
                        +"data_role,status,owner_epoch,fence,owner_pid,owner_boot,lease_elapsed_ms,created_at) "
                        +"VALUES('p','digest','test','synthetic',1,'REPLAY_ONLY_CANONICAL_OLDER','STAGING','owner',1,1,'boot',1,1)");
                    for(long t=start+1;t>=start-1005;t--){
                        if(t==start-510)continue;
                        int[] values=new int[10];
                        for(int j=0;j<10;j++)values[j]=1+(int)((j+t)%10);
                        db.execSQL("INSERT INTO r31_history_import_row(job_id,issue,ordinal,numbers,status,source_line,row_hash)"
                            +" VALUES('p',?,?,?,'IMPORTED',?,'row')",new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(t),
                            t,HistoryImportR27.join(values),start+2-t});
                    }
                });
                assertTrue(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                assertNull(PathArchiveR24.published(db,start,1100));
                ResearchDutyR24AndroidTest.tx(db,()->db.execSQL(
                    "UPDATE r31_history_import_run SET completed_at=1000,status='COMPLETE',publish_seq=1 WHERE job_id='p'"));
                assertNull(PathArchiveR24.published(db,start,1000));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                var archive=PathArchiveR24.published(db,start,1001);
                assertNotNull(archive);
                assertEquals(1004,archive.n);assertEquals(1,archive.gaps);
                assertEquals(start-1,archive.ordinal[1003]);assertEquals(start-1005,archive.ordinal[0]);
                var rows=new ArrayList<ReplayDatasetR27.Row>();
                HistoryImportR27.appendOlder(db,rows,TargetIssueResolver.fromSequenceOrdinalSU1(start),10000);
                var list=PathArchiveR24.published(rows,start,1001);
                assertNotNull(list);
                assertEquals(list.identity,archive.identity);
                assertArrayEquals(list.forward,archive.forward);
                assertArrayEquals(list.reverse,archive.reverse);
                assertTrue(archive.before(start,1001));assertFalse(archive.before(start-1,1001));
                var restored=new PathArchiveR24.Reader(null,db).load(start,1001);
                assertEquals(archive.identity,restored.identity);
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
