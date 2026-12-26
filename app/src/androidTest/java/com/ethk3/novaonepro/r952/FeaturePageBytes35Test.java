package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.sha;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.TrainingPagesR24.*;

public final class FeaturePageBytes35Test {
    static final String PROOF=FeatureProofR24.TABLE;
    static void check(int change,int prior,int n)throws Exception{
        File f=fresh();
        String task;
        try{
            try(SQLiteDatabase db=open(f)){
                setupQueue(db,1);
                tx(db,()->TrainingPagesR24.install(db));
                AtomSpecCP4 spec=original();
                if(prior>0)FeatureProofR24AndroidTest.page(db,prior,spec,true);
                var l=FeatureProofR24AndroidTest.next(db);
                task=l.id;
                var protocol=readProtocol(db,l);
                var before=FeatureProofR24.read(db,l,protocol,Long.MAX_VALUE);
                List<FeatureRow> rows=new ArrayList<>();
                String chain=before.hash;
                for(int i=prior;i<prior+n;i++){
                    var r=feature(l,spec,i);rows.add(r);chain=sha(chain+"|"+r.hash);
                }
                String out=chain;
                int end=prior+n;
                var p=new Page(l,FEATURES,end,"FEATURES|"+end+"|"+out,out);
                tx(db,()->{
                    p.insert(db,l);
                    assertTrue(commitFeaturePage(db,l,protocol,before,rows,out));
                    p.applied(db);
                });
                // Inject damage only in a freshly created disposable database.
                tx(db,()->{
                    if(change>=1&&change<=4){
                        db.execSQL("DROP TRIGGER cp12_feature_no_update");
                        String col=change==1?"feature_payload=zeroblob(18)":change==2?"actual_number=10-actual_number%10":
                                change==3?"role='VALIDATION'":"source_receipt_hash=raw_row_hash";
                        db.execSQL("UPDATE "+ROWS+" SET "+col+" WHERE row_index="+(prior+1));
                    }
                    if(change==5||change==6){
                        db.execSQL("DROP TRIGGER r24_feature_const");
                        db.execSQL("UPDATE "+PROOF+" SET "+(change==5?"generation=generation+1":"digest=last_row")+" WHERE hi="+end);
                    }
                    if(change==7){
                        db.execSQL("DROP TRIGGER r24_feature_keep");
                        db.execSQL("DELETE FROM "+PROOF+" WHERE hi="+end);
                    }
                    if(change==8){
                        db.execSQL("DROP TRIGGER cp12_feature_active_delete");
                        db.execSQL("DELETE FROM "+ROWS+" WHERE row_index="+(end-2));
                    }
                    if(change==9){
                        db.execSQL("DROP TRIGGER r24_feature_const");
                        db.execSQL("UPDATE "+PROOF+" SET digest=last_row WHERE hi="+prior);
                    }
                });
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                var p=pending(db,task);
                assertEquals(Receipt.MATCH,p.business(db));
                assertEquals("change "+change,change==0?Receipt.MATCH:Receipt.OTHER,p.verified(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void first()throws Exception{check(0,0,1);}
    @Test public void full()throws Exception{check(0,3,64);}
    @Test public void payload()throws Exception{check(1,3,16);}
    @Test public void target()throws Exception{check(2,4,16);}
    @Test public void role()throws Exception{check(3,3,16);}
    @Test public void origin()throws Exception{check(4,3,16);}
    @Test public void priorGeneration()throws Exception{check(5,3,16);}
    @Test public void proof()throws Exception{check(6,3,16);}
    @Test public void missingProof()throws Exception{check(7,3,16);}
    @Test public void missingRow()throws Exception{check(8,3,16);}
    @Test public void disconnectedPage()throws Exception{check(9,3,16);}
}
