"""Compare the actual V1 calendar guard and read-only Q01/Q05 projections before/after a candidate patch."""
from pathlib import Path as P
import re,json,subprocess,tempfile,argparse,shutil,hashlib
J=P("app/src/main/java/com/ethk3/novaonepro")
V=J/'strategyv2'
D=P(__file__).resolve().parent
files='CertificateGateR27 AssetQualityVerdictR341 GateV2R29 LiveShadowsR27 MainlineFreezeProofR31 StatsR27 SequentialQualificationR27 JsonR27'.split()
faults='ok lag1 lag5 edge low count ordinal old omit stale tamper dup narrow other hit'.split()
def require(x,m):
 if not x:raise ValueError(m)
def java(d,mode):
 def load(n):return (d/V/(n+'.java')).read_text()
 out=d/mode;out.mkdir()
 for f in 'CertificateGateR27 AssetQualityVerdictR341 StatsR27 SequentialQualificationR27 JsonR27'.split():
  (out/(f+'.java')).write_text(load(f))
 v=load('GateV2R29')
 (out/'GateV2R29.java').write_text('package com.ethk3.novaonepro.strategyv2;\nimport java.util.*;\n'+v[v.index('public final class GateV2R29'):v.index('    public static final class Verdict')]+next(k for k in v.splitlines()if ' fin(double' in k)+'}\n')
 app=(d/J/'AppConfig.java').read_text()
 (out/'AppConfig.java').write_text('package com.ethk3.novaonepro;\npublic final class AppConfig {\n'+''.join(re.search(r'public static final double '+k+r' = [^;]+;',app)[0] for k in ['WIN_NET_PROFIT','MISS_LOSS'])+'}\n')
 issue=load('LiveShadowsR27')
 issue=issue[issue.index('List<String> failing = new ArrayList<>(v.failing)'):issue.index('RuntimeR27.AtomPublicationR30 modelPublication=')]
 proof=load('MainlineFreezeProofR31')
 start=proof.index('Map<String,Object> qualification=map(g.get("qualificationBindingR31"));')
 read=proof[proof.index('\n',proof.index('CertificateRevocationR30.blockedPolicy',start)):proof.index('long created;try(Cursor q=',start)]
 (out/'Probe.java').write_text((D/'Probe.java.in').read_text().replace('@READ@',read).replace('@ISSUE@',issue))
 subprocess.run(['javac','-encoding','UTF-8','-proc:none','-d',str(out),*map(str,out.glob('*.java'))],check=True)
 return json.loads(subprocess.check_output(['java','-cp',str(out),'com.ethk3.novaonepro.strategyv2.Probe',*faults]))
def main(a):
 src=a.source.resolve();trial=a.candidate.resolve()
 ids=[V/(n+'.java') for n in files]+[J/'AppConfig.java']
 require(all((src/i).read_bytes()==(trial/i).read_bytes() for i in ids),'source and candidate diverged')
 sequence=(src/V/'RuntimeR27.java').read_text().split('final class LiveTask implements')[1]
 require(sequence.split('ensureControls(w);')[0]==(trial/V/'RuntimeR27.java').read_text().split('final class LiveTask implements')[1].split('ensureControls(w);')[0],'live task changed')
 order=[sequence.index('LiveShadowsR27.'+n+'(') for n in ['certify','freeze','settle','qualify']]
 require(order==sorted(order),'live order')
 require('e.opportunities = Math.max(0, latestOrdinal - registered + 1)' in (src/V/'GateV2R29.java').read_text(),'calendar')
 rows=json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())['tables']
 fields='r27_certificate r27_eprocess r27_live_frozen r27_live_shadow r29_qual_calendar r29_qual_receipt r31_mainline_choice r31_mainline_freeze trades'.split()
 counts={x['table']:x['rows'] for x in rows if x['table'] in fields}
 require(counts=={k:1028 if k=='r31_mainline_choice' else 0 for k in fields},'unexpected field scope')
 with tempfile.TemporaryDirectory() as td:
  d=P(td);(d/V).mkdir(parents=True)
  for i in ids:shutil.copyfile(trial/i,d/i)
  before=java(d,'before')
  subprocess.run(['git','apply','--whitespace=error',str(D/'quality.patch')],cwd=d,check=True)
  after=java(d,'after')
 require(before['ok']==after['ok']==before['edge']==after['edge']=='YY|PASS|PASS','exact edge')
 require(before['low']==after['low']=='NN|PASS|PASS','low coverage')
 for k in ['lag1','lag5']:require(before[k]=='YN|PASS|PASS' and after[k]=='NN|INSUFFICIENT|INSUFFICIENT',k)
 for k in ['count','ordinal','old']:require(before[k][:2]=='YY' and after[k][:2]=='NN',k)
 for k in ['omit','stale']:require(before[k][:2]=='YY' and after[k][:2]=='YN',k)
 require(before['tamper']==after['tamper']=='YN|PASS|PASS','tamper')
 for k in ['dup','narrow','other','hit']:require(before[k]=='YY|PASS|PASS' and after[k]=='YY|INSUFFICIENT|INSUFFICIENT',k)
 require(all(y[0]!='Y' or before[k][0]=='Y' for k,y in after.items()),'issuer weakened')
 require(all(y[1]!='Y' or before[k][1]=='Y' for k,y in after.items()),'reader weakened')
 return dict(scope='HOST_SUBGUARDS_ONLY_NOT_ISSUANCE_OR_ANDROID',unchangedFiles=len(ids),fieldCounts=counts,before=before,after=after,
     patchSha256=hashlib.sha256((D/'quality.patch').read_bytes()).hexdigest(),labels='issue-stage guard, reader guard independently | Q01 | Q05')
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','plan','field'):p.add_argument('--'+k,required=True,type=P)
 print(json.dumps(main(p.parse_args()),indent=2,sort_keys=True))
