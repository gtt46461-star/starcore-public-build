package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import java.util.ArrayList;
import java.util.Set;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSourceRouterCP12.PreparedInput;

/** One corrupt partition never pins the circular discovery cursor. A diagnostic
 * does not count as input, and is cleared only by the writer that enqueues evidence. */
final class MatrixSourceScanR24 {
    static final String CURSOR="cp12_matrix_source_cursor",PREFIX="r24_matrix_source_wait/";
    private MatrixSourceScanR24(){}
    interface Write {void set(String key,String value);}
    interface Prepare {PreparedInput read(Spec spec);}
    private static final class Entry {
        final String id,type,part,manifest,problem,schema;
        final int width;
        Entry(Cursor c){
            id=c.getString(0);type=c.getString(1);part=c.getString(2);
            width=c.getInt(3);manifest=c.getString(4);problem=c.getString(5);schema=c.getString(6);
        }
        Spec spec(){
            if(!SCHEMA_HASH.equals(schema))throw new IllegalStateException("MATRIX_SOURCE_SCHEMA_DRIFT");
            if(type==null||manifest==null)throw new IllegalArgumentException("MATRIX_SOURCE_SPEC_MISSING");
            Spec spec=new Spec(Type.valueOf(type),part,width,manifest);
            if(!spec.matrixId.equals(id))throw new IllegalStateException("MATRIX_SOURCE_SPEC_HASH");
            return spec;
        }
    }
    static PreparedInput scan(SQLiteDatabase db,String after,long end,Set<String> seen,Write write,Prepare prepare){
        if(db.inTransaction())throw new IllegalStateException("MATRIX_SOURCE_PREPARE_IN_WRITE");
        ArrayList<Entry> entries=new ArrayList<>();
        for(int pass=0;pass<2&&entries.isEmpty();pass++){
            try(Cursor c=db.rawQuery("SELECT s.matrix_id,s.matrix_type,s.partition_key,s.window_size,s.spec_manifest_hash,a.state_value,s.schema_hash "
                    +"FROM research_matrix_spec_cp12 s LEFT JOIN "+DbHelper.TABLE_APP_STATE+" a ON a.state_key=?||s.matrix_id "
                    +"WHERE s.matrix_id>? ORDER BY s.matrix_id LIMIT 64",new String[]{PREFIX,pass==0?after:""})){
                while(c.moveToNext())entries.add(new Entry(c));
            }
        }
        String attempted=null;
        RuntimeException primary=null;
        try{
            for(Entry e:entries){
                if(System.nanoTime()+50_000_000L>=end)break;
                attempted=e.id;
                if(seen.contains(e.id))continue;
                String reason;
                try{
                    PreparedInput input=prepare.read(e.spec());
                    if(input!=null)return input;
                    continue;
                }catch(IllegalArgumentException|IllegalStateException bad){
                    // Do not turn a cancelled job, database error or resource limit into a bad source.
                    String code=bad.getMessage();
                    if(Thread.currentThread().isInterrupted()||code==null||code.contains("CAPACITY")
                            ||code.contains("BUDGET")||code.contains("DEADLINE")||code.contains("CANCEL")
                            ||code.contains("MEMORY")||code.contains("CLOSED"))throw bad;
                    reason=code.matches("[A-Z][A-Z0-9_]{0,95}")?code:"MATRIX_SOURCE_INVALID";
                }
                if(!reason.equals(e.problem))write.set(PREFIX+e.id,reason);
            }
            return null;
        }catch(RuntimeException failure){primary=failure;throw failure;}
        finally{
            if(attempted!=null)try{write.set(CURSOR,attempted);}catch(RuntimeException cursor){
                if(primary==null)throw cursor;
                primary.addSuppressed(cursor);
            }
        }
    }
    static void captured(SQLiteDatabase db,Spec spec){
        db.execSQL("DELETE FROM "+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",new Object[]{PREFIX+spec.matrixId});
    }
}
