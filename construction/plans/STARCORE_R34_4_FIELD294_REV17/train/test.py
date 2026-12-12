"""W06 numerical regression: host JDK, production snippets and a deterministic MLP fixture only."""
from pathlib import Path
import argparse,hashlib,json,re,sqlite3,subprocess,tempfile

PKG='com.ethk3.novaonepro'
PREFIX='package '+PKG+';\n'
IMPORTS=PREFIX+'import java.util.*;import java.io.*;import java.security.*;import java.nio.*;import java.nio.charset.StandardCharsets;import '+PKG+'.CandidateCompilerR952.*;\n'
def require(ok,why):
    if not ok: raise AssertionError(why)

def freeze_query(raw):
    body=raw.split('String sql="SELECT a.model_payload',1)[1].split(';',1)[0]
    query='SELECT a.model_payload'+''.join(re.findall(r'([^"]*)"(?=\s*(?:\+|$))',body))
    db=sqlite3.connect(':memory:')
    try:
        db.executescript('''
        CREATE TABLE r952_artifact(model_payload,payload_hash,development_receipt_hash,validation_hash,development_sample_n,validation_sample_n,validation_pass,training_kind,artifact_hash,candidate_id);
        CREATE TABLE research_development_receipt_v2(receipt_json,validation_json,artifact_hash,receipt_hash,validation_hash,protocol_hash);
        CREATE TABLE research_training_protocol_v2(input_hash,feature_manifest_hash,validation_last,train_n,validation_n,ast_hash,model_kind,protocol_hash,validation_first,candidate_id,seed,protocol_json);
        CREATE TABLE r952_candidate(ast,structural_hash,state,candidate_id);
        CREATE TABLE r952_learning_cursor(trained_until_issue,artifact_hash,consumer_id);
        INSERT INTO r952_artifact VALUES(1,1,'receipt','validation',300,120,1,'DEVELOPMENT_AST3','art','cand');
        INSERT INTO research_development_receipt_v2 VALUES(1,1,'art','receipt','validation','prot');
        INSERT INTO research_training_protocol_v2 VALUES('input','manifest',441,300,120,1,1,'prot',322,'cand',-4321454332234,'{}');
        INSERT INTO r952_candidate VALUES(1,1,'OK','cand');
        INSERT INTO r952_learning_cursor VALUES(441,'art','R952:cand');
        ''')
        def read():return db.execute(query,('art','cand','prot','input')).fetchone()
        row=read(); require(len(row)==26 and row[24:]==(-4321454332234,'{}'),'freeze SQL binding')
        db.execute("update research_training_protocol_v2 set protocol_json=zeroblob(65537)")
        require(read()[25] is None,'oversized protocol loaded')
        return len(row)
    finally:db.close()

