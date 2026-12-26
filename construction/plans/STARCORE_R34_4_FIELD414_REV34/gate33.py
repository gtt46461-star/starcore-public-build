"""Java-21 diagnostic of the original birth signatures. Temporary assembly, no Android database."""
import hashlib,json,sys,subprocess,tempfile
from pathlib import Path
from quality import need

PIN={'BirthGateR27':'458550a859c2c72f63f2ff1abf13aaa615b7ee256ccbf65822b4a2aec7195584',
     'ReplayEvaluatorR27':'0ba95d03736e25ad8afccddb70712b000cd7a5e384c47eaa11d13bffcf6e0698',
     'FormulaCatalogR24':'9b52a078f73747a83ced8ff5ce9c2609365ce2fb36fe662d116be007387968ed',
     'OperatorBudgetR24':'e3ff5aea7b5d5f29da95c40459c59b3170920d9390da2f11e5a7e172edf44e4b'}
def pinned(root):
    base=Path(root)/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
    if not base.is_dir():base=Path(root)
    out={}
    for k,v in PIN.items():
        b=(base/(k+'.java')).read_bytes()
        need(hashlib.sha256(b).hexdigest()==v,'source '+k)
        out[k]=b.decode()
    return out
def method(s,start):
    a=s.index(start);b=s.index('{',a)+1;depth=1
    while depth:
        depth+=(s[b]=='{')-(s[b]=='}');b+=1
    return s[a:b]+'\n'
def lab(o):
    g=o['BirthGateR27']
    methods=['public boolean sameEvidenceScopeR31(', 'public boolean sameTarget(', 'public String duplicateOf(int[] sig,int position)',
             'public void register(String policyHash,int[] sig,int position)', 'int[] signature(ReplayEvaluatorR27.Trace tr)',
             'public static double jaccard(']
    source="""import java.util.*;
class GateProbe {
  static final class BoardProgramR24 {static final int DOMAIN=0;}
  static final class BoardRoutingR24 {static final class Impact {}}
  static final class BoardOrderAuditR24 {}
  static final class ReplayEvaluatorR27 {""" + method(o['ReplayEvaluatorR27'],'public static final class Trace {') + """}
  static final class BirthGateR27 {
    final int probeFrom=0,probeTo=500;
    final String scopeR31="A";
    final Map<String,int[]> signatures=new HashMap<>();
    final Map<String,Integer> positions=new HashMap<>();
    final Map<String,String> scopes=new HashMap<>();
    final Map<Long,String> exact=new HashMap<>();
""" + '\n'.join(s for s in g.splitlines() if 'static final' in s and ('DUPLICATE_JACCARD =' in s or 'PROBE = 500;' in s))+'\n'
    source+=''.join(method(g,key) for key in methods)
    source+='''}
  static final class HashingSU1 {
    static String fields(String... args){return Arrays.toString(args);}
  }
  static final class Catalog {
    static final String STEP="R24_FORMULA_CATALOG_1";
''' + method(o['FormulaCatalogR24'],'static String behavior(')+'''}
  static ReplayEvaluatorR27.Trace trace(int mode,int offset,int n,int change,int skip){
    var t=new ReplayEvaluatorR27.Trace(500,0,500,mode,1.);
    for(int i=0;i<500;i++){
      if(mode==0)t.bind(i,offset);
      t.skipped[i]=(i<skip);
      t.act[i]=i<n && !t.skipped[i];
      t.k3[3*i]=0;t.k3[3*i+1]=1;t.k3[3*i+2]=i<change?3:2;
    }
    return t;
  }
  static void run(String tag, ReplayEvaluatorR27.Trace a,ReplayEvaluatorR27.Trace b) {
    BirthGateR27 g=new BirthGateR27();
    int[] x=g.signature(a),y=g.signature(b);g.register("one",x,a.position);
    boolean same=g.duplicateOf(y,b.position)!=null;
    boolean catalog=Catalog.behavior("A",a.position,x).equals(Catalog.behavior("A",b.position,y));
    int actDiff=0,skips=0;
    for(int i=0;i<500;i++){
      if(a.skipped[i]!=b.skipped[i])skips++;
      if(a.act[i]!=b.act[i] || (a.act[i] && (a.at(i)!=b.at(i) || a.k3[i*3+2]!=b.k3[i*3+2])))actDiff++;
    }
    System.out.println(tag+" "+same+" "+catalog+" "+BirthGateR27.jaccard(x,y)+" "+actDiff+" "+skips);
  }
  public static void main(String[] args){
    var fixed=trace(1,1,500,0,0);
    run("same",fixed,fixed);
    run("domain",fixed,trace(0,1,500,0,0));
    run("other",fixed,trace(2,2,500,0,0));
    run("board",trace(0,1,500,0,0),trace(0,2,500,0,0));
    run("missing",trace(1,1,0,0,0),trace(1,1,0,0,200));
    for(int n:new int[]{500,150,75})for(int k=0;k<=15;k++)
        run("n"+n+"d"+k,trace(1,1,n,0,0),trace(1,1,n,k,0));
  }
}
'''
    with tempfile.TemporaryDirectory() as d:
        f=Path(d)/'GateProbe.java';f.write_text(source)
        rows=subprocess.check_output(['java',str(f)],text=True).splitlines()
    out={};limits={}
    for row in rows:
        name,dup,eq,j,actions,missing=row.split()
        r=dict(duplicate=dup=='true',same_catalog_fields=eq=='true',similarity=round(float(j),9),
               action_change=int(actions),missing_change=int(missing))
        if name.startswith('n'):
            n,k=map(int,name[1:].split('d'))
            need(r['duplicate']==(39*k<=n) and abs(float(j)-(n-k)/(n+k))<1e-11 and int(actions)==k,'threshold')
            if r['duplicate']:limits[str(n)]=k
        else:out[name]=r
    need(len(rows)==53 and out['same']['duplicate'] and not out['domain']['duplicate']
         and out['domain']['action_change']==0 and not out['domain']['same_catalog_fields']
         and out['other']['similarity']==1 and not out['other']['duplicate'] and not out['board']['duplicate']
         and out['missing']['missing_change']==200 and out['missing']['duplicate'],'semantics')
    return dict(scope='JAVA_METHOD_FIXTURE',pins=PIN,checks=len(rows),cases=out,
          max_suppressed_changes=limits,authorized=False)
if __name__=='__main__':
    print(json.dumps(lab(pinned(sys.argv[1])),indent=2,sort_keys=True))
