package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.system.ErrnoException;
import android.system.Os;
import android.system.StructStat;
import java.io.File;
import static com.ethk3.novaonepro.DatabaseCoordinator.*;

/**
 * A distinct read-only SQLite connection for the development page journal.
 * Only the connection survives. Every read owns a new statement/snapshot
 * and closes its cursor before returning. No positive or negative receipt
 * is cached. A file swap, I/O error or active transaction fails closed.
 */
final class TrainingReceiptReaderR24 implements AutoCloseable {
    private SQLiteDatabase reader;
    private String path;
    private long dev,inode;
    private static boolean same(StructStat a,StructStat b){
        return a.st_dev==b.st_dev&&a.st_ino==b.st_ino;
    }
    synchronized CommitOutcome read(File file,String op,CommitIdentityR31 id){
        return read(file,op,id,null);
    }

    synchronized CommitOutcome read(File file,String op,CommitIdentityR31 id,ReceiptVerifierR35 check){
        String name=file.getAbsolutePath();
        boolean reusable=false;
        try{
            StructStat before=Os.stat(name);
            if(reader!=null&&(!reader.isOpen()||!name.equals(path)||before.st_dev!=dev||before.st_ino!=inode))close();
            if(reader==null){
                reader=SQLiteDatabase.openDatabase(name,null,
                        SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                        bad->{throw new IllegalStateException("R24_RECEIPT_READ_ONLY_CORRUPTION");});
                path=name;dev=before.st_dev;inode=before.st_ino;
            }
            if(!reader.isReadOnly()||reader.inTransaction())return CommitOutcome.UNKNOWN;
            CommitOutcome observed=readPageR24(reader,op,id);
            if(observed==CommitOutcome.COMMITTED && check!=null){
                check.verify(reader);
                if(readPageR24(reader,op,id)!=CommitOutcome.COMMITTED)return CommitOutcome.UNKNOWN;
            }
            if(reader.inTransaction()||!same(before,Os.stat(name)))return CommitOutcome.UNKNOWN;
            reusable=true;
            return observed;
        }catch(ErrnoException noStableFile){return CommitOutcome.UNKNOWN;}
        finally{if(!reusable)close();}
    }
    @Override public synchronized void close(){
        SQLiteDatabase old=reader;
        reader=null;path=null;dev=inode=0L;
        if(old!=null)old.close();
    }
}
