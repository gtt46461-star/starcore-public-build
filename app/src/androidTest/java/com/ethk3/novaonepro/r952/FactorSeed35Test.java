package com.ethk3.novaonepro.r952;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public final class FactorSeed35Test {
    @Test public void commonRandomStreamDoesNotRestoreTheRemovedFeature()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            FactorStudyR24AndroidTest.catalog(db);
            FactorStudyR24.Arm a=new FactorStudyR24.Arm(db,0,0,issue(568));
            FactorStudyR24.Arm b=new FactorStudyR24.Arm(db,0,1,issue(568));
            db.beginTransaction();
            try{
                a.insert(db,10);b.insert(db,10);
                FactorFrontierR24.freeze(db,a,b,10);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertEquals(4,a.graph.ast.graphSpec.manifest.inputDimension);
            assertEquals(6,b.graph.ast.graphSpec.manifest.inputDimension);
            SeedPlan prior=new SeedPlan(a.graph.ast,issue(148),issue(447),300);
            assertEquals(2689027908872951L,prior.seed);
            assertEquals(6430843490409634737L,new SeedPlan(b.graph.ast,issue(148),issue(447),300).seed);
            verifySeedPlan(protocol(prior,a),a.graph.ast,300,prior.seed,false);
            FactorSeedR35 left=FactorSeedR35.original(db,a.candidate,a.action,a.graph.ast);
            FactorSeedR35 right=FactorSeedR35.original(db,b.candidate,b.action,b.graph.ast);
            assertNotNull(left);assertNotNull(right);
            left.check(right);
            SeedPlan x=new SeedPlan(a.graph.ast,issue(148),issue(447),300,left);
            SeedPlan y=new SeedPlan(b.graph.ast,issue(148),issue(447),300,right);
            System.out.println("SYNTHETIC_FACTOR_SEEDS control="+x.seed+" treatment="+y.seed);
            assertEquals(x.seed,y.seed);
            assertNotEquals(prior.seed,x.seed);
            Map<String,Object> first=protocol(x,a),second=protocol(y,b);
            assertEquals(first.get("seedPlanHash"),second.get("seedPlanHash"));
            assertNotEquals(first.get("initialWeightsHash"),second.get("initialWeightsHash"));
            verifySeedPlan(first,a.graph.ast,300,x.seed,false);
            verifySeedPlan(second,b.graph.ast,300,y.seed,false);
            assertThrows(IllegalArgumentException.class,()->verifySeedPlan(first,a.graph.ast,300,x.seed,true));
            assertThrows(IllegalArgumentException.class,()->FactorSeedR35.original(db,a.candidate,b.action,a.graph.ast));
            assertThrows(IllegalArgumentException.class,()->FactorSeedR35.original(db,a.candidate,a.action,b.graph.ast));
            first.put("initialWeightsHash",second.get("initialWeightsHash"));
            assertThrows(IllegalArgumentException.class,()->verifySeedPlan(first,a.graph.ast,300,x.seed,false));
            second.put("pairedFactorGraphsR35",b.graph.ast.structuralHash+":"+a.graph.ast.structuralHash);
            assertThrows(IllegalArgumentException.class,()->verifySeedPlan(second,b.graph.ast,300,y.seed,false));
            Map<String,Object> stale=protocol(prior,a);
            stale.put("pairedFactorGraphsR35",left.graphs);
            assertThrows(IllegalArgumentException.class,()->verifySeedPlan(stale,a.graph.ast,300,prior.seed,false));
        }
    }

    private static Map<String,Object> protocol(SeedPlan plan,FactorStudyR24.Arm a){
        Map<String,Object> p=new TreeMap<>();
        plan.bind(p);p.put("seed",plan.seed);p.put("revision",DEV_V2);
        p.put("trainN",300L);p.put("trainFirst",issue(148));p.put("trainLast",issue(447));
        p.put("astHash",a.graph.ast.structuralHash);
        p.put("manifestHash",a.graph.ast.graphSpec.manifest.hash);
        return new TreeMap<>(StrictCanonicalJson.readObject(StrictCanonicalJson.write(p)));
    }
    @Test public void keepTwoSeatsAndCheckLastAllowedPair()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE "+FactorStudyR24.TABLE+"(state)");
            for(int i=0;i<5;i++){
                assertEquals(i<=2,FactorStudyR24.room(db,199));
                assertFalse(FactorStudyR24.room(db,200));
                db.execSQL("INSERT INTO "+FactorStudyR24.TABLE+" VALUES('PENDING')");
            }
            db.execSQL("UPDATE "+FactorStudyR24.TABLE+" SET state='REJECTED' WHERE rowid<=3");
            assertTrue(FactorStudyR24.room(db,0));
        }
    }

    @Test public void upgradedRosterGetsOrdinaryOpportunityWithoutDisplacingOpening()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            FactorStudyR24AndroidTest.catalog(db);
            db.execSQL("CREATE TABLE r952_candidate(id TEXT PRIMARY KEY)");
            assertFalse(FactorStudyR24.scheduled(db,10,true));
            for(int i=0;i<6;i++)db.execSQL("INSERT INTO r952_candidate VALUES(?)",new Object[]{"prior-"+i});
            for(int pulse=1;pulse<10;pulse++)assertFalse(FactorStudyR24.scheduled(db,pulse,true));
            assertFalse(FactorStudyR24.scheduled(db,10,false));
            assertTrue(FactorStudyR24.scheduled(db,10,true));
            FactorStudyR24.Arm a=new FactorStudyR24.Arm(db,0,0,issue(568));
            a.insert(db,5);
            assertTrue(FactorStudyR24.scheduled(db,18,true));
            assertFalse(FactorStudyR24.scheduled(db,19,true));
            FactorStudyR24.next(db,10).update(db,"REJECTED","NO_ORIGINAL",0,null,null);
            assertFalse(FactorStudyR24.scheduled(db,26,true));
            assertTrue(FactorStudyR24.scheduled(db,34,true));
        }
    }
}
