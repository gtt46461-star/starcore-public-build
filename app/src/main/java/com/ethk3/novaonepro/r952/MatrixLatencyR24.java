package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.RuntimeResourceAuditR927;
import java.util.Arrays;
import java.util.regex.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;

/** Elapsed and CPU are separate event series, indexed by execution and span, independent of draw retention. */
final class MatrixLatencyR24 {
    private MatrixLatencyR24(){}
    private static final Pattern PART=Pattern.compile("stage:([A-Z][A-Z0-9_]{0,63})\\|unit:(WALL_MICROS|CPU_MICROS)\\|device:ANDROID\\|release:([0-9]{1,9})");
    static void check(SQLiteDatabase db,Spec spec,String issue,long ordinal,String receipt,String proof,byte[] input){
        Matcher m=PART.matcher(spec.partition);
        if(!m.matches()||ordinal<0)throw new IllegalStateException("MATRIX_LATENCY_PARTITION");
        long row=ordinal/1024;int index=(int)(ordinal%1024);
        try(Cursor c=db.rawQuery("SELECT execution_id,target_issue,stage_samples,budget_hash,finished_at FROM "
                +RuntimeResourceAuditR927.TABLE+" WHERE rowid=? AND release_code=? AND finished_at>0",
                new String[]{Long.toString(row),m.group(3)})){
            if(!c.moveToFirst())throw new IllegalStateException("MATRIX_LATENCY_NO_ORIGINAL");
            String id=c.getString(0),trace=c.getString(2),budget=c.getString(3);
            if(!issue.equals(c.getString(1))||trace==null||trace.length()>65536||id==null||id.isEmpty()
                    ||budget==null||!budget.matches("[0-9a-f]{64}"))
                throw new IllegalStateException("MATRIX_LATENCY_EXECUTION_DRIFT");
            String[] entries=trace.split(";",-1);
            if(entries.length>512||index>=entries.length)throw new IllegalStateException("MATRIX_LATENCY_EVENT_INDEX");
            String[] span=entries[index].split("\\|",-1);
            if(span.length!=6||!"CP12EX1".equals(span[0])||!m.group(1).equals(span[1])
                    ||!("SYNC".equals(span[5])||"QUEUE".equals(span[5])))
                throw new IllegalStateException("MATRIX_LATENCY_SPAN");
            long wall=Long.parseLong(span[2]),cpu=Long.parseLong(span[3]),thread=Long.parseLong(span[4]);
            long nanos="CPU_MICROS".equals(m.group(2))?cpu:wall;
            if(wall<0||cpu< -1||thread<0||nanos<0)throw new IllegalStateException("MATRIX_LATENCY_CLOCK");
            String event=hash("CP12_EXCLUSIVE_LATENCY|"+spec.matrixId+'|'+id+'|'+index);
            String source=hash("CP12_EXCLUSIVE_LATENCY_SOURCE|"+id+'|'+issue+'|'+entries[index]+'|'+budget+'|'+c.getLong(4));
            Sample sample=new Sample(ordinal,0,0,0,0,0,0,nanos/1000L,0,0);
            if(!event.equals(receipt)||!proof.equals(source)||!Arrays.equals(input,sampleBytes(sample,null)))
                throw new IllegalStateException("MATRIX_LATENCY_ORIGINAL_DRIFT");
        }
    }
}
