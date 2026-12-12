"""Recompute selected historical labels using the application's own Java. Output aggregates only."""
import argparse, hashlib,json,math,sqlite3,subprocess,tempfile
from collections import Counter,defaultdict
from pathlib import Path
code=r'''
import com.ethk3.novaonepro.*;
import java.io.*;
class LabelCheck {
 static long n;
 static void verify(String[] x){
    int[] a=new int[3], b=new int[10];
    for(int j=0;j<3;j++) a[j]=Integer.parseInt(x[8+j]);
    for(int j=0;j<10;j++) b[j]=Integer.parseInt(x[11+j]);
    if(!TargetIssueResolver.exact(x[1],x[0]).valid) throw new IllegalArgumentException("next");
    FrozenFeedbackProofR335.verify(x[0],x[1],x[2],Long.parseLong(x[3]),Long.parseLong(x[4]),Long.parseLong(x[5]),Long.parseLong(x[6]),
       Integer.parseInt(x[7]),a,b,Integer.parseInt(x[21]),Integer.parseInt(x[22]),x[23],x[24],x[25],x[26],x[27],x[28],x[29]);
    if(!FrozenFeedbackProofR335.observedLabelTime(Long.parseLong(x[5]),Long.parseLong(x[6]),Long.parseLong(x[30]))) throw new IllegalArgumentException("time");
 }
 public static void main(String[] args)throws Exception{
  BufferedReader reader=new BufferedReader(new InputStreamReader(System.in));
  int bad=0;
  for(String line;(line=reader.readLine())!=null;){
    String[] x=line.split(" ");verify(x);n++;
    for(int j:new int[]{4,22,29,30}){
     String[] y=x.clone();
     y[j]=j==4?x[3]:j==22?(""+(1-Integer.parseInt(x[22]))):j==29?((x[29].startsWith("f")?"0":"f")+x[29].substring(1)):x[3];
     try{verify(y);throw new AssertionError("accepted mutation");}catch(IllegalArgumentException expected){bad++;}
    }
  }
  System.out.println(n+" "+bad);
 }
}
'''
def need(x):
    if not x:raise ValueError('historical or source invariant changed')
def h(*items):return hashlib.sha256('|'.join(map(str,items)).encode()).hexdigest()
def stats(li,goal):
    a=sorted(li)
    return dict(n=len(li),threshold=goal,inside=sum(0<=x<=goal for x in li),negative=sum(x<0 for x in a),
                nearestRankMin50_95_99Max=[a[0],*[a[math.ceil(len(li)*p/100)-1] for p in (50,95,99)],a[-1]] if li else [])
def probe(src):
    text=(src/'OosAfterDrawWriterR36.java').read_text()
    body=text.split('private static boolean shadowBusinessMatches(',1)[1].split('private static',1)[0]
    sql=body.split('"')[1]+'v57_shadow_observation_r35'+body.split('"')[3]
    need('actual == c.getInt(0)' in body and 'hit == c.getInt(1)' in body and 'c.getInt(2) == 1' in body and 'deadline_at' not in text.split('if (!c.moveToFirst())')[0])
    db=sqlite3.connect(':memory:')
    db.execute('create table v57_shadow_observation_r35(target_issue text, actual_number int, hit_label int, settled int, settlement_hash text, settled_at int)')
    q='select actual_number,hit_label,settled,settlement_hash,settled_at from v57_shadow_observation_r35 where target_issue=?'
    result={}
    for m,hv,tm in [('original','A',400),('changedHash','B',400),('changedTime','A',399)]:
        db.execute('delete from v57_shadow_observation_r35')
        db.execute("insert into v57_shadow_observation_r35 values ('t',4,0,1,?,?)",(hv,tm))
        result[m]=dict(existingPredicate=db.execute(sql,('t',)).fetchone()==(4,0,1),requireOriginal=db.execute(q,('t',)).fetchone()==(4,0,1,'A',400))
    db.close()
    return result
