package com.ethk3.novaonepro.r952;

import android.app.Application;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.robolectric.shadows.ShadowNetworkInfo;
import android.content.Intent;
import android.net.ConnectivityManager;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.*;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Run this single test in an isolated JVM. All HTTP is intercepted in memory.
 * Uses a fresh inspection sandbox and synthetic, incomplete history. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,packageName="com.starcore.research.r13.inspection",
        shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
             ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,
             AuthorityR24Host.HostJce.class,LiveWire35Host.NoConfig.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
public final class LiveWire35Host {
    @Implements(value=KeyProvider.class,isInAndroidSdk=false)
    public static class NoConfig {
        @Implementation public static boolean isKeyReady(){return enabled;}
        @Implementation public static String getApiKey(){return enabled ? "LOCAL-TEST-ONLY" : "";}
        @Implementation public static boolean usesReleaseDefault(){return false;}
    }
    private static volatile boolean enabled;
    private static final List<Long> times=new CopyOnWriteArrayList<>();
    private static final Set<String> issued=ConcurrentHashMap.newKeySet();
    private static final List<Long> contacts=new CopyOnWriteArrayList<>();
    private static final List<Long> dates=new CopyOnWriteArrayList<>();
    private static final AtomicInteger opened=new AtomicInteger();
    private static final AtomicInteger inFlight=new AtomicInteger();
    private static final AtomicInteger peak=new AtomicInteger();
    private static final class LocalHttp extends HttpURLConnection {
        boolean active;
        final boolean live;
        String response;
        LocalHttp(URL url){
            super(url);
            long now=System.nanoTime()/1000000;
            boolean date=url.getQuery()!=null && url.getQuery().contains("&date=");
            (date?dates:contacts).add(now);
            opened.incrementAndGet();
            if(opened.get()<=6)System.out.println("R35_CONNECTION "+Thread.currentThread().getName()+" "+Arrays.stream(Thread.currentThread().getStackTrace()).filter(z->z.getClassName().startsWith("com.ethk3.novaonepro")).map(z->z.getMethodName()+"/"+z.getLineNumber()).limit(19).collect(java.util.stream.Collectors.joining(" ")));
            live=Arrays.stream(Thread.currentThread().getStackTrace())
                    .anyMatch(t->t.getMethodName().equals("fetchLatestWithinDeadlineR342"));
            System.out.println("R35_CONTACT role="+(live?"POLL":date?"DATE":"HISTORY")+" mono="+now
                    +" wall="+System.currentTimeMillis()+" phase="+StageClock.elapsedInMinute(System.currentTimeMillis()));
        }
        public void connect(){}
        public boolean usingProxy(){return false;}
        public synchronized void disconnect(){
            if(active){inFlight.decrementAndGet();active=false;}
        }
        public int getResponseCode(){
            if(!live)return 503;
            if(!enabled)throw new AssertionError("not admitted");
            synchronized(this){active=true;peak.accumulateAndGet(inFlight.incrementAndGet(),Math::max);}
            times.add(System.nanoTime()/1000000);
            String issue=StageClock.targetAt(System.currentTimeMillis()-60000L);
            issued.add(issue);
            response=sample(issue);
            return 200;
        }
        public InputStream getInputStream(){
            return new ByteArrayInputStream(response.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        public InputStream getErrorStream(){return new ByteArrayInputStream(new byte[0]);}
    }
    private static int peakWindow(List<Long> times){
        var all=new ArrayList<>(times);
        Collections.sort(all);
        int peak=0,start=0;
        for(int i=0;i<all.size();i++){
            while(all.get(i)-all.get(start)>=60000)start++;
            peak=Math.max(peak,i-start+1);
        }
        return peak;
    }
    private static String sample(String issue){
        return "{\"info\":\"success\",\"gameCode\":\""+AppConfig.LOTTERY_CODE
                +"\",\"data\":[{\"betNo\":\""+issue+"\",\"openTime\":"+StageClock.due(issue)
                +",\"openNumber\":[1,2,3,4,5,6,7,8,9,10]}]}";
    }
    private static int sql(android.database.sqlite.SQLiteDatabase db,String request){
        try(var c=db.rawQuery(request,null)){
            assertTrue(c.moveToFirst());return c.getInt(0);
        }
    }
    private static void readBack(Application app) {
        try(var db=android.database.sqlite.SQLiteDatabase.openDatabase(
                app.getDatabasePath(AppConfig.DB_NAME).getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
            for(String sql:new String[]{
                    "SELECT phase,next_index,revision,owner_fence,audit_round FROM r34_schema_unit_run",
                    "SELECT status,count(*) FROM v57_analysis_request_r36 GROUP BY status",
                    "SELECT disposition,count(*) FROM r35_analysis_attempt GROUP BY disposition",
                    "SELECT target,status,disposition,charged,depth,reason FROM r35_analysis_attempt ORDER BY first_at LIMIT 20",
                    "SELECT request_role,status,http_code,count(*),count(t.request_id) FROM v57_fetch_ledger_r925 l LEFT JOIN r31_fetch_timing t USING(request_id) GROUP BY request_role,status,http_code",
                    "SELECT issue,accepted,count(*),count(parse_wall_ms),count(validated_wall_ms) FROM r31_fetch_timing GROUP BY issue,accepted",
                    "SELECT count(*) FROM r341_runtime_base_seal",
                    "SELECT count(*) FROM r34_schema_unit_receipt",
                    "SELECT status,count(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" GROUP BY status",
                    "SELECT count(*) FROM trades",
                    "SELECT count(*) FROM r27_chart_cache WHERE panel_id='asset'",
                    "SELECT count(*) FROM r27_task_error",
                    "SELECT count(*) FROM r31_task_lease"}){
                try(var c=db.rawQuery(sql,null)){
                    while(c.moveToNext()){
                        List<String> columns=new ArrayList<>();
                        for(int i=0;i<c.getColumnCount();i++)columns.add(c.getString(i));
                        System.out.println("R35_WIRE_DATA "+sql+" = "+columns);
                    }
                }catch(android.database.sqlite.SQLiteException absent){
                    System.out.println("R35_WIRE_QUERY_UNAVAILABLE "+sql);
                }
            }
            for(String t:new String[]{"draws","r26_feedback",DbHelper.TABLE_R36_SETTLEMENT_TASK,"v57_fetch_ledger_r925","r31_fetch_timing"}){
                int count=sql(db,"select count(*) from "+t);
                System.out.println("R35_WIRE_SQL "+t+" rows="+count);
                if(t.startsWith("v57_")||t.startsWith("r31_"))assertTrue(count>0);
                else assertEquals(t,issued.size(),count);
            }
            try(var c=db.rawQuery("select issue,n1,n10 from draws order by issue",null)){
                while(c.moveToNext()){
                    assertTrue(issued.contains(c.getString(0)));assertEquals(1,c.getInt(1));assertEquals(10,c.getInt(2));
                }
            }
            try(var c=db.rawQuery("pragma integrity_check",null)){assertTrue(c.moveToFirst());assertEquals("ok",c.getString(0));}
            try(var c=db.rawQuery("pragma foreign_key_check",null)){assertFalse(c.moveToFirst());}
        }
    }
    private static void report(Application app) throws Exception {
        var p=new File(app.getNoBackupFilesDir(),"r341-startup/research.frames");
        if(!p.isFile())return;
        var totals=new LinkedHashMap<String,Integer>();
        var seen=new HashMap<String,Long>();
        var timing=new LinkedHashMap<String,Long>();
        try(var in=new DataInputStream(new BufferedInputStream(new FileInputStream(p)))){
            while(in.available()>8){
                int len=in.readInt();long sum=in.readInt()&0xffffffffL;
                if(len>in.available())break;
                assertTrue(len>0&&len<=252*1024);
                byte[] bytes=in.readNBytes(len);var crc=new java.util.zip.CRC32();crc.update(bytes);assertEquals(sum,crc.getValue());
                var v=new org.json.JSONObject(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));
                String slot=v.optString("stage")+"/"+v.optString("outcome");
                if(slot.equals("RETENTION_UNIT/WAIT_RESOURCE")){
                    String reason=v.optString("evidenceRef").split("[:|]")[0];
                    if(reason.matches("[A-Z0-9_]{1,80}"))slot+="/"+reason;
                }
                String id=v.optString("token");
                if("BEGIN".equals(v.optString("record")))seen.put(id,v.optLong("monoAt"));
                else if("END".equals(v.optString("record"))){
                    if (!slot.endsWith("/VERIFIED")){
                        String fields=slot+" op="+v.optString("operation")+" phase="+v.optString("failurePhase")+
                                " category="+v.optString("failureCategory")+" code="+v.optString("code")+
                                " stack="+v.optString("stackTop")+" evidence="+v.optString("evidenceRef");
                        System.out.println("R35_STARTUP_WAIT ms="+v.optLong("monoAt")+" "+fields.replaceAll("[^a-zA-Z0-9=_/ .:|+-]","_"));
                    }
                    totals.merge(slot,1,Integer::sum);
                    if(seen.containsKey(id))timing.merge(slot,v.optLong("monoAt")-seen.remove(id),Long::sum);
                }
            }
        }
        System.out.println("R35_WIRE_RESEARCH results="+totals+" open="+seen.size()+" durationMs="+timing);
    }
    private long lastLoggedWake;
    private void roundTimings(Map<?,?> snapshot){
        for(Object o:(List<?>)snapshot.get("recentRoundClocks")){
            Map<?,?> r=(Map<?,?>)o;
            long wake=value(r,"wakeSequence");
            if(wake<=lastLoggedWake)continue;
            lastLoggedWake=wake;
            long duration=value(r,"finishedMono")-value(r,"wakeMono");
            if(duration<800 && !"NEW_COMMIT".equals(r.get("writeOutcome")))continue;
            StringBuilder row=new StringBuilder("R35_POLL_LATENCY wake="+wake+" ms="+duration);
            for(String label:new String[]{"outcome","writeOutcome","target","scheduledMono","wakeMono",
                    "transportReturnMono","headStartedMono","headReturnedMono","validatedMono","originalReadMono",
                    "writeSubmittedMono","commitReturnMono","readbackMono","readbackWall","finishedMono"})
                if(r.containsKey(label))row.append(" ").append(label).append("=").append(r.get(label));
            System.out.println(row);
        }
    }
    private static void sampleStartup(){
        for(var frames:Thread.getAllStackTraces().values()){
            if(Arrays.stream(frames).noneMatch(f->f.getClassName().endsWith(".RuntimeCoordinatorR26")))continue;
            System.out.println("R35_WIRE_STARTUP "+Arrays.stream(frames).filter(f->f.getClassName().startsWith("com.ethk3.novaonepro.")&&!f.getClassName().contains("$$Lambda$")).limit(14).map(f->
                    f.getClassName().substring(f.getClassName().lastIndexOf('.')+1)+"."+f.getMethodName()+"/"+f.getLineNumber())
                    .collect(java.util.stream.Collectors.joining(" ")));
        }
    }
    private static void main(Runnable r){InstrumentationRegistry.getInstrumentation().runOnMainSync(r);}
    private static long attempts()throws Exception{
        var m=ApiClient.class.getDeclaredMethod("connectionAttemptsR24");m.setAccessible(true);
        return ((Number)m.invoke(null)).longValue();
    }
    private static long value(Map<?,?> map,String key){
        Object x=map.get(key);
        return x instanceof Number?((Number)x).longValue():0L;
    }
    private long advanced,lastUptime;
    private void tick()throws Exception{
        Thread.sleep(90);
        long now=System.nanoTime()/1000000;
        long uptime=android.os.SystemClock.uptimeMillis();
        long elapsed=now-advanced;
        if(uptime-lastUptime<elapsed)ShadowSystemClock.advanceBy(Duration.ofMillis(elapsed-(uptime-lastUptime)));
        lastUptime=android.os.SystemClock.uptimeMillis();advanced=now;
    }
    @Test public void serviceStartsPollsAndStops()throws Exception{
        URL.setURLStreamHandlerFactory(protocol->{
            if(!protocol.equals("http")&&!protocol.equals("https"))return null;
            return new URLStreamHandler(){protected URLConnection openConnection(URL url){return new LocalHttp(url);}};
        });
        Application app=RuntimeEnvironment.getApplication();
        assertEquals("inspection",BuildConfig.BUILD_TYPE);
        assertEquals(BuildConfig.APPLICATION_ID,app.getPackageName());
        assertTrue(app.getPackageName().endsWith(".inspection"));
        assertFalse(app.getDatabasePath(AppConfig.DB_NAME).exists());
        assertFalse(KeyProvider.isKeyReady());
        var assets=app.getAssets();
        assertTrue((int)assets.getClass().getMethod("addAssetPath",String.class)
                .invoke(assets,System.getProperty("inspection"))>0);
        var root=app.getDataDir().getCanonicalFile();
        var fs=java.nio.file.Files.getFileStore(root.toPath());
        int unit=org.robolectric.shadows.ShadowStatFs.BLOCK_SIZE;
        org.robolectric.shadows.ShadowStatFs.registerStats(root,
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
        shadowOf(app.getSystemService(ConnectivityManager.class)).setActiveNetworkInfo(null);
        var cm=shadowOf(app.getSystemService(ConnectivityManager.class));
        var heartbeat=new ServiceHeartbeatStore(app);
        heartbeat.setUserEnabled(true);assertTrue(heartbeat.isUserEnabled());
        long network=attempts();
        int failures=AutoFetchService.FETCH_R30.consecutiveFailures();
        var controller=Robolectric.buildService(AutoFetchService.class);
        var service=controller.get();
        var returned=new AtomicInteger(-10);
        AutoFetchService.PollCadenceR31 cadence=ReflectionHelpers.getField(service,"fetchCadenceR31");
        advanced=System.nanoTime()/1000000;lastUptime=android.os.SystemClock.uptimeMillis();
        long start=advanced,until=start+Long.getLong("r35.seconds",88L)*1000,firstReady=0,firstWakes=0;
        try{
            main(()->{controller.create();returned.set(service.onStartCommand(new Intent(AppConfig.ACTION_SERVICE_START),0,1));});
            long offlineAt=0,onlineAt=0;
            long printAt=0,firstUp=lastUptime,firstMono=android.os.SystemClock.elapsedRealtime();
            while(advanced<until){
                tick();
                if(advanced<printAt)continue;
                var m=cadence.snapshot();
                roundTimings(m);
                var v=heartbeat.v57RuntimeTruth();
                if((advanced-start)/2000%5==0)sampleStartup();
                var outcomes=(Map<?,?>)m.get("roundOutcomes");
                System.out.println("R35_SERVICE ms="+(advanced-start)+" up="+(lastUptime-firstUp)+
                        " mono="+(android.os.SystemClock.elapsedRealtime()-firstMono)+
                        " early="+m.get("earlyExplicitWakes")+" slots="+m.get("targetSlots")+" rc="+returned+" init="+heartbeat.getInitStatus()+
                        " ready="+heartbeat.getServiceReadyAt()+" hb="+heartbeat.getHeartbeatAt()+" service="+v.service+
                        " process="+v.process+" foreground="+v.foreground+" status="+v.overall+" stale="+v.reason+
                        " wakes="+m.get("wakes")+" outcomes="+outcomes+" err="+heartbeat.getInitLastError());
                if(firstReady==0&&"READY".equals(heartbeat.getInitStatus())&&heartbeat.getServiceReadyAt()>0){
                    firstReady=advanced;firstWakes=value(m,"wakes");
                }
                if(firstReady!=0&&advanced-firstReady>=8200&&!enabled){
                    assertEquals("KEY_NOT_READY",v.reason);assertFalse(v.healthy());
                    assertEquals(network,attempts());enabled=true;offlineAt=advanced;
                }else if(enabled&&onlineAt==0&&advanced-offlineAt>=4100){
                    assertTrue(value(outcomes,"NETWORK_UNAVAILABLE")>=2);
                    assertEquals("FAILED",v.fetch);
                    assertEquals(network,attempts());
                    cm.setActiveNetworkInfo(ShadowNetworkInfo.newInstance(
                            android.net.NetworkInfo.DetailedState.CONNECTED, ConnectivityManager.TYPE_WIFI,0,true,true));
                    onlineAt=advanced;
                }else if(onlineAt>0&&advanced-onlineAt>=Long.getLong("wire.duration",23000L))break;
                printAt=advanced+2000;
            }
            assertEquals(android.app.Service.START_STICKY,returned.get());
            assertEquals("READY",heartbeat.getInitStatus());
            assertTrue(firstReady>0&&heartbeat.getHeartbeatAt()>0);
            assertTrue(app.getDatabasePath(AppConfig.DB_NAME).isFile());
            var snapshot=cadence.snapshot();
            roundTimings(snapshot);
            System.out.println("R35_WIRE_TIMING "+FetchLedgerR925.transportTimingSnapshotR31()+
                    " missed="+snapshot.get("missedByReason")+" summary="+snapshot.get("recentRoundPhases"));
            assertTrue(value(snapshot,"wakes")-firstWakes>=5);
            assertTrue(value((Map<?,?>)snapshot.get("roundOutcomes"),"KEY_NOT_READY")>=5);
            var truth=heartbeat.v57RuntimeTruth();
            List<Long> gaps=new ArrayList<>();
            for(int i=1;i<times.size();i++)gaps.add(times.get(i)-times.get(i-1));
            System.out.println("R35_WIRE_RESULT "+truth.summary()+" calls="+(attempts()-network)+
                    " synthetic="+opened+" live="+times.size()+" gapsMs="+gaps+" peak="+peak+
                    " issues="+issued+" durable="+snapshot.get("durableRoundCountsR344")+" outcomes="+snapshot.get("roundOutcomes"));
            report(app);
            readBack(app);
            int latestPeak=peakWindow(contacts),datePeak=peakWindow(dates);
            System.out.println("R35_WIRE_QUOTA latest="+contacts.size()+" date="+dates.size()+" peakLatest="+latestPeak+" peakDate="+datePeak);
            assertTrue(latestPeak<=AppConfig.TianshuB01.LATEST_BUDGET_PER_MINUTE);
            assertTrue(datePeak<=AppConfig.TianshuB01.DATE_BUDGET_PER_MINUTE);
            assertTrue(times.size()>=7);assertEquals(1,peak.get());
            assertEquals(opened.get(),attempts()-network);
            assertTrue(heartbeat.getLastFetchSuccessAt()>0);assertTrue(issued.contains(heartbeat.getLastFetchIssue()));
            assertEquals("OK",truth.fetch);
            assertEquals(failures,AutoFetchService.FETCH_R30.consecutiveFailures());
            assertTrue(value(snapshot,"earlyExplicitWakes")<=1);
        }finally{
            main(()->service.onStartCommand(new Intent(AppConfig.ACTION_SERVICE_STOP),0,2));
            for(int i=0;i<8;i++)tick();
            main(controller::destroy);
        }
        assertFalse(heartbeat.isUserEnabled());
        long stopped=value(cadence.snapshot(),"wakes");
        for(int i=0;i<18;i++)tick();
        assertEquals(stopped,value(cadence.snapshot(),"wakes"));
        readBack(app);
        assertEquals(opened.get(),attempts()-network);
        System.out.println("R35_SERVICE_STOP wakes="+stopped+" connections="+(attempts()-network));
    }
}
