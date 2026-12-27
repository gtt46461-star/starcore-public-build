package com.ethk3.novaonepro.r952;
import java.util.*;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
/** Five continuous Atom regime scores -> separate categorical argmax5 namespace. Never resource-regime4. */
public final class AtomRegimePolicyCP12 {
 private AtomRegimePolicyCP12(){}
 public static final String POLICY="CP12_ATOM_REGIME_ARGMAX5_V1", POLICY_HASH=MatrixProjectionCP12.hash(POLICY);
 public static final String[] LABELS={"LOW_ENTROPY","HIGH_ENTROPY","TRENDING","MEAN_REVERTING","DRIFTING"};
 public static final class Receipt {
  public final String target,historyHash,scoreHash;public final int position,regime;public final long capturedAt;private final double[] scores;
  private Receipt(String target,int position,String historyHash,double[] scores,long at){this.target=target;this.position=position;this.historyHash=historyHash;this.scores=scores.clone();capturedAt=at;int best=0;for(int i=1;i<5;i++)if(scores[i]>scores[best])best=i;regime=best;StringBuilder b=new StringBuilder(POLICY).append('|').append(target).append('|').append(position).append('|').append(historyHash);for(double p:scores)b.append('|').append(Double.toHexString(p));scoreHash=MatrixProjectionCP12.hash(b.toString());}
  public double[] scores(){return scores.clone();}
 }
 public static Receipt prepareIfAvailableCP12(DbStore store,PITSnapshotContractR952 pit,int position,long capturedAt){
  if(pit.history.size()>=100)return prepare(pit.graphHistoryR35(100),position,capturedAt);
  int n=0;try(Cursor c=store.readable().rawQuery("SELECT COUNT(*) FROM (SELECT issue FROM "+DbHelper.TABLE_DRAWS+" WHERE dirty=0 AND issue<? ORDER BY issue DESC LIMIT 100)",new String[]{pit.targetIssue})){if(c.moveToFirst())n=c.getInt(0);}if(n<100)return null;
  return prepare(PITSnapshotContractR952.capture(store,pit.targetIssue,100),position,capturedAt);
 }
 public static Receipt prepare(PITSnapshotContractR952 pit,int position,long capturedAt){
  if(pit==null||pit.history.size()<100||capturedAt<=0||position<1||position>10)throw new IllegalArgumentException("REGIME5_HISTORY100_REQUIRED");pit.requireConsecutive();
  StringBuilder proof=new StringBuilder("CP12_REGIME_CATALOG_W50_HISTORY100");double[] score;
  try(AtomWindowCP4 ring=new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){for(int i=99;i>=0;i--){Models.Draw d=pit.history.get(i);int digit=d.getNumberAtPosition(position)-1;long ordinal=MatrixSourceRouterCP12.issueOrdinal(d.issue);ring.append(ordinal,digit);proof.append('|').append(d.issue).append(':').append(digit);}
   score=AtomEvaluatorCP4.regimeScoresR24(ring,50);
  }
  return new Receipt(pit.targetIssue,position,MatrixProjectionCP12.hash(proof.toString()),score,capturedAt);
 }
 /** A regime can advance a different partition only after its actual, immutable predraw
  * proof has been reopened against the same ordered hundred source digits. */
 static Receipt readConfirmedR24(SQLiteDatabase db,Models.Draw draw,int position){
  if(position<1||position>10)throw new IllegalArgumentException("REGIME5_POSITION");
  try(Cursor r=db.rawQuery("SELECT policy_hash,history_hash,score_hash,regime_id,scores,captured_at "
          +"FROM research_matrix_regime5_cp12 WHERE target_issue=? AND position=?",
          new String[]{draw.issue,Integer.toString(position)})){
   if(!r.moveToFirst())return null;
   long at=r.getLong(5);
   if(!POLICY_HASH.equals(r.getString(0))||at<=0||at>=draw.openTime)
    throw new IllegalStateException("REGIME5_SOURCE_PROOF");
   int[] digits=new int[100];String[] issues=new String[100];String prior=draw.issue;
   try(Cursor rows=db.rawQuery("SELECT issue,n"+position+",open_time,fetch_time FROM "+DbHelper.TABLE_DRAWS
           +" WHERE dirty=0 AND issue<? ORDER BY issue DESC LIMIT 100",new String[]{draw.issue})){
    for(int i=99;i>=0;i--){
     if(!rows.moveToNext()||!TargetIssueResolver.exact(rows.getString(0),prior).valid)return null;
     issues[i]=prior=rows.getString(0);digits[i]=rows.getInt(1)-1;
     if(digits[i]<0||digits[i]>9||rows.getLong(2)<=0||rows.getLong(2)>at||rows.getLong(3)>at)
      throw new IllegalStateException("REGIME5_HISTORY_NOT_VISIBLE");
    }
   }
   StringBuilder proof=new StringBuilder("CP12_REGIME_CATALOG_W50_HISTORY100");
   try(AtomWindowCP4 ring=new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){
    long base=MatrixSourceRouterCP12.issueOrdinal(draw.issue)-100;
    for(int i=0;i<100;i++){
     proof.append('|').append(issues[i]).append(':').append(digits[i]);
     ring.append(base+i,digits[i]);
    }
    Receipt expected=new Receipt(draw.issue,position,MatrixProjectionCP12.hash(proof.toString()),
            AtomEvaluatorCP4.regimeScoresR24(ring,50),at);
    java.nio.ByteBuffer bytes=java.nio.ByteBuffer.allocate(40);
    for(double p:expected.scores)bytes.putDouble(p);
    if(!expected.historyHash.equals(r.getString(1))||!expected.scoreHash.equals(r.getString(2))
            ||expected.regime!=r.getInt(3)||!Arrays.equals(bytes.array(),r.getBlob(4)))
     throw new IllegalStateException("REGIME5_PREFIX_OR_SCORE_DRIFT");
    return expected;
   }
  }
 }
 public static void commit(SQLiteDatabase db,Receipt receipt){
  if(!db.inTransaction())throw new IllegalStateException("REGIME5_TRANSACTION");
  try(Cursor drawn=db.rawQuery("SELECT 1 FROM "+DbHelper.TABLE_DRAWS+" WHERE issue=?",new String[]{receipt.target})){if(drawn.moveToFirst())throw new IllegalStateException("REGIME5_POSTDRAW_CREATION");}
  java.nio.ByteBuffer buffer=java.nio.ByteBuffer.allocate(40);for(double p:receipt.scores)buffer.putDouble(p);
  db.execSQL("INSERT OR IGNORE INTO research_matrix_regime5_cp12(target_issue,position,policy_hash,history_hash,score_hash,regime_id,scores,captured_at) VALUES(?,?,?,?,?,?,?,?)",new Object[]{receipt.target,receipt.position,POLICY_HASH,receipt.historyHash,receipt.scoreHash,receipt.regime,buffer.array(),receipt.capturedAt});
  try(Cursor c=db.rawQuery("SELECT policy_hash,history_hash,score_hash,regime_id FROM research_matrix_regime5_cp12 WHERE target_issue=? AND position=?",new String[]{receipt.target,Integer.toString(receipt.position)})){
   if(!c.moveToFirst()||!POLICY_HASH.equals(c.getString(0))||!receipt.historyHash.equals(c.getString(1))||!receipt.scoreHash.equals(c.getString(2))||receipt.regime!=c.getInt(3))throw new IllegalStateException("REGIME5_FROZEN_IDENTITY_DRIFT");
  }
 }
}
