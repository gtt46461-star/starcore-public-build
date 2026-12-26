"""Run pinned 414 Java pair metrics in a temporary shell. No policy creation or action export."""
import hashlib, json, struct, subprocess, sys, tempfile
from pathlib import Path
import rolling31 as roll
from rolling31 import np,prev as old,need

PINS={'FusionStudyR30R1.java':'ab0fa343977af671421e4ee196ae64db7495ce8ac32b8a6c8b470085bbde5f13',
      'FusionOpsR27.java':'9c10edbaf42bc60a428ca1a95f6e74a6b39d0650067980c13585c767fd28d093'}
SOURCE='app/src/main/java/com/ethk3/novaonepro/strategyv2'
DRIVER=r"""import java.io.*;
import java.util.*;
class Probe31 {
    static class FusionOpsR27 { /*limit*/ }
    static class CooperativeContinuationR26 { static void poll(){} }
    static class ReplayEvaluatorR27 {
        static Trace selectTraceWithProbabilities(PolicySpecR27 p,EvalContextR27 c,double tau){return p.tape;}
        static class Trace {
            int[] sites,hit;
            boolean[] skipped,act;
            double[][] probabilityRows;
            double[] pHit;
            int at(int i){return sites[i];}
            Trace(int n){
                sites=new int[n];hit=new int[n];skipped=new boolean[n];act=new boolean[n];
                probabilityRows=new double[n][10];pHit=new double[n];}
            void read(DataInputStream in,int i) throws IOException{
                sites[i]=in.readInt();hit[i]=in.readInt();skipped[i]=in.readBoolean();act[i]=in.readBoolean();
                pHit[i]=in.readDouble();for(int j=0;j<10;j++)probabilityRows[i][j]=in.readDouble();}
        }
    }
    static class PolicySpecR27{
        ReplayEvaluatorR27.Trace tape; int position=0;
        String id;String policyHash(){return id;}
        PolicySpecR27(int n,String key){tape=new ReplayEvaluatorR27.Trace(n);id=key;}
    }
    static class BoardProgramR24 {static boolean contract(PolicySpecR27 p){return true;}}
    static class EvalContextR27 {
        static class Data {long[] ordinals; int[][] draws;}
        static class Split {int selectFrom=0,selectTo;}
        Data data=new Data();Split split=new Split();int[][] labels;
        double temperature(PolicySpecR27 p){return 1;}
        EvalContextR27(int n){data.ordinals=new long[n];labels=data.draws=new int[n][10];split.selectTo=n;}
    }
    /*pair*/
    static void emit(Pair p){
        var j=new StringJoiner(",","{","}");
        p.json().forEach((k,v)->{if(!(v instanceof String))j.add("\""+k+"\":"+v);});
        System.out.println(j.toString());
    }
    public static void main(String[] args)throws IOException{
        var in=new DataInputStream(new BufferedInputStream(System.in));
        for(int m=in.readInt();m>0;m--){
            int n=in.readInt();
            PolicySpecR27 l=new PolicySpecR27(n,"L"),r=new PolicySpecR27(n,in.readBoolean()?"L":"R");
            var c=new EvalContextR27(n);
            for(int i=0;i<n;i++){
                c.data.ordinals[i]=in.readLong();
                for(int j=0;j<10;j++)c.data.draws[i][j]=in.readInt();
                l.tape.read(in,i);r.tape.read(in,i);
            }
            emit(pair(l,r,c));
        }
        double a=FusionOpsR27.MAX_CORRELATION;
        System.out.println(a);
        for(double v:new double[]{Math.nextDown(a),a,-a,Math.nextUp(-a),Double.NaN})
            System.out.println(new Pair(200,200,40,160,60,60,v).complementary());
    }
}
"""


def source(root,name):
    p=Path(root)
    if (p/SOURCE/name).is_file():p=p/SOURCE
    raw=(p/name).read_bytes()
    need(hashlib.sha256(raw).hexdigest()==PINS[name],'pin '+name)
    return raw.decode('utf-8').splitlines()


def execute(root,samples):
    lines=source(root,'FusionStudyR30R1.java')
    method='\n'.join(lines[11:103]+lines[137:153])
    const=source(root,'FusionOpsR27.java')[11]
    driver=DRIVER.replace('/*pair*/',method).replace('/*limit*/',const)
    req=bytearray(struct.pack('>i',len(samples)))
    for x in samples.values():req.extend(x[0])
    with tempfile.TemporaryDirectory() as tmp:
        path=Path(tmp)/'Probe31.java'
        path.write_text(driver)
        output=subprocess.check_output(['java',str(path)],input=bytes(req),cwd=tmp,timeout=60)
    response=list(map(json.loads,output.splitlines()))
    need(len(response)==len(samples)+6,'java results')
    need(response[-6:]==[.6,True,False,False,True,False],'threshold')
    return dict(zip(samples,response)),response[-6:]


