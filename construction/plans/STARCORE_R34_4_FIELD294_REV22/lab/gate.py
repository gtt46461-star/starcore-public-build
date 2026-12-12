"""Compile the pre-insert branching conditions. Android authority and storage are test doubles."""
from host import *
def run(src):
    def file(n):return (src/J/(n+'.java')).read_text()
    def flags(s,names):
        return '\n'.join(next(x for x in s.splitlines() if 'public static final boolean '+k+' =' in x)for k in names.split())
    a=file('AppConfig');b=file('V51BuildManifest');d=file('DecisionGateEngine');c=file('CertifiedPredictionR974')
    need('String GAME_CODE = ReleaseManifestR926.GAME_CODE;'in b and 'String LOTTERY_CODE = ReleaseManifestR926.GAME_CODE;'in a,'game reference')
    need(d.index('b12Reject(store, compiled)')<d.index('V51CandidateRealGateR915.verifyAuthorized(store, compiled, controlled)'),'branch identity')
    s='package '+PKG+''';
class V51BuildManifest {
 static final String GAME_CODE="sameManifestReference";
'''+flags(b,'ACTIVE_RUNTIME ENGINEERING_COMPLETE LEGACY_RUNTIME_ENABLED SHADOW_ONLY REAL_BET_HARD_DISABLED CANDIDATE_REAL_AUTH_ENABLED REALTIME_PROVEN MODEL_PROVEN')+part(b,'public static boolean mayAuthorizeRealBet(')+'''
}
class AppConfig {
 static final String LOTTERY_CODE=V51BuildManifest.GAME_CODE;
'''+flags(a,'R815_SHADOW_ONLY R815_REAL_BET_HARD_DISABLED R815_MODEL_PROVEN R35_REAL_AUTO_UNLOCK_ENABLED')+'''
}
class V51Enums{
 enum DecisionAction{BET,SHADOW}
 enum Lane{CONTROLLED_PROBE,OTHER}
 enum DomainStatus{PROVEN}
 enum RejectCode{NONE,DATA_INCOMPLETE,MODEL_NOT_PROVEN,FIXED_K3_CONTRACT_FAILED,HISTORY_NOT_POINT_IN_TIME,UNSETTLED_TRADE_EXISTS,DUPLICATE_TRADE,DOMAIN_NOT_PROVEN,PREDICTABILITY_NOT_PROVEN,RANK_UNSTABLE}
}
class V51NumberModelArtifact {static final boolean PROVEN=false;}
class V51ExpertGateArtifact {static final boolean PROVEN=false;}
class V51ActionRankerArtifact {static final boolean PROVEN=false,RANK_ORDER_PASSED=false;}
class V51SelectedCalibrationArtifact {static final boolean PROVEN=false;}
class V51PolicySurfaceArtifact {static final boolean MODEL_GATE_PASSED=false;}
class Models{static class Trade{}}
class DbStore {
 boolean drawn,duplicate,canonical,revoked,build=true;
 String getState(String x,String d){return String.valueOf(build);}
 boolean hasDrawIssue(String x){return drawn;}
 Models.Trade getTradeByTargetIssue(String x){return duplicate?new Models.Trade():null;}
 boolean hasOpenRealTrade(){return false;}
 DbStore readable(){return this;}
}
class BuildIdentity {static String STATE_STATUS="";static boolean isBetCompatible(String x){return Boolean.parseBoolean(x);}}
class V51RankStabilityEngine{static class Result{boolean stable;}}
class V51Models{
 static class SelectedActionEnvelope{Context context=new Context(); PositionAction action=new PositionAction();double selectedHitP=.4; Domain domain; Predictability predictability;}
 static class Domain{V51Enums.DomainStatus status;}
 static class Predictability{boolean qualified;}
 static class PositionAction{int position=1,n1=1,n2=2,n3=3;}
 static class Context{String baseIssue="101",targetIssue="102",historyMaxIssue="101";}
 static class AuthorizedDecision{V51Enums.DecisionAction action;V51Enums.RejectCode rejectCode;SelectedActionEnvelope selected;}
}
class V51AuthorizationCore {static boolean verify(V51Models.AuthorizedDecision a,V51CompiledActionContract c){throw new AssertionError("not invoked");}}
class Policy {boolean realEligible=true; V51Enums.Lane lane=V51Enums.Lane.CONTROLLED_PROBE;}
class V51CompiledActionContract{
 Policy policy=new Policy(); V51Models.SelectedActionEnvelope selected=new V51Models.SelectedActionEnvelope();
 CertifiedPredictionR974.Proof certifiedPrediction=new CertifiedPredictionR974.Proof();
 V51RankStabilityEngine.Result stability;String checksum="a".repeat(64),featureHash="f",stateHash="s",expertHash="e",probabilityHash="p",actionHash="a";
}
class CertifiedPredictionR974{
 static class Proof{boolean matched=true;String candidate="typed",certificate="test",target="102",hash="fixture";long deadlineAt; boolean matches(V51Models.SelectedActionEnvelope a){return matched;}}
 static String LANE="test";
 static boolean hasCanonicalBetR34(DbStore d,String t){return d.canonical;}
 static String verifyCertificate(DbStore d,Proof p){return d.revoked?"REVOKED":"";}
'''+part(c,'static boolean validSelectedProbability(')+part(c,'static V51CandidateRealGateR915.Evaluation evaluate(')+'''
}
class DecisionGateEngine {
'''+part(d,'public static boolean b12K3(')+part(d,'private static V51Enums.RejectCode b12Reject(')+'''
 public static void main(String[] args){
  if(!V51CandidateRealGateR915.releaseBoundary()||AppConfig.R35_REAL_AUTO_UNLOCK_ENABLED)throw new AssertionError("source flags");
  String[] expected={"NONE","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","FIXED_K3_CONTRACT_FAILED","HISTORY_NOT_POINT_IN_TIME","DUPLICATE_TRADE","DUPLICATE_TRADE","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN","MODEL_NOT_PROVEN"};
  System.out.print("[");
  for(int i=0;i<expected.length;i++){
   DbStore d=new DbStore();V51CompiledActionContract x=new V51CompiledActionContract();
   switch(i){
    case 1:x.certifiedPrediction=null;break;
    case 2:d.revoked=true;break;
    case 3:x.selected.action.n2=1;break;
    case 4:x.selected.context.historyMaxIssue="102";break;
    case 5:d.duplicate=true;break;
    case 6:d.canonical=true;break;
    case 7:d.drawn=true;break;
    case 8:x.selected.selectedHitP=Double.NaN;break;
    case 9:x.certifiedPrediction.matched=false;break;
    case 10:x.policy.lane=V51Enums.Lane.OTHER;break;
    case 11:x.featureHash="";break;
    case 12:d=null;break;
    case 13:d.build=false;break;
    case 14:x.policy.realEligible=false;break;
    case 15:x.selected.selectedHitP=1;break;
    case 16:x.selected.selectedHitP=0;break;
    case 17:x.checksum="";break;
   }
   String actual=b12Reject(d,x).name();if(!expected[i].equals(actual))throw new AssertionError(i+" "+actual);
   System.out.print((i==0?"":",")+(char)34+actual+(char)34);
  }System.out.print("]");
 }
}
'''
    with tempfile.TemporaryDirectory()as d:
        root=P(d)
        for n in ['V51ChecksumEngine','V51CandidateRealGateR915']:shutil.copy(src/J/(n+'.java'),root)
        (root/'Branch.java').write_text(s)
        (root/'CertificateSU2.java').write_text('package '+PKG+'.strategyv2; public class CertificateSU2 {public static final String PREFIX="SU2";}')
        (root/'RealAuthoritySU2.java').write_text('package '+PKG+'.strategyv2; public class RealAuthoritySU2{public static boolean allows(Object... a){throw new AssertionError("outside test");}}')
        compile_java(root)
        results=json.loads(sp.check_output(['java','-cp',d,PKG+'.DecisionGateEngine']))
    keys='controlled missingProof revoked duplicateDigit futureInput tradeExists canonicalExists afterDraw NaN proofMismatch legacyLane missingFeatures nullStore buildMismatch ineligible probability1 probability0 missingChecksum'.split()
    return dict(scope='PRECHECK_WITH_TEST_DOUBLES',actualBets=0,results=dict(zip(keys,results,strict=True)))
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),sort_keys=True,indent=2))
