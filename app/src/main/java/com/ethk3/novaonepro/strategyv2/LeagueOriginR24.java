package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import com.ethk3.novaonepro.FrozenTradeR24;
import static com.ethk3.novaonepro.FrozenTradeR24.*;

/** Small, write-once copy of the precise pre-draw SU2 forecast. Reading it in
 * the future does not require a pending draw or a current league membership. */
public final class LeagueOriginR24 {
    private LeagueOriginR24(){}
    private static String hex(byte[] data){
        StringBuilder b=new StringBuilder(data.length*2);
        for(byte x:data)b.append(Character.forDigit((x>>>4)&15,16)).append(Character.forDigit(x&15,16));
        return b.toString();
    }
    public static Map<String,Object> freeze(SQLiteDatabase db,String genome,String target,String commitment){
        var f=Su2OriginalR24.read(db,genome,TargetIssueResolver.sequenceOrdinalSU1(target));
        if(f==null||f.reason!=null||!f.pending||!f.prediction.action.act||!f.commitment.equals(commitment))
            throw new IllegalStateException("R24_LEAGUE_ORIGINAL");
        var p=f.prediction;
        Map<String,Object> o=new TreeMap<>();
        o.put("lane",p.lane);o.put("policy",p.policy);o.put("seq",p.target);o.put("through",p.through);
        o.put("checkpoint",p.checkpoint);o.put("state",p.state);o.put("source",p.source);o.put("generation",p.generation);
        o.put("frozen",f.frozen);o.put("deadline",p.deadline);o.put("step",p.action.t);
        o.put("position",p.action.position);o.put("mask",p.action.mask);
        o.put("score",Double.toHexString(p.action.gscore));o.put("raw",Double.toHexString(p.action.phat));
        o.put("table",hex(p.table));o.put("commitment",f.commitment);
        return o;
    }

    static byte[] bytes(String hex,int length){
        check(hex.length()==length*2,"TYPED_BYTES");
        byte[] out=new byte[length];
        for(int i=0;i<length;i++){
            int a=Character.digit(hex.charAt(2*i),16),b=Character.digit(hex.charAt(2*i+1),16);
            check(a>=0&&b>=0,"TYPED_BYTES");
            out[i]=(byte)((a<<4)|b);
        }
        return out;
    }
    // The exact same test applies before selection and after a later revocation.
    static void certificate(Map<String,Object> c){
        String genome=text(c,"genome_key"),canonical=text(c,"canonical_text"),program=text(c,"program_hash");
        long from=integer(c,"window_start"),to=integer(c,"window_end"),look=integer(c,"look");
        long issued=integer(c,"issued_at"),expires=integer(c,"expires_at");
        String evidence=text(c,"evidence_digest");
        check(QualificationWindowR26.PROTOCOL.equals(c.get("protocol"))&&CurrentPolicyR26.matches(canonical,genome)
                &&program.equals(HashingSU1.text(canonical))&&issued>0&&expires-issued==86400000L
                &&from>=0&&to-from==QualificationWindowR26.LENGTH&&look>0&&evidence.matches("[a-f0-9]{64}")
                &&text(c,"certificate_id").equals(HashingSU1.fields("R26_CERTIFICATE_V3",genome,program,Long.toString(from),
                    Long.toString(to),Long.toString(look),evidence)),"SU2_CERTIFICATE_ORIGINAL");
        int acts=Math.toIntExact(integer(c,"acts")),hits=Math.toIntExact(integer(c,"hits"));
        double alpha=value(c,"alpha"),lower=value(c,"lower_bound"),coverage=value(c,"coverage");
        check(acts>=600&&acts<=QualificationWindowR26.LENGTH&&hits<=acts&&hits/(double)acts>=.35
                &&alpha>0&&alpha<1&&Double.compare(lower,SelectiveEvidenceSU2.hoeffdingLower(hits,acts,alpha))==0&&lower>.30
                &&coverage>=.15&&Double.compare(coverage,acts/(double)QualificationWindowR26.LENGTH)==0
                &&value(c,"worst_block")>=.28&&value(c,"paired_lower")>=-.01&&value(c,"ece")>=0
                &&value(c,"ece")<=.04,"SU2_GATE_EVIDENCE");
        value(c,"calibration_a");value(c,"calibration_b");
    }

