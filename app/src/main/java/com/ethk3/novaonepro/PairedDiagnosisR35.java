package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.PairedReviewR35;

/** One frozen reader, no use of the business writer for the legacy report. */
final class PairedDiagnosisR35 {
    private PairedDiagnosisR35(){}
    static PairedReviewR35 read(DbStore store,boolean future) {
        if(store==null)return PairedReviewR35.unavailable("NO_DATABASE");
        String path=store.readable().getPath();
        if(path==null||path.isEmpty()||":memory:".equals(path))return PairedReviewR35.unavailable("NO_FILE_SNAPSHOT");
        var signal=new CancellationSignal();
        try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY)){
            return FormulaReadR24.snapshot(db,signal,()->PairedReviewR35.read(db,System.currentTimeMillis(),future,signal));
        }catch(android.database.sqlite.SQLiteException unavailable){
            return PairedReviewR35.unavailable("SNAPSHOT_"+unavailable.getClass().getSimpleName());
        }
    }
    static PairedReviewR35 read(ReportReadContextCP4 report,boolean future) {
        report.checkpoint();
        var result=report.memo("review35/"+(future?"registered":"train"),PairedReviewR35.class,
                ()->PairedReviewR35.read(report.snapshotReadOnly(),report.nowMs(),future,report.cancellationSignal()));
        report.checkpoint();
        return result;
    }
}