def batch(k,y,left,right,same=False):
    n=len(k);buf=bytearray(struct.pack('>i?',n,same));data=[]
    for row,site,skipped,act in [left,right]:
        idx=np.arange(n)
        rank=np.argsort(-np.rint(row*1e12),axis=1,kind='stable')[:,:3]
        hit=(rank==y[idx,site,None]).any(1)
        mass=np.take_along_axis(np.rint(row*1e12),rank,axis=1).sum(1)/1e12
        data.append((row,site,skipped,act,hit,mass))
    for i in range(n):
        buf.extend(struct.pack('>q10i',k[i],*(y[i]+1)))
        for p,site,skip,act,h,m in data:
            buf.extend(struct.pack('>ii??d10d',site[i]+1,int(h[i]),skip[i],act[i],m[i],*p[i]))
    good=~(left[2]|right[2])
    a,b=[z[4][good] for z in data];joint=(left[3]&right[3])[good]
    residual=[(z[5]-z[4])[good] for z in data]
    rho=1. if same else float(np.corrcoef(*residual)[0,1])
    independent=dict(calendarIssues=int(good.sum()),expectedCalendarIssues=int(k[-1]-k[0]+1),
        leftOnlyHit=int((a&~b).sum()),rightOnlyHit=int((~a&b).sum()),bothMiss=int((~a&~b).sum()),
        eitherMiss=int((~a|~b).sum()),bothAct=int(joint.sum()),rescuedByLeft=int((joint&a&~b).sum()),
        rescuedByRight=int((joint&~a&b).sum()),bothActFailed=int((joint&~a&~b).sum()),residualCorrelation=rho)
    return buf,independent


def synthetic(case):
    n=199 if case=='short' else 200
    k=np.arange(n)
    if case=='hole':k[n//2:]+=1
    if case=='duplicate':k[n//2]-=1
    y=np.tile(np.arange(10),(n,1))
    labels=np.resize([0,4,2,6],n)
    if case=='high':labels[2:]=np.resize([2,6],n-2)
    if case=='opposite':labels=np.resize([0,4],n)
    idx=np.arange(n);y[idx,labels]=0;y[:,0]=labels
    rows=[]
    for b in [0,1]:
        p=np.full((n,10),.08)
        p[:,2*b:2*b+3]=[.16,.15,.13]
        skip=(idx==0)&(case=='skip')&(b==1)
        act=np.full(n,case!='hold' and not(case=='one' and b==1))
        rows.append((p,np.zeros(n,dtype=int),skip,act))
    if case=='identity':rows[1]=rows[0]
    return batch(k,y,*rows,same=case=='identity')


def history(path):
    x,y,k,meta=roll.load(path)
    state=[(np.zeros((3,160,10)),np.zeros(3),np.zeros(3)) for _ in range(2)]
    records=[];windows={};ref=json.loads(Path(__file__).with_name('memory30.json').read_bytes())
    for i in range(4):
        start=615*i
        tr=slice(start,start+465);te=slice(start+465,start+615)
        state,mix=old.train(x[tr],y[tr],state)
        q=np.zeros((6,150,10,10))
        for g in range(2):
            sel=old.cond(x[te])==g
            a=old.tokens(x[te][sel])
            for j,w in enumerate(mix[g]):q[j,sel]=old.marginal(a,w)
        acts=[old.actions(v)[0] for v in q]
        need(old.digest([[v.tolist() for v in z[:2]] for z in acts])==ref['rounds'][i]['actions'],'parity')
        rows=[]
        for name in ('recent','learn'):
            a=old.NAMES.index(name);site,mask,mass,_=acts[a]
            rows.append((q[a,np.arange(150),site],site,np.zeros(150,dtype=bool),mass>=.34))
        windows['round'+str(i+1)]=batch(k[te],y[te],*rows)
        records.append((k[te],y[te],*rows))
    days,labels,left,right=zip(*records)
    days=np.concatenate(days);labels=np.concatenate(labels)
    arms=[tuple(np.concatenate(z) for z in zip(*v)) for v in (left,right)]
    windows['pooled_diagnostic']=batch(days,labels,*arms)
    windows['artificial_dense']=batch(np.arange(len(days)),labels,*arms)
    return windows,meta


def main(root,path):
    samples,meta=history(path)
    kinds=['hold','act','one','short','hole','skip','duplicate','high','opposite','identity']
    samples.update({k:synthetic(k) for k in kinds})
    result,boundary=execute(root,samples)
    for name,(_,ref) in samples.items():
        report=result[name]
        for k,v in ref.items():
            need(bool(np.isclose(report[k],v,atol=1e-10,rtol=0)),'independent '+k)
        report['residualCorrelation']=round(report['residualCorrelation'],10)
    need({k for k in result if result[k]['complementaryResearchOnly']}=={'hold','act','one','duplicate'},'cases')
    h=result['pooled_diagnostic']
    need((h['calendarIssues'],h['bothAct'],h['leftOnlyHit'],h['rightOnlyHit'])==(600,0,3,2),'history')
    print(json.dumps(dict(scope='414_METHOD_ONLY_DEV',authorized=False,pins=PINS,calendar=meta,
        history={k:v for k,v in result.items() if k not in kinds},synthetic={k:result[k] for k in kinds},
        limit=boundary[0],edge_pass=boundary[1:],independent_checks=len(result)),sort_keys=True,indent=2,allow_nan=False))


if __name__=='__main__':main(*sys.argv[1:])