def main(src,field):
    src=src/'app/src/main/java/com/ethk3/novaonepro'
    tab={r['table']:r['rows'] for r in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']}
    def get(n,k='target_issue'):
        v={r[k]:r for r in tab[n]};need(len(v)==len(tab[n]) and all(r.get('game_code','Binance1-PK10')=='Binance1-PK10' for r in v.values()));return v
    d=get('draws','issue');c=get('v57_draw_canonical_r811');s=get('v57_shadow_observation_r35')
    t=get('v57_settlement_task_r36');p=get('v57_issue_projection_r926')
    versions=defaultdict(Counter);ages=defaultdict(list);ev=Counter();inputs=[];timing=Counter()
    for i in sorted(s.keys()&d.keys()):
        x=s[i];r=d[i]
        a=[int(x['n'+str(j)]) for j in (1,2,3)];b=[int(r['n'+str(j)]) for j in range(1,11)]
        actual=b[int(x['position'])-1];hit=int(actual in a)
        dh=h("R815_DRAW_V2",i,*b)
        prov=h("R36_OOS_PROVENANCE",x['record_hash'],x['snapshot_hash'],x['action_space_hash'],x['history_hash'],dh,r['first_seen_at'])
        need(dh==r['draw_hash_v2']==c[i]['canonical_draw_hash']==t[i]['draw_hash'] and t[i]['status']=='COMPLETED')
        need(p[i]['attempt_id']==x['analysis_attempt_id'] and x['analysis_attempt_id'] and x['settled']==x['pre_draw_frozen']=='1')
        need(actual==int(x['actual_number']) and hit==int(x['hit_label']) and h(prov,actual,hit)==x['settlement_hash'])
        o,z,u,v=map(int,(r['open_time'],r['first_seen_at'],x['commit_at'],x['settled_at']))
        inputs.append(' '.join(map(str,[i,x['base_issue'],x['history_max_issue'],u,x['deadline_at'],o,z,x['position'],*a,*b,x['actual_number'],x['hit_label'],x['record_hash'],x['snapshot_hash'],x['action_space_hash'],x['history_hash'],r['draw_hash_v2'],prov,x['settlement_hash'],v])))
        k=versions[x['runtime_version']];k.update(n=1,hits=hit,seen1s=int(0<=z-o<=1000),afterSeen1s=int(0<=v-z<=1000))
        ages['openToLabel'].append(v-o);ages['seenToLabel'].append(v-z);ages['openToSeen'].append(z-o)
        timing['arrival_'+('in' if 0<=z-o<=1000 else 'out')+'_application_'+('in' if 0<=v-z<=1000 else 'out')]+=1
        if x['base_issue'] in d:
            base=d[x['base_issue']];g=u-int(base['open_time']);ages['baseOpenToCommit'].append(g)
            ages['baseSeenToCommit'].append(u-int(base['first_seen_at']));k.update(base=1,commit5s=int(0<=g<=5000))
    with tempfile.TemporaryDirectory() as temp:
        f=Path(temp)/'LabelCheck.java';f.write_text(code)
        # Compile-only types for unused resolver paths. Access must fail, never supply a draw.
        stub=Path(temp)/'Types.java'
        stub.write_text('package com.ethk3.novaonepro; class Models {static class Draw{String issue;long openTime;boolean isValid(){throw new AssertionError();}}} class AppConfig{static String LOTTERY_CODE;} class DatabaseCoordinator{static String GAME_CODE;}')
        subprocess.run(['javac' ,'-encoding','UTF-8','-d',temp,str(stub),*[str(src/(k+'.java')) for k in ('FrozenFeedbackProofR335','V50Enums','TargetIssueResolver')],str(f)],check=True)
        valid,rejected=map(int,subprocess.check_output(['java','-cp',temp,'LabelCheck'],input=('\n'.join(inputs)+'\n').encode()).split())
    need(valid==len(inputs) and rejected==4*valid)
    def counts(test):
        return Counter('/'.join((t.get(i,{}).get('status','UNKNOWN'),x['canonical_seen'],'shadow' if i in s else 'noShadowRow')) for i,x in p.items() if test(x))
    for r in tab['v57_runtime_event_r926']:
        if 'LEARNED' in r['event_type']:ev[(r['event_type']+'/'+r['source'])]+=1
    return dict(scope='294_ARCHIVE_HISTORICAL_MIXED_BUILDS_NOT_REAL_OR_CURRENT_SLA',historicalShadows=len(s),
      storedSettled=sum(x['settled']=='1' for x in s.values()),storedHits=sum(x['hit_label']=='1' for x in s.values()),
      noHotDrawSettled=sum(i not in d and x['settled']=='1' for i,x in s.items()),
      noTaskOrTruthUnsettled=sum(i not in t and i not in d and i not in c and x['settled']=='0' for i,x in s.items()),
      projections=len(p),byTaskCanonicalShadow={k:counts(f) for k,f in {
        'settled':lambda x:x['settled_seen']=='1','pending':lambda x:x['current_state']=='LEARNING_PENDING',
        'learned':lambda x:x['learned_seen']=='1'}.items()},recentEvents=len(tab['v57_runtime_event_r926']),recentLearningEvents=ev,
      readbackVersions=versions,javaAccepted=valid,javaRejectedControls=rejected,readbackHits=sum(k['hits'] for k in versions.values()),
      latencyMilliseconds={k:stats(v,5000 if k.startswith('base') else 1000) for k,v in ages.items()},jointTiming=timing,
      december6HotRows=Counter(t.get(i,{}).get('status','UNKNOWN') for i in d if i.startswith('20261206')),
      december6ShadowRows=sum(i.startswith('20261206') for i in s),syntheticSqlPredicate=probe(src))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for n in ['source','field']:p.add_argument('--'+n,type=Path,required=True)
    a=p.parse_args();print(json.dumps(main(a.source,a.field),sort_keys=True,indent=2))
