package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReportSnapshotR30.*;

/** P16 drilldown. Keep the periodic P15/P16 refresh independent of table
 * cardinality. A single explicit read gets all five groups on demand. */
public final class CapabilityBookR24 {
    private CapabilityBookR24(){}
    public static String read(SQLiteDatabase db,CancellationSignal stop){
        stop.throwIfCanceled();
        if(db.inTransaction())throw new IllegalStateException("COVERAGE_READ_OWNER");
        boolean pinned=Build.VERSION.SDK_INT>=35;
        if(pinned)db.beginTransactionReadOnly();
        try{
            Map<String,Object> values=new LinkedHashMap<>(),data=new LinkedHashMap<>(),mark=new LinkedHashMap<>();
            List<String> errors=new ArrayList<>();
            Query q=new Query(metadata(db),errors);
            q.add("factsReadAt",READ_CLOCK,true);
            q.add("latestIssue",q.has("draws","issue","dirty")?"(SELECT max(issue) FROM draws WHERE dirty=0)":"NULL",false);
            q.count("su2MatrixRows","su2_matrix_snapshot");
            atomCountersR24(q);
            matrixCountersR24(q);
            CapabilityRuntimeEvidenceR33.register(q);
            try(Cursor cursor=db.rawQuery(q.sql(),null,stop)){
                if(!cursor.moveToFirst())throw new IllegalStateException("COVERAGE_EMPTY");
                for(int i=0;i<q.cells.size();i++){
                    Cell cell=q.cells.get(i);
                    values.put(cell.key,cursor.isNull(i)?null:cell.numeric?number(cursor,i):cursor.getString(i));
                }
            }
            mark.put("factsReadAt",values.get("factsReadAt"));mark.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            mark.put("latestIssue",values.get("latestIssue"));
            List<Object> caps=new ArrayList<>();
            for(CapabilityRegistryR30.Definition def:CapabilityRegistryR30.all())caps.add(def.json());
            data.put("capabilities",caps);values.put("registeredCapabilities",(long)caps.size());
            matrixObjectsR24(data,values);
            data.put("capabilityRuntimeEvidenceR33",CapabilityRuntimeEvidenceR33.captured(values,mark));
            stop.throwIfCanceled();
            // Acceptance counts require the same pinned read. Older Android
            // still exposes all one-statement counts, leaving adoption unknown.
            if(pinned){
                Map<String,Object> usage=lifecycleReadR31(()->{
                    Map<String,Object> born=ReportResearchConsumptionR343.read(db,true);
                    Map<String,Object> counters=new LinkedHashMap<>();
                    for(String k:new String[]{"status","complete","invalidOrUnvalidatedRows","unprovenMatrixReferencesR24",
                            "proposalScanCompleteR24","matrixReferencesByKindR24","exactValidatedReceiptsByView"})
                        counters.put(k,born.get(k));
                    return Collections.singletonMap("born",counters);
                },true);
                data.put("lifecycleEvidenceR31",Collections.singletonMap("researchConsumptionR343",usage));
            }
            stop.throwIfCanceled();
            Map<String,Object> panel=ReportChartsR30.capabilities(new ReportR27.R30Input(values,mark,data,errors));
            StringBuilder body=new StringBuilder("本次查询 · 最近一期 ")
                    .append(values.get("latestIssue")==null?"缺证":values.get("latestIssue"))
                    .append(" · ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(
                                new Date(((Number)values.get("factsReadAt")).longValue())))
                    .append("\n仅计留存记录。复合策略可涉及多个家族，跨行不可相加。效果待独立验证。");
            if(!pinned)body.append("\n此系统无法锁定多次只读查询的版本，矩阵采用数暂缺。");
            for(Object item:(List<?>)panel.get("points")){
                Map<?,?> point=(Map<?,?>)item;
                String label=String.valueOf(point.get("label"));
                body.append("\n\n").append("FAMILY".equals(label)?"策略家族":"IDEA".equals(label)?"思路家族":
                        "EXPERT".equals(label)?"专家":"MODEL".equals(label)?"原子模型":"矩阵");
                body.append(" · 代码可运行／受阻／未实现 ").append(point.get("stack"));
                String s=String.valueOf(point.get("details"));
                if(s.contains("\n"))body.append(s.substring(s.indexOf('\n')));
            }
            return body.toString();
        }finally{if(pinned)db.endTransaction();}
    }
}
