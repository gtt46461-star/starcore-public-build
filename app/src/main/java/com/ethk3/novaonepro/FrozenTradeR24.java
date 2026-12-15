package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.util.Map;
import static com.ethk3.novaonepro.OriginBodyR24.*;

/** Read-only evidence from one exact receipt. This value cannot be passed to
 * any production authorization API or reconstructed as a live Proof. */
public final class FrozenTradeR24 {
    public final String base,target,candidate,structure,certificate,model,selector,calibration,scope,bundle,
            evidence,recipe,action,proof,history,authorization,version,grant,record;
    public final long captured,deadline,mono,issued,expires,authorized,committed,trade,generation,seq;
    public final int position,n1,n2,n3,mask;
    public final double probability;
    public final Map<String,Object> fields,cert,consent,facts;
    public final RealConsentR24.Route route;
    public static void check(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException(reason);
    }
    public static String text(Map<String,Object> m,String key){return string(m,key);}
    public static long integer(Map<String,Object> m,String key){return number(m,key);}
    public static double value(Map<String,Object> m,String key){return real(m,key);}
    public static Map<String,Object> child(Map<String,Object> m,String key){return map(m.get(key));}
    FrozenTradeR24(Map<String,Object> body,Map<String,Object> asset,long id,String canonical,long at){
        fields=body;cert=asset;trade=id;record=canonical;committed=at;
        consent=child(body,"consent");facts=child(body,"facts");
        base=string(body,"base");target=string(body,"target");candidate=string(body,"candidate");
        route=RealConsentR24.route(candidate);
        structure=string(body,"structure");certificate=string(body,"certificate");model=string(body,"model");
        selector=string(body,"selector");calibration=string(body,"calibration");scope=string(body,"scope");
        bundle=string(body,"bundle");evidence=string(body,"evidence");recipe=string(body,"recipe");
        action=string(body,"action");proof=string(body,"proof");history=string(body,"history");
        version=string(body,"version");grant=string(consent,"grant_id");generation=number(consent,"generation");
        authorization=string(body,"authorization");authorized=V51AuthorizationCore.authorizationTime(authorization);
        captured=number(body,"captured");deadline=number(body,"deadline");mono=number(body,"mono");
        issued=number(cert,"issued");expires=number(cert,"expires");
        position=Math.toIntExact(number(body,"position"));n1=Math.toIntExact(number(body,"n1"));
        n2=Math.toIntExact(number(body,"n2"));n3=Math.toIntExact(number(body,"n3"));
        mask=AppConfig.buildK3Mask(n1,n2,n3);probability=real(body,"probability");
        seq=TargetIssueResolver.sequenceOrdinalSU1(target);
    }
    String expectedProof(){
        return V51ChecksumEngine.sha256(CertifiedPredictionR974.LANE+'|'+candidate+'|'+structure+'|'+certificate+'|'+evidence+
                '|'+model+'|'+base+'|'+target+'|'+bundle+'|'+history+'|'+V51ChecksumEngine.sha256(recipe)+'|'+action+
                '|'+captured+'|'+deadline+'|'+mono+'|'+calibration+'|'+selector+'|'+scope+'|'+Double.toHexString(probability));
    }
    void checkScope(){
        check(route!=null&&"R24_EXACT_V1".equals(fields.get("format"))&&"R24_CERTIFICATE_V1".equals(cert.get("format"))&&
                route.name().equals(cert.get("protocol"))&&certificate.equals(cert.get("certificate"))&&
                candidate.equals(cert.get("candidate"))&&model.equals(cert.get("model")),"ORIGINAL_IDENTITY");
        check(trade>0&&TargetIssueResolver.exact(base,target).valid&&position>=1&&position<=10&&
                DecisionGateEngine.b12K3(n1,n2,n3)&&CertifiedPredictionR974.validSelectedProbability(probability),"EXACT_ACTION");
        check(issued>0&&issued<=authorized&&captured>0&&captured<=authorized&&authorized<=committed&&committed<deadline&&mono>0&&
                (route==RealConsentR24.Route.R958?expires==0:committed<expires),"EXACT_TIME");
        check(proof.equals(expectedProof())&&scope.equals(CertifiedPredictionR974.exactScopePolicyHash(candidate,structure,model,selector)),
                "EXACT_RECIPE_OR_SCOPE");
        check(V51AuthorizationCore.matchesOriginalR24(authorization,string(fields,"decision"),string(fields,"contract"),
                string(fields,"compiled"),string(fields,"build"),string(fields,"registry")),"OWNER_AUTHORIZATION");
        String roster=string(consent,"roster_hash");
        long frozen=number(consent,"frozen_at");
        var state=RealConsentR24.parse(grant,string(consent,"event_value"));
        check(target.equals(consent.get("target_issue"))&&bundle.equals(consent.get("bundle_hash"))&&
                candidate.equals(consent.get("candidate_id"))&&certificate.equals(consent.get("certificate_hash"))&&
                route.name().equals(consent.get("lane"))&&RealConsentR24.ALLOW.equals(consent.get("decision"))&&
                state.generation==generation&&state.enabled(route)&&state.changed==number(consent,"event_time")&&
                state.changed<captured&&captured<=frozen&&frozen<=authorized&&
                RealConsentR24.digest(target,bundle,route.name(),candidate,certificate,roster,frozen,grant,generation,
                        RealConsentR24.ALLOW).equals(consent.get("receipt")),"ORIGINAL_CONSENT");
    }
}
