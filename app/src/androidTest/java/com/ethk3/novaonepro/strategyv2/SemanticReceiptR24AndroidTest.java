package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import static org.junit.Assert.*;

/** Controlled proof codec, not evidence of a live certificate. */
public final class SemanticReceiptR24AndroidTest {
    @Test public void cannotSelectAnUnrunBuildOrSwapThePublishedReplay(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_semantic_fingerprint(policy_hash TEXT,build TEXT,fingerprint TEXT,"+
                    "operator_abi TEXT,rows_blob BLOB,computed_at INTEGER)");
            String id=StatsR27.sha256("fixture"),abi=StatsR27.sha256("ops"),proof=StatsR27.sha256("scores");
            String source=BuildConfig.SOURCE_COMMIT_R26;
            byte[] cells=new byte[6144];
            assertNull(SemanticReceiptR24.read(db,id,abi,5000));
            String sql="INSERT INTO r27_semantic_fingerprint VALUES(?,?,?,?,?,?)";
            db.execSQL(sql,new Object[]{id,"older-"+source,proof,abi,cells,30});
            assertNull(SemanticReceiptR24.read(db,id,abi,5000));
            db.execSQL(sql,new Object[]{id,source,proof,abi,cells,80});
            assertNull(SemanticReceiptR24.read(db,id,abi,79));
            assertNull(SemanticReceiptR24.read(db,id,proof,100));
            String tag=SemanticReceiptR24.read(db,id,abi,80);
            assertNotNull(tag);
            assertTrue(SemanticReceiptR24.matches(db,id,tag,81));
            assertFalse(SemanticReceiptR24.matches(db,id,null,81));
            for(String edit:new String[]{"fingerprint=operator_abi","computed_at=81","rows_blob=zeroblob(6143)",
                    "operator_abi=fingerprint","build='wrong'","policy_hash='older'"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r27_semantic_fingerprint SET "+edit+" WHERE build=?",new Object[]{source});
                    assertFalse(edit,SemanticReceiptR24.matches(db,id,tag,82));
                }finally{db.endTransaction();}
                assertTrue(SemanticReceiptR24.matches(db,id,tag,82));
            }
            cells[6143]=1;
            db.execSQL("UPDATE r27_semantic_fingerprint SET rows_blob=? WHERE build=?",new Object[]{cells,source});
            assertFalse(SemanticReceiptR24.matches(db,id,tag,82));
            db.execSQL(sql,new Object[]{id,source,proof,abi,cells,80});
            assertNull(SemanticReceiptR24.read(db,id,abi,82));
        }
    }
}
