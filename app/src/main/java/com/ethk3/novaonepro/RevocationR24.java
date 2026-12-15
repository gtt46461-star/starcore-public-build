package com.ethk3.novaonepro;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * OFF is visible immediately to this process, even with no research schema
 * or an occupied writer. The only durable switch owner remains app_state.
 * A leftover phone-local stop request can only close access after a restart.
 */
public final class RevocationR24 {
    private RevocationR24(){}
    private static final String PREF="real_consent_safety_r24", KEY="close_requested";
    private static final AtomicLong stop=new AtomicLong();
    private static final Object lock=new Object();
    private static final ScheduledExecutorService writer=Executors.newSingleThreadScheduledExecutor(
            r->new Thread(r,"starcore-consent-revoke"));
    private static boolean initialized,scheduled;
    private static final AtomicLong serial=new AtomicLong();
    public static boolean pending(){return stop.get()!=0;}
    private static SharedPreferences prefs(Context app){return app.getSharedPreferences(PREF,Context.MODE_PRIVATE);}

    public static void request(Context context){
        Context app=context.getApplicationContext();
        synchronized(lock){
            stop.set(serial.incrementAndGet());
            initialized=true;
            try{prefs(app).edit().putBoolean(KEY,true).apply();}catch(RuntimeException unavailable){/* keep closed */}
            schedule(app,0);
        }
    }
    static void resume(Context context){
        synchronized(lock){
            if(initialized)return;
            initialized=true;
            Context app=context.getApplicationContext();
            boolean close=true;
            try{close=prefs(app).getBoolean(KEY,false);}catch(RuntimeException unavailable){/* fail closed */}
            if(close){stop.set(serial.incrementAndGet());schedule(app,0);}
        }
    }
    private static void schedule(Context app,long delay){
        if(scheduled||!pending())return;
        scheduled=true;
        writer.schedule(()->attempt(app,delay),delay,TimeUnit.MILLISECONDS);
    }
    private static void attempt(Context app,long delay){
        long current=stop.get();boolean done=false;
        try{
            var owner=DatabaseCoordinator.peek();
            if(owner!=null&&owner.isCriticalSchemaReady()){
                var saved=owner.runAtomicWriteOrThrowF01(RealConsentR24.USER_OPERATION,
                        db->RealConsentR24.change(db,null,"",System.currentTimeMillis()));
                var original=RealConsentR24.read(owner.readable());
                done=saved.id.equals(original.id)&&original.mask==0&&RealConsentR24.OFF.equals(original.reason);
            }
        }catch(RuntimeException unavailable){done=false;}
        // Do not block a second button press on disk sync. If another OFF
        // arrives during I/O its generation wins and stays scheduled.
        if(done&&current==stop.get()){
            try{done=prefs(app).edit().remove(KEY).commit();}
            catch(RuntimeException unreadable){done=false;}
        }
        synchronized(lock){
            scheduled=false;
            if(done)stop.compareAndSet(current,0);
            if(pending()){
                try{prefs(app).edit().putBoolean(KEY,true).apply();}catch(RuntimeException unavailable){/* keep closed */}
                schedule(app,Math.min(5000,Math.max(200,delay*2)));
            }
        }
    }
}