    @SuppressWarnings("unchecked")
    public static void verify(FrozenTradeR24 t){
        Map<String,Object> c=child(t.cert,"record"),o=child(t.facts,"forecast"),choice=child(t.facts,"choice");
        certificate(c);
        String genome=text(c,"genome_key");
        check(t.candidate.equals(CertificateSU2.PREFIX+genome)&&t.model.equals(t.structure)
                &&t.model.equals(c.get("program_hash"))&&t.certificate.equals(c.get("certificate_id"))
                &&t.evidence.equals(c.get("evidence_digest"))&&t.issued==integer(c,"issued_at")
                &&t.expires==integer(c,"expires_at")&&integer(c,"window_end")<=t.seq,"SU2_CERTIFICATE_ORIGINAL");
        long frozen=integer(o,"frozen");
        String member=text(choice,"member_id");
        check(integer(choice,"from_sequence")<=t.seq&&integer(choice,"chosen_at")<=t.authorized
                &&(member.equals("SU2:"+genome)||member.equals("XI_INCUMBENT:"+genome))
                &&member.startsWith("XI_INCUMBENT:")==Su2OriginalR24.INCUMBENT.equals(o.get("lane")),"SU2_LEAGUE_CHOICE");
        double raw=value(o,"raw");
        var d=new ModelLiveSU2.Decision(integer(o,"step"),t.position,t.mask,true,value(o,"score"),raw);
        var p=new Su2OriginalR24.Prediction(text(o,"lane"),genome,t.seq,integer(o,"through"),text(o,"checkpoint"),
                text(o,"state"),text(o,"source"),integer(o,"generation"),t.deadline,d,bytes(text(o,"table"),400));
        String seal=p.seal(frozen);
        check(p.complete()&&genome.equals(o.get("policy"))&&integer(o,"seq")==t.seq&&integer(o,"position")==t.position
                &&integer(o,"mask")==t.mask&&integer(o,"deadline")==t.deadline&&frozen>=t.issued&&frozen<=t.authorized
                &&seal.equals(o.get("commitment")),"SU2_ORIGINAL_FORECAST");
        try{p.table();}catch(java.io.IOException invalid){throw new IllegalArgumentException("SU2_TABLE",invalid);}
        double a=value(c,"calibration_a"),b=value(c,"calibration_b"),quantized=EvidenceBlockR26.quantized(raw);
        double shown=new SelectiveCalibrationSU2.Platt(a,b).apply(quantized);
        check(Double.compare(t.probability,shown)==0&&t.calibration.equals(HashingSU1.fields("SU2_PLATT_R24_1",seal,
                t.certificate,t.model,key(a),key(b),Long.toString(t.issued),Long.toString(t.expires),key(raw),key(quantized),
                key(shown))),"SU2_CALIBRATION");
        Map<String,Object> recipe=(Map<String,Object>)JsonR27.parse(t.recipe);
        check(MainlineAdapterSU2.CONTRACT.equals(t.selector)&&t.selector.equals(recipe.get("contract"))
                &&genome.equals(recipe.get("genome"))&&t.target.equals(recipe.get("target"))&&t.certificate.equals(recipe.get("certificate"))
                &&t.model.equals(recipe.get("program"))&&t.position==integer(recipe,"position")&&t.mask==integer(recipe,"mask")
                &&seal.equals(recipe.get("original"))&&t.calibration.equals(recipe.get("calibration")),"SU2_FROZEN_RECIPE");
    }
    private static String key(double d){return Double.toHexString(d==0?0.0:d);}
}
