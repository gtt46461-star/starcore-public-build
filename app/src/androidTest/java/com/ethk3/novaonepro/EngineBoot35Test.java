package com.ethk3.novaonepro;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Startup telemetry must never publish an engine set from two different boots. */
public final class EngineBoot35Test {
    private static final String SUMMARY="v20_engine_boot_summary", AT="v20_engine_boot_at";
    private static final String[] ORIGINAL={"predraw","full_scan","causal_factor","position_cause","teacher_number",
            "counterfactual","third_guard","rule_health","shadow_health","false_freeze","seed_expand","dynamic_chain",
            "diagnosis_fix_plan","module_effect_score","shadow_promotion","dynamic_freeze_matrix","adaptive_judge"};
    private static void sql(DbStore store,String statement){
        store.coordinatorR36().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),db->{db.execSQL(statement);return 0;});
    }
    private static Map<String,String> prior(){
        var values=new LinkedHashMap<String,String>();
        for(String key:ORIGINAL)values.put("v20_engine_"+key,"old");
        values.put("v20_teacher_matrix_effective","old");
        values.put(SUMMARY,"previous");
        values.put(AT,"123");
        return values;
    }
    private static Map<String,String> read(String path,Set<Long> stamps){
        var out=new TreeMap<String,String>();
        try(var reader=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY);
            var c=reader.rawQuery("SELECT state_key,state_value,updated_at FROM app_state WHERE "
                    +"state_key GLOB 'v20_engine_*' OR state_key='v20_teacher_matrix_effective'",null)){
            while(c.moveToNext()){
                assertNull(out.put(c.getString(0),c.getString(1)));
                stamps.add(c.getLong(2));
            }
        }
        return out;
    }
    @Test public void onlyAnEntireBootCanReplaceTheOriginalEngineReadback()throws Exception{
        var work=new FutureTask<Void>(()->{
            var service=new AutoFetchService();
            var store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("use the isolated instrumentation database",store.getLatestDraw());
                var field=AutoFetchService.class.getDeclaredField("store");
                field.setAccessible(true);
                field.set(service,store);
                var boot=AutoFetchService.class.getDeclaredMethod("writeEngineBootState");
                boot.setAccessible(true);
                String path=store.readable().getPath();
                var before=prior();
                store.setStates(before);
                assertEquals(before,read(path,new HashSet<>()));
                for(String key:new String[]{"v20_engine_false_freeze",AT}){
                    sql(store,"CREATE TRIGGER r35_boot_denied BEFORE INSERT ON app_state WHEN NEW.state_key='"
                            +key+"' BEGIN SELECT RAISE(IGNORE); END");
                    try{
                        boot.invoke(service);
                        assertEquals("partial boot escaped after dropped "+key,before,read(path,new HashSet<>()));
                        assertEquals("previous",store.getState(SUMMARY,""));
                    }finally{sql(store,"DROP TRIGGER r35_boot_denied");}
                }
                long start=System.currentTimeMillis();
                boot.invoke(service);
                var stamps=new HashSet<Long>();
                var actual=read(path,stamps);
                assertEquals(before.keySet(),actual.keySet());
                assertEquals(1,stamps.size());
                for(String key:before.keySet())if(!key.equals(SUMMARY)&&!key.equals(AT))assertEquals(key,"0",actual.get(key));
                String summary="V20引擎加载：PreDraw=0 FullScan=0 Cause=0 PosCause=0 TeacherNum=0 DynamicChain=0 TeacherEffective=0 Bridge=1";
                assertEquals(summary,actual.get(SUMMARY));
                assertEquals(summary,store.getState(SUMMARY,""));
                assertTrue(Long.parseLong(actual.get(AT))>=start);
                System.out.println("SYNTHETIC_ENGINE_BOOT keys="+actual.size()+" timestamps="+stamps.size()+" rejected=2");
            }finally{store.close();}
            return null;
        });
        new Thread(work,"r35-boot-batch-owner").start();
        work.get(300,TimeUnit.SECONDS);
    }
}
