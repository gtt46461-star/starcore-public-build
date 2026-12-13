package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** Pages of original, read-only research. Retain a single reader handle per open detail.
 * data_version measures other commits on that handle. total_changes also covers
 * commits on the same connection. A changed handle can never silently extend a page. */
public final class OriginalResearchR24 {
    private OriginalResearchR24(){}
    public static boolean supports(String view){return "R16".equals(view)||"R09".equals(view)||"R18".equals(view)||"R11".equals(view)||"R14".equals(view);}
    private static long number(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){
            if(!c.moveToFirst()||c.isNull(0))throw new IllegalStateException("R24_MISSING_SNAPSHOT_OWNER");
            return c.getLong(0);
        }
    }
    public static String version(SQLiteDatabase db){
        return number(db,"PRAGMA data_version")+"|"+number(db,"PRAGMA schema_version")+"|"+number(db,"SELECT total_changes()");
    }
    public static final class Reader {
        private final SQLiteDatabase db;
        private final String view,filter,owner;
        private final int limit;
        private long pages=-1;
        public Reader(SQLiteDatabase db,String view,String filter,int pageSize){
            if(!supports(view)||pageSize<1||pageSize>10||filter!=null&&filter.length()>512)
                throw new IllegalArgumentException("R24_ORIGINAL_SCOPE");
            this.db=Objects.requireNonNull(db);this.view=view;this.filter=filter==null?"":filter.trim();
            this.limit=pageSize;
            owner=version(db);
        }
        public Map<String,Object> checkCalls(java.util.function.BooleanSupplier proceed){
            if(!"R14".equals(view)||filter.startsWith("step/"))throw new IllegalStateException("R14_CALL_FILTER_REQUIRED");
            Map<String,Object> first=read(0);
            Map<String,Object> all=NeuralReadR24.census(db,filter,proceed);
            if(!owner.equals(version(db))||!Objects.equals(first.get("totalRows"),all.get("totalRows"))
                    ||!Objects.equals(first.get("callAttempts"),all.get("attempts")))throw new Changed();
            all.put("snapshot",first.get("snapshot"));return all;
        }
        public Map<String,Object> read(long index){
            if(index<0||(pages<0?index!=0:index>=pages))throw new IllegalArgumentException("R24_PAGE_OUT_OF_RANGE");
            if(!owner.equals(version(db)))throw new Changed();
            long from=Math.multiplyExact(index,limit);
            Map<String,Object> page=page(db,view,filter,from,limit);
            if(!owner.equals(version(db)))throw new Changed();
            long count=((Number)page.get("totalRows")).longValue(),n=((Number)page.get("pageRows")).longValue();
            long pageCount=Math.max(1,1+(count-1)/limit);
            if(n!=Math.min(count-from,limit)||pages!=-1&&pageCount!=pages)throw new Changed();
            pages=pageCount;
            page.put("page",index+1);page.put("pageCount",pages);
            // Unlike data_version, the content address can be compared across
            // independent connections, including an exported copy.
            page.put("originalPageSha256",StatsR27.sha256(JsonR27.write(Arrays.asList(
                    "DIRECT_RESEARCH_PAGE_1",view,filter,limit,page))));
            page.put("snapshot",StatsR27.sha256(JsonR27.write(Arrays.asList(view,filter,owner,count))));
            return page;
        }
    }
    public static final class Changed extends IllegalStateException {
        Changed(){super("R24_ORIGINAL_SNAPSHOT_CHANGED");}
    }
    static Map<String,Object> page(SQLiteDatabase db,String view,String filter,long from,int limit){
        Map<String,Object> frame=map();
        frame.put("viewId",view);frame.put("formalReadOnly",true);frame.put("status","READY");
        frame.put("points",new ArrayList<>());frame.put("edges",new ArrayList<>());
        if("R16".equals(view))GrantWindowR24.page(db,frame,filter,from,limit);
        else if("R09".equals(view))ExpertPageR24.page(db,frame,filter,from,limit);
        else if("R18".equals(view))ExactGraphR24.page(db,frame,filter,from,limit);
        else if("R11".equals(view))ConfirmationReadR24.page(db,frame,filter,from,limit);
        else if("R14".equals(view)){
            if(filter!=null&&filter.startsWith("step/"))NeuralReadR24.steps(db,frame,filter.substring(5),from,limit,true);
            else{
                NeuralReadR24.page(db,frame,filter,from,limit);
                if((filter==null||filter.isEmpty())&&from==0)NeuralReadR24.steps(db,frame,null,0,limit,false);
            }
        }else throw new IllegalArgumentException("R24_ORIGINAL_VIEW");
        ResearchProvenanceGraphR30R1.project(view,frame,db);
        long n=((Number)frame.get("totalRows")).longValue();
        if(String.valueOf(frame.get("settlementAttributionScope")).startsWith("MISSING_SOURCE")){
            frame.put("status","SOURCE_UNAVAILABLE");frame.put("reason",frame.get("settlementAttributionScope"));
        }else if(n==0&&points(frame).isEmpty()){
            frame.put("status","EMPTY");frame.put("reason","COMPLETE_READ_WITHOUT_MATCHES");
        }
        return frame;
    }
}
