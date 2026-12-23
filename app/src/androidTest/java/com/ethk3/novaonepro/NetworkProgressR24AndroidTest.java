package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.AtomNetSessionR30;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NetworkProgressR24AndroidTest {
    static String repeat(char ch){return new String(new char[64]).replace((char)0,ch);}
    static final String ISSUE="202612230586";
    static SQLiteDatabase open(){
        var db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE r31_atomnet_publication(publication_id,owner,dataset_hash,status,model_hash,through_ordinal,model_available_at,published_at)");
        db.execSQL("CREATE TABLE r30_model_artifact(model_hash PRIMARY KEY,trained_through_ordinal,available_at,feature_abi,weights BLOB)");
        db.execSQL("CREATE TABLE r30_atomnet_forecast(target_issue,position,model_hash,frozen_at,deadline_at,trained_through_ordinal,PRIMARY KEY(target_issue,position))");
        db.execSQL("CREATE TABLE r29_opportunity_member_r24(policy_hash,target_ordinal INTEGER,target_issue)");
        db.execSQL("CREATE TABLE r27_live_frozen(policy_hash,target_ordinal INTEGER,target_issue,status,frozen_at,deadline_at)");
        db.execSQL("CREATE TABLE r30_model_call(policy_hash,target_ordinal INTEGER,status,position,required_count,frozen_at,model_hash,probability_hash)");
        return db;
    }
    @Test public void oneBatchNeverBorrowsAnOlderPublicationOrUnverifiedModel(){
        try(var db=open()){
            long t=TargetIssueResolver.sequenceOrdinalSU1(ISSUE);
            String model=repeat('a');
            var v=new ResearchProgressR24.Snapshot();v.issue=ISSUE;
            db.execSQL("INSERT INTO r31_atomnet_publication VALUES(1,?,'old','PUBLISHED',?,?,150,153)",
                    new Object[]{AtomNetSessionR30.OWNER,model,t-5});
            db.execSQL("INSERT INTO r30_model_artifact VALUES(?, ?,150,?,X'01')",new Object[]{model,t-5,AtomNetSessionR30.ABI});
            NetworkProgressR24.describe(db,v,"new","TRAIN",null);
            assertTrue(v.top(),v.top().contains("待训练与复核完成"));assertFalse(v.top().contains("已有完整"));
            db.execSQL("UPDATE r31_atomnet_publication SET dataset_hash='new'");
            v=new ResearchProgressR24.Snapshot();v.issue=ISSUE;
            NetworkProgressR24.describe(db,v,"new","ONLINE",null);
            assertTrue(v.top(),v.top().contains("已有完整模型发布记录"));
            assertTrue(v.modelDetail.contains("无十位预测记录"));
            db.execSQL("UPDATE r30_model_artifact SET available_at=160");
            v=new ResearchProgressR24.Snapshot();v.issue=ISSUE;
            NetworkProgressR24.describe(db,v,"new","ONLINE",null);
            assertTrue(v.top().contains("待核对"));assertFalse(v.modelDetail.contains(model));
        }
    }
    @Test public void countOnlyCompleteMatchedCallsTiedToSameFrozenOriginal(){
        try(var db=open()){
            long target=TargetIssueResolver.sequenceOrdinalSU1(ISSUE);
            String model=repeat('a');
            db.execSQL("INSERT INTO r29_opportunity_member_r24 VALUES('p',?,?)",new Object[]{target,ISSUE});
            db.execSQL("INSERT INTO r27_live_frozen VALUES('p',?,?,'FROZEN',200,250)",new Object[]{target,ISSUE});
            for(int i=1;i<=10;i++){
                db.execSQL("INSERT INTO r30_atomnet_forecast VALUES(?,?,?,189,250,?)",new Object[]{ISSUE,i,model,target-1});
                db.execSQL("INSERT INTO r30_model_call VALUES('p',?,'MATCHED',?,10,200,?,?)",new Object[]{target,i,model,repeat('b')});
                if(i==9){
                    String s=NetworkProgressR24.issue(db,ISSUE,target,"开奖",null);
                    assertTrue(s,s.contains("不完整")&&s.contains("调用 0 条"));
                }
            }
            String s=NetworkProgressR24.issue(db,ISSUE,target,"开奖",null);
            assertTrue(s,s.contains("已存十位")&&s.contains("调用 1 条"));
            db.execSQL("UPDATE r30_model_call SET model_hash=? WHERE position=8",new Object[]{repeat('c')});
            assertTrue(NetworkProgressR24.issue(db,ISSUE,target,"开奖",null).contains("调用 0 条"));
            db.execSQL("UPDATE r30_model_call SET model_hash=?",new Object[]{model});
            db.execSQL("UPDATE r30_atomnet_forecast SET frozen_at=deadline_at WHERE position=1");
            db.execSQL("UPDATE r27_live_frozen SET frozen_at=210");
            s=NetworkProgressR24.issue(db,ISSUE,target,"开奖",null);
            assertTrue(s,s.contains("不完整")&&s.contains("调用 0 条"));
            db.execSQL("DELETE FROM r27_live_frozen");
            assertTrue(NetworkProgressR24.issue(db,ISSUE,target,"开奖",null).contains("调用 0 条"));
        }
    }
}
