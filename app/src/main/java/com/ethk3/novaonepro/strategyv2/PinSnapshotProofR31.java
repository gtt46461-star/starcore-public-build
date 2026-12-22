package com.ethk3.novaonepro.strategyv2;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
/** Bounded per-PID memo of actually decoded immutable original-input proofs, never of source validity. */
final class PinSnapshotProofR31 {
 private static final int DATABASES=8,ENTRIES=128;private static final long BYTES=512L<<10;
 private static final WeakHashMap<SQLiteDatabase,LinkedHashMap<String,Boolean>> CACHE=new WeakHashMap<>();
 private static MemoryBudgetR31.Lease lease;
 // Cold readers can churn through the bounded table between a rollback and
 // the next cooperative turn. Prefer evicting a reader over the one writer.
 private static java.lang.ref.WeakReference<SQLiteDatabase> writer=new java.lang.ref.WeakReference<>(null);
 static boolean protectWriter(SQLiteDatabase db,String run,String contract){
  String k=key(db,run,contract);
  synchronized(CACHE){
   var records=CACHE.get(db);
   if(k==null||records==null||!records.containsKey(k))return false;
   writer=new java.lang.ref.WeakReference<>(db);return true;
  }
 }
 private static final Runnable TRIM=()->{synchronized(CACHE){CACHE.clear();writer.clear();if(lease!=null){lease.close();lease=null;}}};
 private PinSnapshotProofR31(){}
 private static String key(SQLiteDatabase db,String run,String contract){long version=SchemaR27.liveSourceSchemaVersion(db);return version<0?null:run+'|'+contract+'|'+version;}
 static boolean known(SQLiteDatabase db,String run,String contract){String key=key(db,run,contract);synchronized(CACHE){LinkedHashMap<String,Boolean> proofs=CACHE.get(db);return key!=null&&proofs!=null&&proofs.containsKey(key);}}
 static void prepare(){MemoryBudgetR31 memory=MemoryBudgetR31.processBudget();memory.registerPressureReclaimerR31("PIN_SNAPSHOT_PROOF_METADATA",TRIM);synchronized(CACHE){if(lease!=null)return;}MemoryBudgetR31.Admission admission=memory.tryAcquire("pin-snapshot-verified-metadata",MemoryBudgetR31.Kind.RESEARCH,BYTES,()->Thread.currentThread().isInterrupted());if(!admission.acquired())return;synchronized(CACHE){if(lease==null)lease=admission.lease;else admission.lease.close();}}
 static void verified(SQLiteDatabase db,String run,String contract){
  verified(db,run,contract,SchemaR27.liveSourceSchemaVersion(db));
 }
 static void verified(SQLiteDatabase db,String run,String contract,long version){
  if(version<0)return;
  if(!db.inTransaction())prepare();
  String k=run+'|'+contract+'|'+version;
  synchronized(CACHE){
   if(lease==null)return;
   LinkedHashMap<String,Boolean> proofs=CACHE.get(db);
   if(proofs==null){
    if(CACHE.size()>=DATABASES){
     SQLiteDatabase keep=writer.get();
     for(Iterator<SQLiteDatabase> it=CACHE.keySet().iterator();it.hasNext();){
      if(it.next()!=keep){it.remove();break;}
     }
    }
    proofs=new LinkedHashMap<>(16,.75f,true);
    CACHE.put(db,proofs);
   }
   proofs.put(k,Boolean.TRUE);
   while(proofs.size()>ENTRIES){Iterator<String> old=proofs.keySet().iterator();old.next();old.remove();}
  }
 }
}