def main(root):
    j=root/'app/src/main/java/com/ethk3/novaonepro'
    def source(name):
        p=j/(name+'.java')
        return (p if p.exists() else j/'r952'/(name+'.java')).read_text()
    def lines(name,a,b):
        return '\n'.join(source(name).splitlines()[a-1:b])+'\n'
    def between(t,x,y):
        return t[t.index(x):t.index(y,t.index(x))]
    dev,roll=map(source,['DevelopmentProductionCP12','RollingLearnerR343'])
    v2='class SeedPlan {' in dev
    if v2:
        definitions=between(dev,'static final String DEV_V2=', 'public static final class PreparedProtocol')
        write_dev=between(dev,'SeedPlan initial=new SeedPlan(', 'p.put("inputHash",inputHash)')
        write_roll=between(roll,'DevelopmentProductionCP12.SeedPlan initial=', 'p.put("header",h.canonical);')
        require('verifySeedPlan(p.json,ast,p.trainN,p.seed,false)' in dev and 'verifySeedPlan(protocol,ast,v.trainN,v.seed,true)' in roll,'read-back checks missing')
        require('verifySeedPlan(protocol,ast,v.trainN,v.seed,true)' in source('RollingFrozenPublisherR343') and 'DevelopmentProductionCP12.verifySeedPlan(protocol,ast,(int)trainN,model.modern().seed,false)' in source('FrozenCandidateAdapterR958'),'freeze checks missing')
        sqlcols=freeze_query(source('FrozenCandidateAdapterR958'))
    else:
        definitions=''
        write_dev=between(dev,'String framed=actionId','p.put("inputHash",inputHash)')
        write_roll=between(roll,'long seed=ByteBuffer.wrap(DevelopmentProductionCP12.hexBytes(version))','final DevelopmentInputCP9.Split split;')+'Map<String,Object> p=new TreeMap<>();p.put("revision","R343_ROLLING_DEV_1");'
        sqlcols=24
    version=between(roll,'String version=V51ChecksumEngine.sha256("R343_ROLLING_VERSION',';')+';'
    common='''p.put("astHash",ast.structuralHash);p.put("manifestHash",ast.graphSpec.manifest.hash);
       p.put("seed",seed);p.put("trainFirst",decoded.issue(split.trainFirst));p.put("trainLast",decoded.issue(split.trainEnd-1));
       p.put("validationFirst",decoded.issue(split.validationFirst));p.put("validationLast",decoded.issue(split.validationEnd-1));
       p.put("inputHash",encoded.inputHash);return StrictCanonicalJson.readContextObject(StrictCanonicalJson.writeContext(p));'''
    methods='\n'.join(x for x in dev.splitlines() if any(s in x for s in ['static byte[] hexBytes(','static String str(Map<','static void need(boolean ok,']))
    fixture=r'''
class FeatureManifestR952 {int inputDimension=2;List<String> orderedFeatureIds=List.of("n0");String hash="a".repeat(64);}
class TrainingCodeIdentityR964 {static String SHA256="b".repeat(64);}
class DevelopmentProductionCP12 {
__DEFS__
 static Map<String,Object> make(boolean rolling,CandidateAstR952 ast,List<Models.Draw> history,DevelopmentInputCP9.Header header,DevelopmentInputCP9.Input decoded,DevelopmentInputCP9.Receipt encoded){
   var split=decoded.split(20);int trainFirst=split.trainFirst,trainEnd=split.trainEnd,trainN=split.trainN;
   String inputHash=encoded.inputHash,actionId="1".repeat(64);
   if(rolling){
     String[] identity={actionId,"",ast.structuralHash,""};String cutoff=decoded.issue(split.validationEnd-1);
     __VERSION__
     __ROLL__
     p.put("trainN",trainN);p.put("versionId",version);
     __COMMON__
   }
   long seed;
   __DEV__
   __COMMON__
 }
}
class Test {
 static String h="0".repeat(64);
 static List<Models.Draw> rows(int swap){
   List<Models.Draw> list=new ArrayList<>();
   for(int i=1;i<=441;i++){
     Models.Draw r=new Models.Draw();r.openTime=1767225600000L+i*60000L;
     r.issue=String.format(Locale.ROOT,"20260101%04d",i);
     for(int k=0;k<10;k++)r.numbers[k]=1+(k+i)%10;
     if(i==swap){int x=r.numbers[0];r.numbers[0]=r.numbers[1];r.numbers[1]=x;}
     list.add(r);
   }
   return list;
 }
 static double[] weights(DevelopmentTrainerCP9.State state)throws Exception{
    var field=DevelopmentTrainerCP9.State.class.getDeclaredField("weights");field.setAccessible(true);
    return ((double[])field.get(state)).clone();
 }
 static String hash(double[] a)throws Exception{
   ByteBuffer b=ByteBuffer.allocate(8*a.length);for(double n:a)b.putDouble(n);
   return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.array()));
 }
 static class Result {long seed,steps;String input,protocol;double[] initial,pre;byte[] checkpoint;DevelopmentTrainerCP9.Dataset data;}
 static void reject(Runnable action){
   try{action.run();}catch(IllegalArgumentException expected){return;}
   throw new AssertionError("invalid data accepted");
 }
 static Result run(boolean rolling,int swap)throws Exception{
   List<Models.Draw> draws=rows(swap);
   String header="{\"bindings\":[],\"build\":\"probe\",\"game\":\"PK10\",\"revision\":\"SCDEV1\",\"scheduleRevision\":\"TARGET_ISSUE_RESOLVER_R980\",\"sourceManifestHash\":\""+h+"\"}";
   var head=new DevelopmentInputCP9.Header(header);var raw=new ByteArrayOutputStream();
   var rec=DevelopmentInputCP9.write(raw,head,draws);var ast=new CandidateAstR952();
   try(var decoded=DevelopmentInputCP9.read(new ByteArrayInputStream(raw.toByteArray()),rec.byteCount,rec.inputHash,head,new MemoryBudgetCP4(4L<<20))){
     var sp=decoded.split(20);var p=DevelopmentProductionCP12.make(rolling,ast,draws,head,decoded,rec);
     Result result=new Result();result.input=rec.inputHash;result.seed=(Long)p.get("seed");
     result.protocol=V51ChecksumEngine.sha256(StrictCanonicalJson.writeContext(p));
     __CHECK__
     ModelKind kind=ModelKind.MLP_D32_16_10;int[] ei={};double[] ed={};
     Modern m=new Modern(kind,CandidateAstR952.Family.NEURAL,2,1,0,sp.trainN,result.seed,draws.get(440).issue,h,h,h,h,
       new double[1],new double[]{1},new double[Modern.expectedWeights(kind,2,1,0)],ei,ed,ei,ei,ed,List.of());
     List<DevelopmentTrainerCP9.Row> a=new ArrayList<>();
     for(int i=sp.trainFirst;i<draws.size();i++)if(i!=sp.embargo){
       a.add(new DevelopmentTrainerCP9.Row(decoded.issue(i),h,new double[]{decoded.actual(i-1,1)},new boolean[]{true},decoded.actual(i,1)));
     }
     var d=result.data=new DevelopmentTrainerCP9.Dataset(m,result.protocol,rec.inputHash,List.of("n0"),List.of("REJECT"),a,sp.trainN);
     var s=DevelopmentTrainerCP9.start(d);
     while(s.phase()!=DevelopmentTrainerCP9.Phase.TRAIN)DevelopmentTrainerCP9.step(d,s);
     result.initial=weights(s);
     __HASH__
     while(s.phase()!=DevelopmentTrainerCP9.Phase.VALIDATE)DevelopmentTrainerCP9.step(d,s);
     result.pre=weights(s);result.steps=s.optimizerSteps();
     result.checkpoint=DevelopmentTrainerCP9.checkpoint(d,s);var restarted=DevelopmentTrainerCP9.restore(d,result.checkpoint);
     __OLD_CHECKPOINT__
     while(!s.complete())DevelopmentTrainerCP9.step(d,s);
     while(!restarted.complete())DevelopmentTrainerCP9.step(d,restarted);
     if(!Arrays.equals(DevelopmentTrainerCP9.checkpoint(d,s),DevelopmentTrainerCP9.checkpoint(d,restarted)))throw new AssertionError("restart");
     return result;
   }
 }
 static int diff(double[] a,double[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
 public static void main(String[] args)throws Exception{
   Result prior=null;
   for(boolean rolling:new boolean[]{false,true}){
     Result a=run(rolling,0),b=run(rolling,441),c=run(rolling,160),d=run(rolling,322);
     for(Result changed:new Result[]{b,c,d}){
       if(a.input.equals(changed.input)||a.protocol.equals(changed.protocol))throw new AssertionError("evidence hash unchanged");
       reject(()->DevelopmentTrainerCP9.restore(changed.data,a.checkpoint));
     }
     if(prior!=null){final Result old=prior;reject(()->DevelopmentTrainerCP9.restore(a.data,old.checkpoint));}
     prior=a;
     System.out.println((rolling?"rolling":"development")+"="+Arrays.toString(new Object[]{
          a.seed!=b.seed,diff(a.initial,b.initial),diff(a.pre,b.pre),diff(a.initial,d.initial),diff(a.pre,d.pre),diff(a.initial,c.initial),diff(a.pre,c.pre),a.steps}));
   }
 }
}
'''
    check=r'''
     DevelopmentProductionCP12.verifySeedPlan(p,ast,sp.trainN,result.seed,rolling);
     DevelopmentProductionCP12.verifySeedRange(p,decoded,sp);
     reject(()->DevelopmentProductionCP12.verifySeedPlan(p,ast,sp.trainN,result.seed+1,rolling));
     reject(()->DevelopmentProductionCP12.verifySeedPlan(p,ast,sp.trainN,result.seed,!rolling));
     for(String key:List.of("seedPlanHash","initialWeightsHash","seedRule","seedRepeat","trainFirst","trainLast","trainN","revision")){
       Map<String,Object> bad=new TreeMap<>(p);bad.remove(key);
       reject(()->DevelopmentProductionCP12.verifySeedPlan(bad,ast,sp.trainN,result.seed,rolling));
     }
     var old=new TreeMap<>(p);old.put("revision",rolling?"R343_ROLLING_DEV_1":"CP12_TRAIN_PROTOCOL_1");
     reject(()->DevelopmentProductionCP12.verifySeedPlan(old,ast,sp.trainN,result.seed,rolling));
     for(String field:List.of("seedRule","seedRepeat","seedPlanHash","initialWeightsHash"))old.remove(field);
     old.put("seed",-55L);
     DevelopmentProductionCP12.verifySeedPlan(old,ast,sp.trainN,-55L,rolling);
     var changed=new TreeMap<>(p);changed.put("trainFirst",p.get("trainLast"));
     reject(()->DevelopmentProductionCP12.verifySeedRange(changed,decoded,sp));
     old.put("seed",result.seed);
     var shifted=new DevelopmentProductionCP12.SeedPlan(ast,"202601010022","202601010321",300);
     if(shifted.seed==result.seed)throw new AssertionError("different interval aliased");
'''
    fixture=fixture.replace('__DEFS__',definitions+methods).replace('__CHECK__',check if v2 else '').replace('__HASH__','if(!hash(result.initial).equals(p.get("initialWeightsHash")))throw new AssertionError("weights hash");' if v2 else '')
    fixture=fixture.replace('__OLD_CHECKPOINT__', """
     String oldProtocol=V51ChecksumEngine.sha256(StrictCanonicalJson.writeContext(old));
     var oldData=new DevelopmentTrainerCP9.Dataset(m,oldProtocol,rec.inputHash,List.of("n0"),List.of("REJECT"),a,sp.trainN);
     byte[] prior=DevelopmentTrainerCP9.checkpoint(oldData,DevelopmentTrainerCP9.start(oldData));
     DevelopmentTrainerCP9.restore(oldData,prior);
     reject(()->DevelopmentTrainerCP9.restore(d,prior));
     reject(()->DevelopmentTrainerCP9.restore(oldData,result.checkpoint));
    """ if v2 else '')
    fixture=fixture.replace('__DEV__',write_dev).replace('__ROLL__',write_roll).replace('__VERSION__',version).replace('__COMMON__',common)
    with tempfile.TemporaryDirectory() as tmp:
        def put(name,code):(Path(tmp)/(name+'.java')).write_text(code,encoding='utf8')
        put('V51ChecksumEngine',lines('V51ChecksumEngine',1,32)+'}')
        for name in ['V50Enums','TargetIssueResolver','DevelopmentInputCP9','StrictCanonicalJson','MemoryBudgetCP4']:
            put(name,source(name).replace('package '+PKG+'.r952;',PREFIX))
        put('Models',PREFIX+'class Models{'+between(source('Models'),'    public static final class Draw {','        public void normalizeDirty()')+'}} class AppConfig{static String LOTTERY_CODE,API_LINE_PRIMARY;static int NUMBER_COUNT=10;static boolean isValidNumber(int n){return n>=1&&n<=10;}} class DatabaseCoordinator{static String GAME_CODE;}')
        ast='''int position=1;String structuralHash="2".repeat(64);GraphSpec graphSpec=new GraphSpec();
          static class GraphSpec{ModelKind modelKind=ModelKind.MLP_D32_16_10; FeatureManifestR952 manifest=new FeatureManifestR952();List<ExpertRef> experts=List.of();}'''
        put('CandidateAstR952',IMPORTS+'class CandidateAstR952{'+ast+lines('CandidateAstR952',14,15)+lines('CandidateAstR952',59,71)+lines('CandidateAstR952',166,172)+'}')
        put('CandidateCompilerR952',IMPORTS+'class CandidateCompilerR952{'+''.join(lines('CandidateCompilerR952',a,b) for a,b in [(74,159),(167,176),(232,317),(495,501)]))
        trainer=source('DevelopmentTrainerCP9').replace('package '+PKG+'.r952;',PREFIX).replace(PKG+'.r952.CandidateCompilerR952',PKG+'.CandidateCompilerR952')
        put('DevelopmentTrainerCP9',re.sub('    public static Model finish\\(.*','',trainer))
        put('Test',IMPORTS+fixture)
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-nowarn','-d',tmp,*sorted(Path(tmp).glob('*.java'))],check=True)
        data=subprocess.check_output(['java','-cp',tmp,PKG+'.Test'],text=True)
    pairs={k:json.loads(v)for k,v in (line.split('=',1)for line in data.splitlines())}
    valid=v2 and len(pairs)==2 and all(v[:6]==[False,0,0,0,0,0] and v[6]>0 and v[7]==10 for v in pairs.values())
    print(json.dumps(dict(fixture='SCDEV1 441, paired MLP, host-only, zero formal support',version2=v2,freezeProjectionColumns=sqlcols,
        columns=['validationLastChangesSeed','initDiffLast','preValidationDiffLast','initDiffFirst','preValidationDiffFirst','initDiffTrain','preValidationDiffTrain','steps'],restartReplays=8,results=pairs,passed=valid),sort_keys=True))
    if not valid:raise SystemExit(1)
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',type=Path,required=True)
    main(parser.parse_args().source)
