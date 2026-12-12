"""Old evaluator pressure tests and a mixed-version historical audit. No prediction or authorization."""
from pathlib import Path
import argparse,json,math,re,subprocess,tempfile
PROBE=r'''
import com.ethk3.novaonepro.FrequencyQualityFrontierR930.*;
import static com.ethk3.novaonepro.FrequencyQualityFrontierR930.*;
import java.util.*;
class FCheck{
 static Metrics metrics(String name,int start,int stride,int selected,WindowRole role){
   List<Observation> rows=new ArrayList<>();
   String h=sha256("fixture"),reg=sha256(name);
   ThresholdPolicy p=new ThresholdPolicy(name,0.45,1,0,1,1,1000,1,h,h,h,reg);
   for(int j=0;j<120;j++){
     int v=start+j*stride;
     rows.add(new Observation(String.format(Locale.US,"20260102%04d",v),String.format(Locale.US,"20260102%04d",v-1),
       true,j<selected?0.50:0.30,0.1,0.9,0.05,0.05,50,20,j%2==0,h,h,h,sha256("input"+v)));
   }
   return evaluate(p,rows,role,contentHash(role,rows),10);
 }
 public static void main(String[] args){
    WindowRole end=WindowRole.INDEPENDENT_CONFIRMATION;
    Metrics a=metrics("P",10,1,18,end),b=metrics("Q",200,1,120,end),g=metrics("T",10,2,120,end);
    Metrics dev=metrics("P",10,1,18,WindowRole.POLICY_TUNING);
    if(!dev.policy.policyHash.equals(a.policy.policyHash)) throw new AssertionError();
    System.out.println(frontier(Arrays.asList(dev),1000).status+" "+frontier(Arrays.asList(a),1000).status
       +" "+frontier(Arrays.asList(a,b),1000).status+" "+frontier(Arrays.asList(g),1000).status
       +" "+a.plannedN+" "+a.selectedN+" "+a.hitN+" "+a.wilsonLower+" "+MAY_CREATE_REAL);
 }
}
'''
def calc(src,field):
    root=src/'app/src/main/java'
    j=root/'com/ethk3/novaonepro'
    token=re.compile(r'\bFrequencyQualityFrontierR930\b|\bputFrontier\s*\(')
    files=sorted(x.name for x in root.rglob('*.java') if token.search(x.read_text(encoding='utf8')))
    with tempfile.TemporaryDirectory() as temp:
        file=Path(temp)/'FCheck.java';file.write_text(PROBE)
        subprocess.run(['javac','-encoding','UTF-8','-d',temp,j/'SelectionCalibrationR929.java',j/'PitFeatureDagR929.java',j/'FrequencyQualityFrontierR930.java',file],check=True)
        result=subprocess.check_output(['java','-cp',temp,'FCheck']).decode().split()
    tables={v['table']:v['rows'] for v in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']}
    draws={r['issue'] for r in tables['draws']}
    rows=sorted([r for r in tables['v57_shadow_observation_r35'] if r['target_issue'] in draws],key=lambda x:x['target_issue'])
    if not all(x['lane']==x['decision_action']=='SHADOW' and x['selected_hit_p']=='-1.0' and x['model_proven']=='0' and x['reject_code']=='MODEL_NOT_PROVEN' and x['settled']=='1' for x in rows):
        raise RuntimeError('changed historical cohort')
    def desc(a):
        return dict(n=len(a),hits=sum(int(x['hit_label']) for x in a))
    cuts=[]
    days=sorted({x['target_issue'][:8] for x in rows})
    for level in [15,30]:
        held=[];detail=[]
        for day in days[1:]:
            earlier=[x for x in rows if x['target_issue'][:8]<day]
            now=[x for x in rows if x['target_issue'][:8]==day]
            before=min(int(x['commit_at']) for x in now)
            available=[x for x in earlier if int(x['settled_at'])<before]
            cut=sorted((float(x['predictability']) for x in available),reverse=True)[math.ceil(len(available)*level/100)-1]
            subset=[x for x in now if float(x['predictability'])>=cut]
            held.extend(subset)
            detail.append(dict(issueDay=day,priorAvailableN=len(available),boundary=round(cut,8),allRows=desc(now),taken=desc(subset)))
        cuts.append(dict(priorTopPercent=level,total=desc(held),byDay=detail))
    return dict(sourceTokenFiles=files,synthetic=dict(tuning=result[0],sameRowsRetagged=result[1],disjointCalendars=result[2],
       missingAlternateIssues=result[3],planned=int(result[4]),selected=int(result[5]),hits=int(result[6]),lower=round(float(result[7]),6),mayCreateReal=result[8]=='true'),
       descriptiveOnly=dict(allUncalibrated=desc(rows),unfilteredAfterFirstDay=desc([x for x in rows if x['target_issue'][:8]>days[0]]),exploratoryCuts=cuts))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for n in ('source','field'):p.add_argument('--'+n,required=True,type=Path)
    a=p.parse_args();print(json.dumps(calc(a.source,a.field),sort_keys=True,indent=2))
