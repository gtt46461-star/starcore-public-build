package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;

/** The ABI worker owns the golden replay. No evaluation on the live thread.
 * Bind its actual current-build result before selection and again at readback. */
final class SemanticReceiptR24 {
    static final String KEY="semanticReceiptR24";
    private static final int BYTES=512*3*Integer.BYTES;
    private SemanticReceiptR24(){}

    static String read(SQLiteDatabase db,String policy,String operator,long at){
        try(Cursor c=db.rawQuery("SELECT fingerprint,operator_abi,rows_blob,computed_at "+
                "FROM r27_semantic_fingerprint WHERE policy_hash=? AND build=? "+
                "AND typeof(rows_blob)='blob' AND length(rows_blob)="+BYTES+
                " AND length(fingerprint)=64 AND length(operator_abi)=64 LIMIT 2",
                new String[]{policy,BuildConfig.SOURCE_COMMIT_R26})){
            if(!c.moveToFirst())return null;
            String digest=c.getString(0),abi=c.getString(1);
            long created=c.getLong(3);
            if(!digest.matches("[0-9a-f]{64}")||!abi.matches("[0-9a-f]{64}")||
                    operator!=null&&!operator.equals(abi)||c.getType(3)!=Cursor.FIELD_TYPE_INTEGER||
                    created<=0||created>at)return null;
            byte[] raw=c.getBlob(2);
            if(raw.length!=BYTES||c.moveToNext())return null;
            return StatsR27.sha256("R24_GOLDEN_1|"+SemanticAbiR27.GOLDEN_SHA256+"|"+
                    BuildConfig.SOURCE_COMMIT_R26+"|"+policy+"|"+digest+"|"+abi+"|"+
                    StatsR27.sha256(raw)+"|"+created);
        }
    }

    static boolean matches(SQLiteDatabase db,String policy,Object sealed,long at){
        return sealed instanceof String&&sealed.equals(read(db,policy,null,at));
    }
}
