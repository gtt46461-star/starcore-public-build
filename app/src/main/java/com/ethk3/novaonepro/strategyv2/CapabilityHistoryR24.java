package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;

/** One bounded read, shared by the immutable SQL report and the on-demand page.
 * No retaining live database handles, and no backdating activations to old rows. */
final class CapabilityHistoryR24 {
    static final String KEY="meterR24:rows";
    private static final int LIMIT=256;
    private static final String MISSING="METER_NOT_INSTALLED",CORRUPT="DAMAGED_COUNTERS";
    private static final String SELECT="SELECT coalesce(group_concat(line,';'),'') FROM (SELECT "
            +"capability||','||lane||','||build_id||','||num||','||den||','||used||','||coalesce(first_ms,0)||','||coalesce(last_ms,0)"
            +"||','||all_num||','||all_den||','||all_used||','||coalesce(all_first_ms,0)||','||coalesce(all_last_ms,0) line "
            +"FROM "+CapabilityMeterR24.TABLE+" ORDER BY capability,lane LIMIT "+(LIMIT+1)+")";

    static void register(ReportSnapshotR30.Query query) {
        query.add(KEY,query.has(CapabilityMeterR24.TABLE,CapabilityMeterR24.FIELDS)?"("+SELECT+")":"NULL",false);
    }

    static CapabilityHistoryR24 load(SQLiteDatabase db,CancellationSignal cancel) {
        try (Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{CapabilityMeterR24.TABLE},cancel)) {
            if (!c.moveToFirst()) return new CapabilityHistoryR24(null);
        }
        try (Cursor c=db.rawQuery(SELECT,null,cancel)) {
            if (!c.moveToFirst()) throw new IllegalStateException("CAPABILITY_COUNTER_READ");
            return new CapabilityHistoryR24(c.getString(0));
        }
    }

    static final class Totals {
        final long num,den,used,first,last;
        Totals(String[] row,int pos) {
            num=Long.parseLong(row[pos]);den=Long.parseLong(row[pos+1]);used=Long.parseLong(row[pos+2]);
            first=Long.parseLong(row[pos+3]);last=Long.parseLong(row[pos+4]);
            if (num<0 || den<num || used<0 || first<=0 || last<0 || (used>0)!=(last>0))
                throw new IllegalArgumentException("CAPABILITY_TOTAL");
        }
        Map<String,Object> toMap() {
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("numerator",num);m.put("denominator",den);m.put("consumed",used);
            m.put("firstExecutionMs",first);m.put("lastConsumptionMs",last==0?null:last);
            return m;
        }
    }

    static final class Record {
        final String id,build;
        final CapabilityMeterR24.Lane lane;
        final Totals current,all;
        Record(String line) {
            String[] f=line.split(",",-1);
            if (f.length!=13 || !f[2].matches("[A-Za-z0-9_.-]{1,128}"))
                throw new IllegalArgumentException("CAPABILITY_FORMAT");
            id=f[0];lane=CapabilityMeterR24.Lane.valueOf(f[1]);build=f[2];
            Totals latest=new Totals(f,3);
            current=CapabilityMeterR24.BUILD.equals(build)?latest:null;
            all=new Totals(f,8);
            if (!lane.accepts(id)||latest.num>all.num||latest.den>all.den||latest.used>all.used)
                throw new IllegalArgumentException("CAPABILITY_SCOPE");
        }
        Map<String,Object> toMap() {
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("unit",lane.name());m.put("producer",lane.owner);m.put("fraction",lane.ratio);
            m.put("consumer",lane.consumer);m.put("latestWriter",build);
            m.put("current",current==null?null:current.toMap());m.put("sinceInstrumentation",all.toMap());
            return m;
        }
    }

    private final Map<String,List<Record>> rows=new HashMap<>();
    final String error;
    CapabilityHistoryR24(Object raw) {
        String problem=null;
        if (!(raw instanceof String)) problem=MISSING;
        else if (!raw.equals("")) try {
            String[] lines=((String)raw).split(";",-1);
            if (lines.length>LIMIT) throw new IllegalArgumentException("CAPABILITY_COUNT");
            Set<String> slots=new HashSet<>();
            for (String line:lines) {
                Record record=new Record(line);
                if (!slots.add(record.id+"|"+record.lane)) throw new IllegalArgumentException("CAPABILITY_DUPLICATE");
                rows.computeIfAbsent(record.id,k->new ArrayList<>()).add(record);
            }
        } catch (IllegalArgumentException bad) { rows.clear();problem=CORRUPT; }
        error=problem;
    }

    List<Record> forId(String id) {
        return rows.getOrDefault(id,Collections.emptyList());
    }
    Map<String,Object> describe(String id) {
        Map<String,Object> m=new LinkedHashMap<>();
        List<Object> records=new ArrayList<>();
        boolean current=false;
        for (Record r:forId(id)) { records.add(r.toMap());current|=r.current!=null; }
        m.put("source",CapabilityMeterR24.TABLE);
        m.put("build",CapabilityMeterR24.BUILD);
        m.put("status",error!=null?error:records.isEmpty()?"NO_MEASURED_EVENT":current?"MEASURED":"NO_EVENT_IN_CURRENT_BUILD");
        m.put("priorToInstrumentation","UNKNOWN");
        m.put("units",records);
        return m;
    }
}
