package com.ethk3.novaonepro.strategyv2;
import java.sql.DriverManager;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
public final class PlaceholderReadback {
 public static void main(String[] args) throws Exception {
  Class.forName("org.sqlite.JDBC");
  reopen("empty","{}");
  reopen("truncated","{");
 }
 private static void reopen(String kind,String body) throws Exception {
  try(java.sql.Connection connection=DriverManager.getConnection("jdbc:sqlite::memory:")){
   SQLiteDatabase db=new SQLiteDatabase(connection);
   for(String ddl:ResearchSchemaR30R1.DDL) db.execSQL(ddl);
   for(String ddl:ResearchStoreR30R1.funnelDefinitionsR344())db.execSQL(ddl);
   String receiptSql="CREATE TABLE r31_commit_receipt(commit_key TEXT PRIMARY KEY,payload_hash TEXT NOT NULL,operation TEXT NOT NULL,task_id TEXT NOT NULL,owner_epoch TEXT NOT NULL,fence INTEGER NOT NULL,input_snapshot TEXT NOT NULL,chunk_seq INTEGER NOT NULL,operator_version TEXT NOT NULL,committed_at INTEGER NOT NULL)";
   db.execSQL(receiptSql);
   String src=BuildConfig.SOURCE_COMMIT_R26, key=StatsR27.sha256("fixture-key"),run=StatsR27.sha256("placeholder-without-original"), input=StatsR27.sha256("empty-input"), payload=StatsR27.sha256("fixture-body"), h=StatsR27.sha256(body);
   Object[] values={run,input,StatsR27.sha256("policy"),"SELECT",src,0L,0L,0L,h,"COMMITTED",body,1L};
   String sql="INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)";
   ResearchStoreR30R1.PreparedObject prepared=ResearchStoreR30R1.PreparedObject.from(sql,values);
   db.execSQL(sql,values);
   db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{key,payload,"fixture","r27-replay-dataset","fixture",1,input,0,"test",1});
   db.execSQL("INSERT INTO r344_research_task_window VALUES(?,?,?,1,1,1,1,0,0,0,1)",new Object[]{src,"fixture","r27-replay-dataset"});
   if(prepared!=null)db.execSQL("INSERT INTO r344_research_object VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{src,"fixture",prepared.kind,prepared.id,"r27-replay-dataset",1,input,key,payload,prepared.hash,prepared.contract,1});
   System.out.println("source="+src+" prepared="+(prepared!=null)+" case="+kind+" data="+ResearchStoreR30R1.ownedWorkR344(db,"fixture"));
  }
 }
}
