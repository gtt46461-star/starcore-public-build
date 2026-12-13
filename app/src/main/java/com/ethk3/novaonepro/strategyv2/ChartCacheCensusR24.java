package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;

/** A cache key is not proof of a visible chart. Report-only key inventory,
 * independent of the display GC. Bounded cursors, no changes to ownership. */
final class ChartCacheCensusR24 {
    static final int PAGE=1024;
    private static void add(Map<String,Long> counts,String name,long n){
        counts.put(name,counts.getOrDefault(name,0L)+n);
    }
    static String group(String panel,String key){
        String kind=ChartCacheR27.classR31(panel).name()+"/";
        if(panel.startsWith(RankedResultR24.PREFIX))return kind+"rank-receipt";
        if(panel.startsWith(RankedResultR24.REVOKED))return kind+"rank-revoked";
        if("report".equals(panel))return kind+("ranking".equals(key)||"ranking-state".equals(key)?
                "report/"+key:"report/other");
        if(kind.equals("DISPLAY/")){
            String category="panel".equals(key)?"head":key.startsWith("r24-page-")?"page":
                    key.startsWith("history:")&&key.indexOf(':',8)>8?"retained-history":
                    "r30-charts".equals(panel)?"snapshot":"unknown";
            return kind+panel+"/"+category;
        }
        return kind+("BUSINESS_STATE/".equals(kind)?"protected-or-unknown":"owned");
    }
    @SuppressWarnings("unchecked")
    static Map<String,Object> scan(SQLiteDatabase db,CancellationSignal stop){
        Map<String,Object> m=new LinkedHashMap<>();
        Map<String,Long> groups=new TreeMap<>();
        Map<String,Object> roots=new TreeMap<>();
        long through=0,last=Long.MIN_VALUE,read=0,stale=0;
        int pages=0;
        m.put("schema","R24_CACHE_KEYS_1");
        m.put("meansRendered",false);m.put("source","r27_chart_cache");
        try{
            String latest;
            try(Cursor c=db.rawQuery("SELECT max(rowid),(SELECT max(issue) FROM draws WHERE dirty=0) FROM r27_chart_cache",null,stop)){
                if(!c.moveToFirst())throw new IllegalStateException("CACHE_WATERMARK");
                through=c.getLong(0);latest=c.getString(1);
            }
            m.put("sourceIssue",latest);
            while(last<through){
                if(stop!=null)stop.throwIfCanceled();
                CooperativeContinuationR26.poll();
                int n=0;
                try(Cursor c=db.rawQuery("SELECT rowid,panel_id,key FROM r27_chart_cache WHERE rowid>? AND rowid<=? "+
                        "ORDER BY rowid LIMIT "+PAGE,new String[]{Long.toString(last),Long.toString(through)},stop)){
                    while(c.moveToNext()){
                        last=c.getLong(0);String id=c.getString(1),key=c.getString(2);
                        if(id==null||key==null)throw new IllegalStateException("CACHE_EMPTY_KEY");
                        add(groups,group(id,key),1);n++;
                    }
                }
                pages++;read+=n;
                if(n<PAGE)break;
            }
            for(String id:ChartCacheR27.PANELS){
                String state="NO_HEAD";
                try(Cursor c=db.rawQuery("SELECT CASE WHEN length(CAST(payload_json AS BLOB))<=524288 THEN payload_json END,"+
                        "updated_at FROM r27_chart_cache WHERE panel_id=? AND key='panel'",new String[]{id},stop)){
                    if(c.moveToFirst()){
                        Map<String,Object> root=(Map<String,Object>)JsonR27.parse(c.getString(0));
                        state=ChartCacheR27.validateForDisplayR31(root,latest,c.getLong(1),System.currentTimeMillis());
                        if(state==null){
                            ChartPagesR24.select(db,id,root,0,null,stop,new LinkedHashMap<>());
                            state="CURRENT_VERIFIED_HEAD";
                        }else stale++;
                    }
                }catch(RuntimeException bad){state=ChartFactsR24.failure(bad);}
                roots.put(id,state);
            }
            m.put("status","READ_OK");
        }catch(RuntimeException error){m.put("status",ChartFactsR24.failure(error));}
        m.put("throughRow",through);m.put("lastRead",read==0?null:last);m.put("scanned",read);
        m.put("pages",pages);m.put("classes",groups);m.put("displayHeads",roots);m.put("noncurrentHeads",stale);
        return m;
    }
}
