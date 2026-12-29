package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.IdentityBatch35AndroidTest.count;

public final class ModuleWriter35Test {
    private static final String TABLE=DbHelper.TABLE_V20_MODULE_REGISTRY,REGISTRY="R31_BUILD_MODULE_REGISTRY";
    private static final String SINGLE="R914_TELEMETRY_STATE",BATCH=SINGLE+"_BATCH";
    private static final String[] KEYS={"module_build_AppConfig","module_build_AutoFetchService","module_build_DbStore",
            "field_chain_patch_version","field_chain_auto_downgrade_version","autofetch_build_identity_status","autofetch_build_identity_stage"};
    private static final String[] NAMES={"AppConfig","AutoFetchService","DbStore"};
    static String invoke(AutoFetchService service,String stage)throws Exception{
        var method=AutoFetchService.class.getDeclaredMethod("refreshBuildIdentityAndModuleState",String.class);
        method.setAccessible(true);
        long single=count(SINGLE),batch=count(BATCH),registry=count(REGISTRY);
        String result=(String)method.invoke(service,stage);
        System.out.println("R35_MODULE_PROBE "+stage+" single="+(count(SINGLE)-single)+" batch="+(count(BATCH)-batch)
                +" registry="+(count(REGISTRY)-registry)+" status="+result);
        return result;
    }
    static Map<String,String> view(String path){
        var result=new TreeMap<String,String>();
        try(var db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY)){
            try(var rows=db.rawQuery("SELECT state_key,state_value,updated_at FROM app_state WHERE state_key IN(?,?,?,?,?,?,?)",KEYS)){
                while(rows.moveToNext())result.put(rows.getString(0),rows.getString(1)+"|"+rows.getLong(2));
            }
            try(var modules=db.rawQuery("SELECT module_name,version,cohort,detail,registered_at,status FROM "+TABLE+" WHERE module_name IN(?,?,?)",NAMES)){
                while(modules.moveToNext())result.put(modules.getString(0),modules.getString(1)+"|"+modules.getString(2)+"|"
                        +modules.getString(3)+"|"+modules.getLong(4)+"|"+modules.getString(5));
            }
        }
        assertEquals(result.toString(),10,result.size());
        return result;
    }
    static void verify(DbStore store)throws Exception{
        var service=new AutoFetchService();
        var attach=ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class);
        attach.setAccessible(true);attach.invoke(service,store.contextForR26());
        var field=AutoFetchService.class.getDeclaredField("store");
        field.setAccessible(true);field.set(service,store);
        SQLiteDatabase db=store.readable();
        String path=db.getPath();
        String first=invoke(service,"first");
        assertTrue(BuildIdentity.isHardBlock(first));
        var previous=view(path);
        assertEquals(first,store.getState("autofetch_build_identity_status",""));
        for(String s:NAMES)assertTrue(s,previous.get(s).contains("|first|"));
        for(String sql:new String[]{TABLE+" WHEN NEW.module_name='DbStore'","app_state WHEN NEW.state_key='field_chain_patch_version'"}){
            db.execSQL("CREATE TRIGGER module35_stop BEFORE INSERT ON "+sql+" BEGIN SELECT RAISE(IGNORE); END");
            try{
                String blocked=invoke(service,"must-not-replace");
                var after=view(path);
                long changed=previous.keySet().stream().filter(k->!previous.get(k).equals(after.get(k))).count();
                System.out.println("R35_MODULE_PARTIAL changed="+changed+" rows="+previous.size());
                assertEquals("partial module registry",0,changed);
                assertTrue(BuildIdentity.isHardBlock(blocked));
                assertFalse(store.getState("autofetch_build_identity_error","").isEmpty());
            }finally{db.execSQL("DROP TRIGGER module35_stop");}
        }
        // An INSERT row id alone cannot verify the committed content of either table.
        for(String trigger:new String[]{
                TABLE+" WHEN NEW.module_name='DbStore' BEGIN UPDATE "+TABLE+" SET detail='wrong' WHERE module_name='AutoFetchService'; END",
                "app_state WHEN NEW.state_key='module_build_DbStore' BEGIN UPDATE app_state SET state_value='wrong' WHERE state_key='autofetch_build_identity_stage'; END"}){
            db.execSQL("CREATE TRIGGER module35_change AFTER INSERT ON "+trigger);
            try{
                String blocked=invoke(service,"altered-after-insert");
                assertTrue(blocked,blocked.startsWith("BUILD_IDENTITY_ERROR:MODULE_REGISTRY:"));
                assertEquals(previous,view(path));
            }finally{db.execSQL("DROP TRIGGER module35_change");}
        }
        long single=count(SINGLE),registry=count(REGISTRY);
        String finalStatus=invoke(service,"third");
        assertTrue(BuildIdentity.isHardBlock(finalStatus));
        assertEquals("registry cannot leak individual state writes",single,count(SINGLE));
        assertEquals("one registry commit for BuildIdentity, one for the service",2,count(REGISTRY)-registry);
        var actual=view(path);
        for(String s:NAMES){
            assertTrue(s,actual.get(s).contains("|third|"));
            assertEquals(AppConfig.ACTIVE_QUALITY_BUILD_VERSION,store.getState("module_build_"+s,""));
        }
        assertEquals("third",store.getState("autofetch_build_identity_stage",""));
        assertEquals(finalStatus,store.getState("autofetch_build_identity_status",""));
        assertTrue("inspection may never authorize",BuildIdentity.isHardBlock(BuildIdentity.currentStatus(store)));
    }
    @Test public void failureInEitherProjectionMustPreserveThePreviousThreeModules()throws Exception{
        var work=new FutureTask<Void>(()->{
            DbStore store=DeferredFlow35AndroidTest.store("modules"+UUID.randomUUID().toString().replace("-","").substring(0,15));
            try{verify(store);}finally{store.close();}
            return null;
        });
        new Thread(work,"modules-isolated").start();
        work.get(90,TimeUnit.SECONDS);
    }
}
