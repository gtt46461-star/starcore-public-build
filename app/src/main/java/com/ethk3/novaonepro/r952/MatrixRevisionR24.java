package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.LinkedHashMap;
import java.util.Map;

/** Per-owner generation. Deleted or replaced inputs/ACKs invalidate prepared consumers.
 * No application-wide count or large-payload decoding under the writer. */
final class MatrixRevisionR24 {
    private static final String TABLE="r24_matrix_source_revision";
    private static final Map<String,String> DDL=definitions();
    private MatrixRevisionR24(){}
    private static Map<String,String> definitions(){
        Map<String,String> out=new LinkedHashMap<>();
        out.put(TABLE,"CREATE TABLE IF NOT EXISTS "+TABLE+"(matrix_id TEXT PRIMARY KEY,revision INTEGER NOT NULL CHECK(revision>0))");
        for(String event:new String[]{"INSERT","DELETE","UPDATE"})for(boolean ack:new boolean[]{false,true}){
            String source=ack?"research_projection_ack_v2":"research_matrix_input_cp12";
            String name="r24_matrix_touch_"+(ack?"ack_":"input_")+event.toLowerCase(java.util.Locale.ROOT);
            StringBuilder sql=new StringBuilder("CREATE TRIGGER IF NOT EXISTS ").append(name)
                    .append(" AFTER ").append(event).append(" ON ").append(source).append(" BEGIN ");
            if(!event.equals("INSERT"))touch(sql,"OLD",ack);
            if(!event.equals("DELETE"))touch(sql,"NEW",ack);
            out.put(name,sql.append("END").toString());
        }
        return out;
    }
    private static void touch(StringBuilder sql,String row,boolean ack){
        String id=ack?"substr("+row+".consumer,12)":row+".matrix_id";
        // INSERT OR IGNORE from an outer statement may override a trigger's conflict
        // policy. Update an existing generation first, then insert only if absent.
        String condition=ack?"substr("+row+".consumer,1,11)='MATRIX_CP4/' AND length("+row+".consumer)=75 AND ":"";
        sql.append("UPDATE ").append(TABLE).append(" SET revision=revision+1 WHERE ").append(condition)
                .append("matrix_id=").append(id).append("; INSERT INTO ").append(TABLE)
                .append("(matrix_id,revision) SELECT ").append(id).append(",1 WHERE ").append(condition)
                .append("NOT EXISTS(SELECT 1 FROM ").append(TABLE).append(" WHERE matrix_id=").append(id).append("); ");
    }
    static void install(SQLiteDatabase db){for(String sql:DDL.values())db.execSQL(sql);}
    static boolean installed(SQLiteDatabase db){
        int found=0;
        try(Cursor c=db.rawQuery("SELECT name,sql FROM sqlite_master WHERE name='r24_matrix_source_revision' "
                +"OR name GLOB 'r24_matrix_touch_*'",null)){
            while(c.moveToNext()){
                String sql=DDL.get(c.getString(0));
                if(sql==null||!sql.replace(" IF NOT EXISTS "," ").equals(c.getString(1)))return false;
                found++;
            }
        }
        return found==DDL.size();
    }
    static String fence(SQLiteDatabase db,String id){
        try(Cursor c=db.rawQuery("SELECT revision FROM "+TABLE+" WHERE matrix_id=?",new String[]{id})){
            return MatrixProjectionCP12.hash("R24_MATRIX_INPUT_REVISION|"+id+'|'+(c.moveToFirst()?c.getLong(0):0L));
        }
    }
}
