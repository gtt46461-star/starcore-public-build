package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;

/** Descriptive frequency is available on inspection builds. Natural evidence
 * requires both the installed production owner at preregistration and actual
 * confirmed provider receipts; an arbitrary FUTURE tag cannot opt in. */
final class NaturalDeploymentR24 {
    static String identity(SQLiteDatabase db,long authorized){
        if(!"release".equals(BuildConfig.BUILD_TYPE)||!AppConfig.PACKAGE_NAME.equals(BuildConfig.APPLICATION_ID))return "";
        String[] names={BuildIdentity.STATE_PACKAGE,BuildIdentity.STATE_STATUS,BuildIdentity.STATE_VERIFIED_AT,
                BuildIdentity.STATE_VERSION_NAME,BuildIdentity.STATE_CODE_FINGERPRINT};
        HashMap<String,String> values=new HashMap<>();
        try(Cursor c=db.rawQuery("SELECT state_key,state_value FROM app_state WHERE state_key IN(?,?,?,?,?)",names)){
            while(c.moveToNext())values.put(c.getString(0),c.getString(1));
        }
        String fingerprint=values.get(names[4]);
        if(!ExposureFeedbackR24.hash(fingerprint)||!BuildConfig.APPLICATION_ID.equals(values.get(names[0]))||
                !BuildConfig.VERSION_NAME.equals(values.get(names[3]))||!BuildIdentity.isBetCompatible(values.get(names[1])))return "";
        long verified;
        try{verified=Long.parseLong(values.get(names[2]));}catch(NumberFormatException unknown){return "";}
        if(verified<=0||verified>authorized)return "";
        return HashingSU1.fields("INSTALLED_PREREGISTRATION_R24",BuildConfig.APPLICATION_ID,BuildConfig.VERSION_NAME,
                BuildConfig.SOURCE_COMMIT_R26,Long.toString(verified),fingerprint);
    }
    static void observe(ExposureRowsR24 reader){
        if(!"release".equals(BuildConfig.BUILD_TYPE)||!AppConfig.PACKAGE_NAME.equals(BuildConfig.APPLICATION_ID))return;
        if(!DeploymentR24.table(reader.db,DbHelper.TABLE_R811_DRAW_CANONICAL)||
                !DeploymentR24.table(reader.db,DbHelper.TABLE_R811_DRAW_PROVENANCE))return;
        try(Cursor c=reader.read("d.issue,d.open_time,d.first_seen_at,d.draw_hash_v2,d.source_line,"+
                "d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,p.provenance_id,p.raw_payload_sha256,"+
                "p.permutation,p.observed_at FROM draws d JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+
                " a ON d.issue=a.target_issue AND a.status='CONFIRMED_CANONICAL_DRAW' AND a.conflict_count=0 AND a.source_count>0 "+
                "AND a.canonical_draw_hash=d.draw_hash_v2 JOIN "+DbHelper.TABLE_R811_DRAW_PROVENANCE+
                " p ON p.parsed_issue=d.issue AND p.source_line=d.source_line AND p.endpoint_id=d.source_line AND p.draw_hash=d.draw_hash_v2 "+
                "AND p.server_open_time=d.open_time AND p.result_code='PARSED_OK' AND p.parser_version='R815_DRAW_CANONICALIZER_V2' "+
                "AND p.observed_at=d.first_seen_at","AND d.dirty=0","d.issue")){
            while(c.moveToNext()){
                ExposureRowsR24.Period r=reader.period(c);
                var active=reader.schedule.active(r.ordinal);
                if(active==null||active.installation.isEmpty())continue;
                long at=c.getLong(1),seen=c.getLong(2);
                String source=c.getString(4),raw=c.getString(16),draw=c.getString(3);
                if(at<=active.at||seen<at||seen-at>=DeploymentR24.MINUTE||seen!=c.getLong(18)||
                        !AppConfig.API_LINE_PRIMARY.equals(source)&&!AppConfig.API_LINE_BACKUP.equals(source)||
                        !ExposureFeedbackR24.hash(raw)||HashingSU1.text("").equals(raw)||!ExposureFeedbackR24.hash(draw))continue;
                Models.Draw d=new Models.Draw();d.issue=r.issue;
                for(int i=0;i<10;i++)d.numbers[i]=c.getInt(i+5);
                String proof=HashingSU1.text("R811_DRAW_PROVENANCE|"+r.issue+'|'+source+'|'+raw+'|'+draw);
                if(!d.isValid()||!d.numbersText().equals(c.getString(17))||!draw.equals(DrawHashR36.sha256V2(d))||
                        !proof.equals(c.getString(15)))continue;
                if(!r.natural.isEmpty()&&!r.natural.equals(proof))r.conflict("SOURCE_AMBIGUOUS");
                r.natural=proof;
            }
        }
    }
    private NaturalDeploymentR24(){}
}
