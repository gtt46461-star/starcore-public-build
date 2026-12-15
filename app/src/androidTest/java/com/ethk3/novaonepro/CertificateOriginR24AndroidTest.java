package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.CertificateOriginR24.*;

@RunWith(AndroidJUnit4.class)
public final class CertificateOriginR24AndroidTest {
    @Test public void issuedCohortRetainsItsFullOriginalAfterRevocationAndReopen()throws Exception{
        File file=File.createTempFile("dc03-origin-",".db");
        long at=1712000001234L;
        String version;
        CertificateSU2.Authority a;
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                a=CohortFinalR24AndroidTest.directoryFixture(db,0,at);
                try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE,null)){
                    assertTrue(c.moveToFirst());version=c.getString(0);
                    assertEquals(a.candidate(),decode(c).get("candidate"));assertFalse(c.moveToNext());
                }
                db.execSQL("INSERT INTO r26_certificate_revocation VALUES(?,'ISOLATED_REVOCATION',?)",new Object[]{a.certificate,at+4});
                assertNull(CertificateSU2.read(db,a.genome,at+5));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                ensure(db);
                try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE version_id=?",new String[]{version})){
                    assertTrue(c.moveToFirst());
                    Map<String,Object> body=decode(c),row=OriginBodyR24.map(body.get("record"));
                    assertEquals(a.issued,OriginBodyR24.number(body,"issued"));
                    assertEquals(a.expires,OriginBodyR24.number(body,"expires"));
                    assertEquals(a.program,HashingSU1.text((String)row.get("canonical_text")));
                    assertEquals(a.a,OriginBodyR24.real(row,"calibration_a"),0);
                    assertEquals(a.b,OriginBodyR24.real(row,"calibration_b"),0);
                    byte[] corrupt=c.getBlob(9);corrupt[corrupt.length/2]^=1;
                    try{OriginBodyR24.read(version,c.getString(7),c.getInt(8),corrupt);fail();}
                    catch(IllegalArgumentException expected){}
                }
                rejects(db,"UPDATE "+TABLE+" SET model_hash=certificate_hash");
                rejects(db,"INSERT OR REPLACE INTO "+TABLE+" SELECT version_id,protocol,model_hash,issued_at,expires_at,candidate_id,model_hash,encoding,raw_bytes,original FROM "+TABLE);
                rejects(db,"INSERT OR REPLACE INTO "+TABLE+" SELECT model_hash,protocol,certificate_hash,issued_at,expires_at,candidate_id,model_hash,encoding,raw_bytes,original FROM "+TABLE);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    static void rejects(SQLiteDatabase db,String sql){
        try{db.execSQL(sql);fail(sql);}catch(RuntimeException expected){
            assertTrue(expected.toString(),expected.toString().contains("R24_CERTIFICATE_"));
        }
    }
    @Test public void wrongDeclaredLengthAndAlternateEncodingAreNeverDecoded(){
        Map<String,Object> content=new TreeMap<>();content.put("unicode","证书");content.put("clock",9999999999L);
        OriginBodyR24 data=new OriginBodyR24(content);
        assertEquals(content,OriginBodyR24.read(data.digest,OriginBodyR24.CODEC,data.length,data.bytes));
        for(int n:new int[]{-1,data.length-1,data.length+1,Integer.MAX_VALUE}){
            try{OriginBodyR24.read(data.digest,OriginBodyR24.CODEC,n,data.bytes);fail();}
            catch(IllegalArgumentException expected){}
        }
        try{OriginBodyR24.read(data.digest,"other",data.length,data.bytes);fail();}
        catch(IllegalArgumentException expected){}
    }

    @Test public void mutableLeagueRowCannotReplaceItsIssuedProgramOrEvidence()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            long at=1712000001234L;
            var a=CohortFinalR24AndroidTest.directoryFixture(db,0,at);
            assertNotNull(CertificateSU2.read(db,a.genome,at+2));
            for(String change:List.of("hits=hits-1","acts=acts-1","issued_at=issued_at+1",
                    "expires_at=expires_at-1","lower_bound=.99","window_start=window_start+1",
                    "coverage=.62","ece=.039","worst_block=.27","calibration_b=calibration_b+.01",
                    "alpha=alpha+.001","paired_upper=paired_upper+.001","look=look+1")){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE su2_certificate SET "+change);
                    assertNull(change,CertificateSU2.read(db,a.genome,at+2));
                }finally{db.endTransaction();}
                assertNotNull(CertificateSU2.read(db,a.genome,at+2));
            }
            db.execSQL("UPDATE r26_certificate_protocol SET evidence_digest=?",new Object[]{HashingSU1.text("changed")});
            assertNull(CertificateSU2.read(db,a.genome,at+2));
        }
    }}
