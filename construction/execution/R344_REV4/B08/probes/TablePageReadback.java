package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;

public final class TablePageReadback {
    private static Map<String,Object> read(SQLiteDatabase db,String id,String role,int offset) {
        Map<String,String> filters=role==null?Collections.emptyMap():Collections.singletonMap("role",role);
        return ResearchTableAdaptersR30R1.readPageR31(db,id,filters,offset,20,null);
    }

    private static void check(Map<String,Object> page,String status,long retained,Long current,long matching,int shown) {
        if(!status.equals(page.get("status")) || !Long.valueOf(retained).equals(page.get("totalRetained"))
                || !Objects.equals(current,page.get("currentSourceRows"))
                || !Long.valueOf(matching).equals(page.get("totalMatchingRows"))
                || !Integer.valueOf(shown).equals(page.get("returnedRows"))
                || !Integer.valueOf(shown).equals(page.get("shown")))
            throw new AssertionError(page.get("id")+" "+page.get("status")+" "+page.get("reason")+" "+page.get("totalRetained")+" "+page.get("currentSourceRows")+" "+page.get("totalMatchingRows")+" "+page.get("shown"));
        Map<String,Object> receipt=new LinkedHashMap<>();
        for(String key:Arrays.asList("id","offset","status","reason","returnedRows","totalMatchingRows","currentSourceRows","totalRetained","currentSourceRowsScope","filters","receiptSha256"))
            receipt.put(key,page.get(key));
        System.out.println(JsonR27.write(receipt));
    }

    public static void main(String[] args) throws Exception {
        Class.forName("org.sqlite.JDBC");
        try(Connection connection=DriverManager.getConnection("jdbc:sqlite:"+args[0])) {
            SQLiteDatabase db=new SQLiteDatabase(connection);
            for(String ddl:ResearchSchemaR30R1.DDL)db.execSQL(ddl);
            for(int i=0;i<14;i++){
                int length=i<7?70000:i<12?125000:i==12?263000:100;
                db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{"r"+i,"dataset","policy","SYNTHETIC",i==13?"prior":BuildConfig.SOURCE_COMMIT_R26,1,0,1,"contract","COMMITTED","a".repeat(length),9000-i});
            }
            for(int i:new int[]{0,13})db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{"r"+i,"m","FAILURE_MEMORY","p","b",0,1,2,0,0,0,"{}"});
        }
        try(Connection connection=DriverManager.getConnection("jdbc:sqlite:file:"+args[0]+"?mode=ro")){
            SQLiteDatabase db=new SQLiteDatabase(connection);
            for(int[] bounds:new int[][]{{0,7},{7,4},{11,1},{7,4},{0,7},{12,0},{13,1},{50,0}}){
                Map<String,Object> page=read(db,"T01","SYNTHETIC",bounds[0]);
                check(page,bounds[0]==12?"READ_ERROR":bounds[0]==50?"EMPTY_NO_ROWS":"READ_OK",14,13L,14,bounds[1]);
            }
            check(read(db,"T01","FUTURE",0),"EMPTY_NO_ROWS",14,13L,0,0);
            check(read(db,"T04",null,0),"READ_OK",2,1L,2,2);
        }
        try(Connection connection=DriverManager.getConnection("jdbc:sqlite::memory:")){
            SQLiteDatabase db=new SQLiteDatabase(connection);
            db.execSQL(ResearchSchemaR30R1.DDL[1]);
            db.execSQL("INSERT INTO r30r1_research_measure VALUES('r','m','FAILURE_MEMORY','p','b',0,1,2,0,0,0,'{}')");
            Map<String,Object> page=read(db,"T04",null,0);
            check(page,"READ_OK",1,null,1,1);
            if(!"ORIGINAL_RUN_SOURCE_COLUMNS_UNAVAILABLE".equals(page.get("currentSourceRowsScope")))throw new AssertionError();
            db.execSQL("DROP TABLE r30r1_research_measure");
            page=read(db,"T04",null,0);
            if(!"READ_ERROR".equals(page.get("status"))||page.get("totalMatchingRows")!=null)throw new AssertionError(page);
            System.out.println("T04 original source missing: "+page.get("reason"));
        }
    }
}
