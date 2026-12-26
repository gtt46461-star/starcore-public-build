package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.Map;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.need;

/** One random stream for a predeclared ablation pair. The control really
 * loses the removed feature and its presence bit. The shape-specific initial
 * weights are still independently derived, stored and verified. */
final class FactorSeedR35 {
    static final String RULE="CP9_SPLITMIX_FACTOR_PAIR_R35";
    private static final String FIELD="pairedFactorGraphsR35";
    final String graphs;
    private FactorSeedR35(String value,CandidateAstR952 ast){
        need(value!=null&&value.matches("[0-9a-f]{64}:[0-9a-f]{64}")
                &&ast.family==CandidateAstR952.Family.LINEAR
                &&ast.graphSpec.modelKind==CandidateCompilerR952.ModelKind.SOFTMAX_LINEAR,"R35_FACTOR_FORMAT");
        String a=value.substring(0,64),b=value.substring(65);
        need(!a.equals(b)&&(ast.structuralHash.equals(a)||ast.structuralHash.equals(b)),"R35_FACTOR_MEMBER");
        graphs=value;
    }
    static FactorSeedR35 original(SQLiteDatabase db,String candidate,String action,CandidateAstR952 ast){
        if(!candidate.startsWith("CP12-FACTOR-"))return null;
        need(candidate.equals("CP12-FACTOR-"+ast.structuralHash.substring(0,24)),"R35_FACTOR_NAME");
        int pair;
        try(Cursor r=db.rawQuery("SELECT pair FROM "+FactorStudyR24.source(db)
                +" WHERE candidate=? AND action_id=?",new String[]{candidate,action})){
            need(r.moveToFirst(),"R35_FACTOR_PAIR_ABSENT");pair=r.getInt(0);
            need(!r.moveToNext(),"R35_FACTOR_AMBIGUOUS");
        }
        String all=FactorStudyR24.table(pair);
        String sql="SELECT a.pair,a.ast_hash,b.ast_hash,g.digest FROM "+all+" a"
                +" JOIN "+all+" b ON b.pair=a.pair AND b.side=1 AND b.position=a.position"
                +" AND b.digit=a.digit AND b.source=a.source JOIN "+FactorFrontierR24.GROUP+" g"
                +" ON g.pair=a.pair AND g.control=a.proof AND g.variant=b.proof AND g.position=a.position"
                +" AND g.last_issue=a.source WHERE a.side=0 AND a.pair=? AND ((a.candidate=? AND a.action_id=? AND a.ast=?)"
                +" OR (b.candidate=? AND b.action_id=? AND b.ast=?))";
        try(Cursor c=db.rawQuery(sql,new String[]{""+pair,candidate,action,ast.canonical,candidate,action,ast.canonical})){
            need(c.moveToFirst(),"R35_FACTOR_PAIR_ABSENT");
            need(FactorFrontierR24.registered(db,c.getInt(0),null).digest.equals(c.getString(3)),"R35_FACTOR_REGISTRATION");
            FactorSeedR35 result=new FactorSeedR35(c.getString(1)+":"+c.getString(2),ast);
            need(!c.moveToNext(),"R35_FACTOR_AMBIGUOUS");
            return result;
        }
    }
    // A matched calendar alone does not prove that the two optimizers saw
    // the same examples, budget and random stream. Only an original,
    // complete protocol can supply a comparison or a downstream hint.
    static void requireMatched(SQLiteDatabase db,int pair){
        String sql="SELECT p.protocol_json,p.protocol_hash,p.train_n,p.seed,f.ast,f.action_id,f.candidate,"
                +"p.input_hash,p.train_first,p.train_last,p.embargo_issue,p.validation_first,p.validation_last"
                +" FROM "+FactorStudyR24.table(pair)+" f JOIN research_training_protocol_v2 p ON p.protocol_hash=f.protocol"
                +" AND p.candidate_id=f.candidate AND p.ast_hash=f.ast_hash AND p.input_hash=f.input"
                +" WHERE f.pair=? AND f.state='REGISTERED' AND p.validation_n=120 ORDER BY f.side";
        try(Cursor c=db.rawQuery(sql,new String[]{""+pair})){
            String[] prior=null;
            for(int i=0;i<2;i++){
                need(c.moveToNext(),"R35_FACTOR_NO_PROTOCOL");
                String raw=c.getString(0);
                need(V51ChecksumEngine.sha256(raw).equals(c.getString(1)),"R35_FACTOR_PROTOCOL_HASH");
                Map<String,Object> body=StrictCanonicalJson.readContextObject(raw);
                CandidateAstR952 ast=CandidateAstR952.parse(c.getString(4));
                DevelopmentProductionCP12.verifySeedPlan(body,ast,c.getInt(2),c.getLong(3),false);
                FactorSeedR35 seed=replay(body,ast,false);
                need(seed!=null,"R35_FACTOR_OLD_UNPAIRED");
                seed.check(original(db,c.getString(6),c.getString(5),ast));
                String[] keys={"inputHash","trainFirst","trainLast","embargoIssue","validationFirst","validationLast"};
                String[] values=new String[keys.length+4];
                for(int j=0;j<keys.length;j++){
                    values[j]=c.getString(j+7);
                    need(values[j].equals(body.get(keys[j])),"R35_FACTOR_WINDOW");
                }
                values[6]=String.valueOf(c.getLong(3));values[7]=String.valueOf(c.getInt(2));
                need(body.get("batch")!=null&&body.get("optimizer")!=null,"R35_FACTOR_BUDGET");
                values[8]=body.get("batch").toString();values[9]=body.get("optimizer").toString();
                if(prior!=null)need(java.util.Arrays.equals(prior,values),"R35_FACTOR_DIFFERENT_BUDGET");
                prior=values;
            }
            need(!c.moveToNext(),"R35_FACTOR_AMBIGUOUS");
        }
    }

    String plan(int position,String first,String last,int n){
        return V51ChecksumEngine.sha256(RULE+"|PK10|REP=0|"+graphs+'|'+position+'|'+first+'|'+last+'|'+n);
    }
    void bind(Map<String,Object> p){p.put(FIELD,graphs);}
    static FactorSeedR35 replay(Map<String,Object> p,CandidateAstR952 ast,boolean rolling){
        if(!RULE.equals(p.get("seedRule"))){
            need(!p.containsKey(FIELD),"R35_FACTOR_MIXED_ABI");return null;
        }
        need(!rolling&&p.get(FIELD) instanceof String,"R35_FACTOR_SEED_PROTOCOL");
        return new FactorSeedR35((String)p.get(FIELD),ast);
    }
    void check(FactorSeedR35 original){
        need(original!=null&&graphs.equals(original.graphs),"R35_FACTOR_GRAPH_SUBSTITUTION");
    }
}
