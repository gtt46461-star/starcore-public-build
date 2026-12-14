package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** The projection in r27_chart_cache is not authority. Bind a compact
 * immutable copy of the validation measures to the calibrator version. */
final class QualificationCalibrationR24 {
    static final String TABLE="r27_calibration_quality_r24",KEY="actValidationR24";
    static final String CONTRACT="R24_ACT_SUPPORT_ECE_WIDTH_MASS_1";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id TEXT PRIMARY KEY,experiment TEXT NOT NULL,"+
                "input_hash TEXT NOT NULL,chart_hash TEXT NOT NULL,metrics TEXT NOT NULL,seal TEXT NOT NULL)");
        ResearchDutyR24.protect(db,TABLE);
    }
    static String summary(CalibrationVersionR24.Fit fit){
        var r=fit.result;
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("contract",CONTRACT);m.put("experiment",fit.source.policy);
        m.put("through",fit.source.prefix.through);m.put("input",fit.input);
        m.put("n",(long)r.validationRows);
        m.put("strata",r.eceByStratum);
        for(String key:new String[]{"fitRole","validationRole","formalLabelsUsedForFit","supportCoverage",
                "unsupportedRows","qualifiedOpportunities","withoutFitRows","eceEqualWidth","eceEqualMass","brier",
                "baselineBrier","bss","rawSameRows","q05Pass","pairedCalendarBlocks","temporalViolations"})
            m.put(key,r.quality.get(key));
        Object full=m.get("pairedCalendarBlocks");
        if(full instanceof Map){
            // Keep the aggregate intervals and commit to every block, while
            // the detailed rows remain in the authenticated chart projection.
            var brief=new LinkedHashMap<>(MetricEvaluatorR29.map(full));
            brief.put("blocksDigest",hash(brief.remove("blocks")));
            m.put("pairedCalendarBlocks",brief);
        }
        String json=JsonR27.write(m);
        if(LineageLedgerR24.bytes(json)>12288)throw new IllegalArgumentException("R24_QUALITY_SUMMARY_SIZE");
        return json;
    }
    static String seal(String id,String input,String chart,String metrics){return hash(CONTRACT,id,input,chart,metrics);}
    static String id(String experiment,String input){return hash(CONTRACT,experiment,input);}
    static Map<String,Object> read(SQLiteDatabase db,String experiment,CalibrationVersionR24.Head h){
        try(Cursor c=db.rawQuery("SELECT chart_hash,metrics,seal FROM "+TABLE+
                " WHERE id=? AND experiment=? AND input_hash=? AND length(CAST(metrics AS BLOB))<=12288",
                new String[]{id(experiment,h.input),experiment,h.input})){
            if(!c.moveToFirst())return null;
            String s=c.getString(1),proof=c.getString(2);
            if(!h.quality.equals(proof)||!seal(experiment,h.input,c.getString(0),s).equals(proof))return null;
            try{
                var m=MetricEvaluatorR29.map(JsonR27.parse(s));
                return CONTRACT.equals(m.get("contract"))&&experiment.equals(m.get("experiment"))&&
                        h.input.equals(m.get("input"))?m:null;
            }catch(IllegalArgumentException|ClassCastException corrupt){return null;}
        }
    }
    static boolean value(Map<?,?> m,String name,double lo,double hi){
        Object x=m.get(name);if(!(x instanceof Number))return false;
        double v=((Number)x).doubleValue();
        return Double.isFinite(v)&&v>=lo&&v<=hi;
    }
    static boolean calibrated(Map<?,?> m){
        return value(m,"eceEqualWidth",0,.04)&&value(m,"eceEqualMass",0,.04)&&
                value(m,"brier",0,1)&&value(m,"baselineBrier",Double.MIN_VALUE,1);
    }
    static String validate(Map<?,?> binding,QualityFoldR24 fold){
        if(!"BOUND".equals(binding.get("state"))||!(binding.get(KEY) instanceof Map))return "VERSION";
        Map<?,?> m=(Map<?,?>)binding.get(KEY);
        if(!CONTRACT.equals(m.get("contract"))||!Objects.equals(m.get("experiment"),binding.get("policyHash"))||
                !Objects.equals(m.get("input"),binding.get("inputSha256"))||
                !Long.valueOf(fold.lastOrdinal).equals(binding.get("prefixThrough"))||
                !Long.valueOf(fold.lastOrdinal).equals(m.get("through"))||
                !"H_SELECT".equals(m.get("fitRole"))||!"FUTURE_READ_ONLY".equals(m.get("validationRole"))||
                !Long.valueOf(0).equals(m.get("formalLabelsUsedForFit"))||!Long.valueOf(0).equals(m.get("temporalViolations")))
            return "PROVENANCE";
        if(!(m.get("n") instanceof Long)||!m.get("n").equals(binding.get("validationRows"))||
                !value(m,"n",200,Math.min(fold.acts,5000)))return "ACT_COUNT";
        long n=(Long)m.get("n");
        if(!(m.get("unsupportedRows") instanceof Long)||!value(m,"supportCoverage",.90,1)||
                !value(m,"unsupportedRows",0,n/10)||
                Double.compare((n-(Long)m.get("unsupportedRows"))/(double)n,JsonR27.num(m.get("supportCoverage")))!=0)
            return "SUPPORT";
        if(!calibrated(m)||!Boolean.TRUE.equals(m.get("q05Pass"))||
                !Objects.equals(m.get("eceEqualWidth"),binding.get("ece")))return "ROLLING_CALIBRATION";
        if(!(m.get("rawSameRows") instanceof Map))return "RAW_ACT_SOURCE";
        Map<?,?> raw=(Map<?,?>)m.get("rawSameRows");
        if(!Long.valueOf(n).equals(raw.get("n"))||!calibrated(raw))return "RAW_ACT_ECE";
        GateV2R29.Calibration c=fold.calibration();
        if(!"PASS".equals(c.status)||c.n!=fold.acts)return "FROZEN_BIN_SUPPORT";
        return null;
    }
    private QualificationCalibrationR24(){}
}
