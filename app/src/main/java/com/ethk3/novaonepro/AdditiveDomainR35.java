package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

/** DB36 extensions have an independent journal, with exact DDL and attachment
 * verification. Never repair a stamped but damaged domain by replacing data. */
final class AdditiveDomainR35 {
    private final Contract scope;
    private final ExactSchemaR35 ddl;
    private final String step;
    private final java.util.WeakHashMap<SQLiteDatabase,Long> verified=new java.util.WeakHashMap<>();
    AdditiveDomainR35(String name,String[]... statements){
        if(!name.matches("[A-Z_0-9]+"))throw new IllegalArgumentException("R35_BAD_DOMAIN");
        ddl=new ExactSchemaR35(statements);
        scope=new Contract("R35_"+name,1,ddl.names());
        step=scope.domain+"_V1";
    }
    static String[] appendOnly(String table,String key){
        if(!table.matches("r35_[a-z_0-9]+"))throw new IllegalArgumentException("R35_BAD_OWNER");
        String prefix="CREATE TRIGGER "+table+"_";
        String end=" BEGIN SELECT RAISE(ABORT,'R35_RECEIPT_IMMUTABLE'); END";
        return new String[]{prefix+"frozen BEFORE UPDATE ON "+table+end,
                prefix+"retained BEFORE DELETE ON "+table+end,
                prefix+"once BEFORE INSERT ON "+table+" WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+key+")"+end};
    }

    void verify(SQLiteDatabase db){
        ddl.verify(db);
        if(!"MATCH".equals(matchReason(db,scope)))throw new IllegalStateException(step+"_STAMP");
        try(Cursor c=db.rawQuery("SELECT revision,step_id,status,cursor,after_hash FROM "+TABLE_JOURNAL
                +" WHERE domain=?",new String[]{scope.domain})){
            if(!c.moveToFirst()||c.getInt(0)!=scope.revision||!step.equals(c.getString(1))
                    ||!"COMPLETED".equals(c.getString(2))||!"DONE".equals(c.getString(3))
                    ||!fingerprint(db,scope).equals(c.getString(4))||c.moveToNext())
                throw new IllegalStateException(step+"_SEAL");
        }
    }

    private static long version(SQLiteDatabase db){
        // Read the writer connection's current schema cookie on every check.
        // No CursorWindow is needed for a scalar pragma.
        try{return android.database.DatabaseUtils.longForQuery(db,"PRAGMA main.schema_version",null);}
        catch(android.database.sqlite.SQLiteDoneException missing){
            throw new IllegalStateException("R35_CATALOG_UNREADABLE",missing);
        }
    }

    // A writer checks its own connection and schema version. Cache only
    // committed catalogs. Temp tables never supply a receipt or a fault count.
    void require(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException(step+"_TX");
        checkCatalog(db);
    }

    // A probe can only decline a write. It cannot populate the committed
    // catalog cache or authorize any subsequent writer transaction.
    void checkCatalog(SQLiteDatabase db){
        long key=version(db);
        synchronized(verified){
            Long old=verified.get(db);
            if(old!=null&&old==key)return;
        }
        verify(db);
    }

    void ensure(SQLiteDatabase db){
        boolean own=!db.inTransaction();
        if(own)db.beginTransaction();
        try{
            ensureInfrastructure(db);
            String reason=matchReason(db,scope);
            if("STAMP_MISSING".equals(reason)){
                try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE_JOURNAL+" WHERE domain=? LIMIT 1",
                        new String[]{scope.domain})){
                    if(c.moveToFirst())throw new IllegalStateException(step+"_PARTIAL_JOURNAL");
                }
                runStep(db,scope,step,ddl::installMissing);
                verifyAndStamp(db,scope);
            }else if(!"MATCH".equals(reason))throw new IllegalStateException(step+"_"+reason);
            verify(db);
            if(own)db.setTransactionSuccessful();
        }catch(RuntimeException e){throw e;}
        catch(Exception e){throw new IllegalStateException(step+"_MIGRATION",e);}
        finally{if(own)db.endTransaction();}
        if(own){
            long before=version(db);
            verify(db);
            if(before==version(db))synchronized(verified){verified.put(db,before);}
        }
    }
}
