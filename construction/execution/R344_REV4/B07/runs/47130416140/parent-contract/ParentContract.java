package com.ethk3.novaonepro;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Locale;
import org.json.JSONObject;

public final class ParentContract {
    static String h(String s) {return V51ChecksumEngine.sha256(s);}
    public static void main(String[] args) throws Exception {
        SQLiteDatabase db=new SQLiteDatabase(args[0]);
        try {
            String key="contract-revision-probe", structure=h("structure"), bundle=h("bundle"), selector=h("selector");
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER)");
            db.execSQL("CREATE TABLE "+FixedResearchWindowR932.WINDOW+"(window_id TEXT PRIMARY KEY,candidate_key TEXT,window_no INTEGER,formal_plan_revision TEXT)");
            db.execSQL("CREATE TABLE "+ResearchMultiplicityR932.IDENTITY+"(candidate_key TEXT,hypothesis_hash TEXT,structure_hash TEXT)");
            db.execSQL("INSERT INTO "+ResearchMultiplicityR932.IDENTITY+" VALUES(?,?,?)",new Object[]{key,h("hypothesis"),structure});
            db.execSQL("CREATE TABLE r979_calibration_head(base_study TEXT,current_study TEXT)");
            db.execSQL("CREATE TABLE "+CandidateCalibrationR932.MODEL+"(study_hash TEXT,candidate_key TEXT,model_hash TEXT,model_json TEXT,validation_until TEXT)");
            String study=CandidateCalibrationR932.study(db,key,structure,bundle,selector);
            CandidateCalibrationR932.FitSnapshot input=new CandidateCalibrationR932.FitSnapshot(study,key);
            StringBuilder original=new StringBuilder();
            for (int i=0;i<241;i++) {
                input.issues[i]=String.format(Locale.ROOT,"20261125%04d",i+1);
                input.scores[i]=(i%7)/7d;
                input.hits[i]=i%3==0?1:0;
                original.append(input.issues[i]).append('|').append(input.scores[i]).append('|').append(input.hits[i]).append('\n');
            }
            input.evidenceHash=h(original.toString());
            String fitted=CandidateCalibrationR932.fitModel(input);
            JSONObject model=new JSONObject(fitted);
            System.out.println("scope=SCHEMA_COMPATIBILITY_ONLY_ISOLATED_SQLITE_NO_FIELD_OR_FORMAL_RECEIPT");
            System.out.println("writer=CandidateCalibrationR932.fitModel revision="+model.getString("revision")+" selectedKind="+model.getString("selected_kind"));
            System.out.println("registeredPolicy="+new JSONObject(ResearchGatePlanR967.installed().json).getString("calibration_revision"));
            db.execSQL("INSERT INTO "+CandidateCalibrationR932.MODEL+" VALUES(?,?,?,?,?)",new Object[]{study,key,h(fitted),fitted,input.issues[240]});
            db.beginTransaction();
            try {
                String first="202611250242";
                ResearchGatePlanR967.registerFormalExperiment(db,h("window"),key,structure,bundle,selector,first,ResearchEvaluationRunR967.endpoint(key,first,120),120,1,new ObservationGenerationR932.Chain(h("generation"),key,1,1),true);
                throw new AssertionError("Expected registration mismatch");
            } catch (IllegalStateException rejected) {
                if(!"R967_CALIBRATION_CONTRACT_MISMATCH".equals(rejected.getMessage()))throw rejected;
                System.out.println("registerFormalExperiment="+rejected.getMessage());
                try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM research_cp4_frozen_lifetime",null)){
                    if(!c.moveToFirst()||c.getInt(0)!=0)throw new AssertionError("Unexpected lifetime");
                    System.out.println("lifetimeCount="+c.getInt(0));
                }
            } finally {db.endTransaction();}
        } finally {db.shutdown();}
    }
}
