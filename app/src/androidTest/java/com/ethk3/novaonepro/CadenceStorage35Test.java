package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.File;
import java.io.FileInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Read through the original heartbeat and report APIs. Only the isolated
 * test preferences are touched, including when running on a populated phone. */
public class CadenceStorage35Test {
    private static final String NAME="v20_service_runtime_light", KEY="r31_fetch_cadence_json";
    static final class Sandbox extends ContextWrapper {
        final String prefix;
        final Context mirror;
        Sandbox(Context app,String prefix,Context mirror){super(app);this.prefix=prefix;this.mirror=mirror;}
        @Override public Context getApplicationContext(){return this;}
        @Override public SharedPreferences getSharedPreferences(String name,int mode){
            return getBaseContext().getSharedPreferences(prefix+name,mode);
        }
        @Override public Context createDeviceProtectedStorageContext(){return mirror;}
        SharedPreferences prefs(){return getSharedPreferences(NAME,0);}
        File xml(){return new File(getApplicationInfo().dataDir,"shared_prefs/"+prefix+NAME+".xml");}
        byte[] assignment()throws Exception{
            try(var stream=new FileInputStream(xml())){
                var parser=android.util.Xml.newPullParser();
                parser.setInput(stream,"UTF-8");
                return EnabledWindowCaptureProviderR335.projection(parser);
            }
        }
        long flushBytes(){
            assertTrue(prefs().edit().putLong("test_fence",System.nanoTime()).commit());
            return xml().length();
        }
    }
    private static Sandbox start(String tag){
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Sandbox second=new Sandbox(app,"test_r35_mirror_"+tag+"_",null);
        Sandbox primary=new Sandbox(app,"test_r35_credential_"+tag+"_",second);
        for(Sandbox s:new Sandbox[]{primary,second})
            assertTrue(s.prefs().edit().putString(KEY,"{\"previous\":true}").putLong("prior_marker",27L).commit());
        return primary;
    }
    private static Map<String,Object> full(){
        var c=new AutoFetchService.PollCadenceR31();
        c.beginSession(1000L);
        for(int i=1;i<=150;i++){
            long wake=1000L*i;
            c.wake(wake);
            var row=new LinkedHashMap<String,Object>();
            row.put("wakeSequence",i);row.put("scheduledMono",wake);
            row.put("wakeMono",wake+1);row.put("transportReturnMono",wake+100);
            row.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            row.put("generation",7);row.put("source","LATEST");
            row.put("writeOutcome","DURABLE_REPLAY");
            row.put("detail","原始记录 & <读取> #"+i+" \ud83d\udce6");
            c.retainRound(row,"20261228"+(1000+i),"DRAW_INGEST_RETURNED",wake+159);
            c.finishRoundR342("20261228"+(1000+i),"DRAW_INGEST_RETURNED",90,4,3,21,31);
        }
        return c.snapshot();
    }
    @Test public void realStageWindowsSurvivePublicationAndHeartbeatReopen() throws Exception {
        for(int depth:new int[]{13,24,64}){
            Sandbox ce=start("calendar_"+depth);
            var store=new ServiceHeartbeatStore(ce);
            Map<String,Object> calendar;
            try(var f=new ShadowPipeline35Test.Fixture(depth)){
                f.insert();
                calendar=f.run(3999);
                assertEquals(calendar.toString(),depth,calendar.get("shadowDepth"));
            }
            var packet=new LinkedHashMap<>(full());
            packet.put("calendarR35",calendar);
            store.markFetchCadenceR31(packet);
            ce.flushBytes();
            String expected=JsonR27.write(packet);
            for(Context target:new Context[]{ce,ce.mirror}){
                if(target!=ce && Build.VERSION.SDK_INT<24)continue;
                String read=new ServiceHeartbeatStore(target).fetchCadenceJsonR31();
                assertEquals(expected,read);
                var decoded=new org.json.JSONObject(read);
                var stage=decoded.getJSONObject("calendarR35");
                var supports=stage.getJSONObject("supports");
                assertEquals(17,supports.length());
                for(int n:new int[]{3,5,10,20,24,30,50,64,100,120,200,300,500,1000,2000,3400,5000})
                    assertEquals(Math.min(n,depth),supports.getInt(Integer.toString(n)));
                assertEquals(depth>=48,stage.getBoolean("alarmAvailable"));
                assertEquals(128,decoded.getJSONArray("recentRoundClocks").length());
                assertEquals(27L,target.getSharedPreferences(NAME,0).getLong("prior_marker",0));
            }
            // A broken producer must not overwrite the last durable heartbeat with ambiguous keys.
            packet.put("malformed",Map.of(24,1,"24",2));
            assertThrows(RuntimeException.class,()->store.markFetchCadenceR31(packet));
            assertEquals(expected,new ServiceHeartbeatStore(ce).fetchCadenceJsonR31());
            System.out.println("R35_CALENDAR_HEARTBEAT sdk="+Build.VERSION.SDK_INT+" depth="+depth+" supports=17");
        }
    }
    @Test public void heartbeatWritesMustNotReinflateTheFullWindow(){
        Sandbox ce=start("full");
        var store=new ServiceHeartbeatStore(ce);
        assertEquals("{\"previous\":true}",store.fetchCadenceJsonR31());
        var window=full();String expected=JsonR27.write(window);
        assertTrue(expected.length()>40000);
        assertTrue(ce.prefs().edit().putString(KEY,expected).commit());
        store.writeHeartbeat("test-pre");
        long before=ce.flushBytes();
        store.markFetchCadenceR31(window);
        for(int i=0;i<5;i++)store.writeHeartbeat("test-"+i);
        long after=ce.flushBytes();
        for(Context target:new Context[]{ce,ce.mirror}){
            if(target!=ce && Build.VERSION.SDK_INT<24)continue;
            assertEquals(expected,new ServiceHeartbeatStore(target).fetchCadenceJsonR31());
            assertEquals(27L,target.getSharedPreferences(NAME,0).getLong("prior_marker",0));
        }
        System.out.println("R35_HEARTBEAT_FILE sdk="+Build.VERSION.SDK_INT+" raw="+before+" actual="+after+" chars="+expected.length());
        assertTrue("real preferences XML missing",after>0);
        assertTrue("unchanged schedule data rewrites the entire clock array",after*3<before);
    }
    @Test public void legacySmallAndReplacementPayloadsReadExactly(){
        Sandbox ce=start("small");
        ServiceHeartbeatStore store=new ServiceHeartbeatStore(ce);
        assertEquals("{\"previous\":true}",store.fetchCadenceJsonR31());
        store.markFetchCadenceR31(full());
        var data=Map.<String,Object>of("wakes",1L,"phase","SCHEDULER_DELAY");
        store.markFetchCadenceR31(data);
        ce.flushBytes();
        assertEquals(JsonR27.write(data),ce.prefs().getString(KEY,null));
        assertEquals(JsonR27.write(data),new ServiceHeartbeatStore(ce).fetchCadenceJsonR31());
    }
    @Test public void corruptedEnvelopeCannotYieldAHealthyOrPartialReport(){
        Sandbox ce=start("corrupt");
        var store=new ServiceHeartbeatStore(ce);
        var window=full();
        store.markFetchCadenceR31(window);
        String encoded=ce.prefs().getString(KEY,"");
        assertTrue(encoded.startsWith("{\"zlibR35\":\""));
        int separator=encoded.indexOf(':',13);
        String prefix=encoded.substring(0,separator+1);
        for(String value:new String[]{encoded.substring(0,encoded.length()-6)+"\"}",
                prefix+"!"+encoded.substring(separator+2),encoded.substring(0,12)+"2147483647:"+encoded.substring(separator+1),
                prefix+"AAAA"+encoded.substring(separator+1),encoded+"trailing"}){
            assertTrue(ce.prefs().edit().putString(KEY,value).commit());
            assertEquals("{\"status\":\"CORRUPT_CADENCE_R35\"}",new ServiceHeartbeatStore(ce).fetchCadenceJsonR31());
            assertEquals(value,ce.prefs().getString(KEY,null));
        }
        store.markFetchCadenceR31(window);
        assertEquals(JsonR27.write(window),new ServiceHeartbeatStore(ce).fetchCadenceJsonR31());
    }
    @Test public void assignmentProjectionSurvivesUnrelatedHeartbeatPacking()throws Exception{
        Sandbox ce=start("assignment");
        String process="123456789abcdef0123456789abcdef0";
        String source="123456789abcdef0123456789abcdef012345678";
        String journal=EnabledWindowJournalR335.append("",true,10000,500,process,source);
        journal=EnabledWindowJournalR335.append(journal,false,10100,600,process,source);
        assertTrue(ce.prefs().edit().putString(EnabledWindowJournalR335.PREF_KEY,journal)
                .putString(EnabledWindowJournalR335.STATUS_KEY,"RECORDED")
                .putBoolean("user_enabled",false).commit());
        byte[] expected=ce.assignment();
        assertTrue(expected.length>200);
        var store=new ServiceHeartbeatStore(ce);
        store.markFetchCadenceR31(full());
        store.writeHeartbeat("assignment");
        ce.flushBytes();
        assertArrayEquals(expected,ce.assignment());
        assertFalse(ce.prefs().getBoolean("user_enabled",true));
    }
    @Test public void lowCompressionAndOversizeValuesKeepLegacyBytes(){
        Sandbox ce=start("fallback");
        var store=new ServiceHeartbeatStore(ce);
        char[] random=new char[11000];
        var rng=new java.util.Random(985);
        for(int i=0;i<random.length;i++)random[i]=(char)(48+rng.nextInt(74));
        char[] large=new char[1024*1024];
        java.util.Arrays.fill(large,'Q');
        for(char[] value:new char[][]{random,large}){
            var record=Map.<String,Object>of("source",new String(value));
            store.markFetchCadenceR31(record);
            assertEquals(JsonR27.write(record),ce.prefs().getString(KEY,null));
            assertEquals(JsonR27.write(record),new ServiceHeartbeatStore(ce).fetchCadenceJsonR31());
        }
        // Leave a small test record in both test contexts.
        store.markFetchCadenceR31(Map.of("wakes",1L));
        ce.flushBytes();
    }
}
