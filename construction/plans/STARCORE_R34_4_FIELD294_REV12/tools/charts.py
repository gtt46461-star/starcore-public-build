"""Host-side fragment probes for the pinned 296 checkout. Requires java with source-file mode."""
import argparse, hashlib, json, subprocess, tempfile
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument("root",type=Path,nargs="?")
p.add_argument("--source",type=Path)
p.add_argument("--out",type=Path)
p.add_argument("--report",type=Path,help="optional original 294 report (outer or inner ZIP)")
args=p.parse_args()
root=(args.source or args.root or Path("."))/"app/src/main/java/com/ethk3/novaonepro"
pins={'r952/ChartGeometryR82.java': 'fffa1ec53da9fe3ebae8b502bab4451247e3b1d6574dac7bc89311140601d964',
 'r952/ResearchChartViewR82.java': 'e175e981204697f35b51003ec042e476f9292b35c3797f46ca1fa4833612cc8d',
 'strategyv2/EvolutionLoopR27.java': '29902f5db814e350e8030d059bd381f23f909718043a7bf819de1b6fb2b77316',
 'strategyv2/MatrixResearchR30R1.java': 'b118a921d0eac483ee53eee70642ae0f88c8561cada3ba8a0c5dba09121d2f97',
 'strategyv2/MutationOpsR27.java': '0699a416ca665858ed3f29f483ff8e342675f7a98debbdaa4b2ebeff43b01270',
 'strategyv2/ReplayEvaluatorR27.java': '6f9484a5f9ba76eab1cd6a46295728cd7231bd41efe1c00416ed87c3dde0db24',
 'strategyv2/ResearchActionPolicyR33.java': 'f9703b24e1ed665d7ed7717803f42fe5db6eb8e7465d8f24d658a8d5ab9f8ed3',
 'strategyv2/ResearchContextR30R1.java': '1cf4bd9da2fecc72e955774dfb39ec8f57c817bea1e8f3b882572fbd4030bc12',
 'strategyv2/ResearchObservatoryR30R1.java': '25a98a6ea92e3bc248ac035039540f53fdbb11e1473ecf65dcafd0caaf2a7ff5',
 'strategyv2/StatsR27.java': 'a7b4645a2247af79c2db75389f7c1c044bf31d20cb0b100fe4b2fa09bdfd9daa'}
data={}
for f,sha in pins.items():
    blob=(root/f).read_bytes()
    if hashlib.sha256(blob).hexdigest()!=sha:
        raise ValueError("296 source changed: "+f)
    data[Path(f).stem]=blob.decode().splitlines()
def lines(f,a,b=None):
    return '\n'.join(data[f][a-1:(b or a)])
def clip(f,line,start,end):
    s=lines(f,line)
    return s[s.index(start):s.index(end,s.index(start))]
obs="ResearchObservatoryR30R1"
ctx="ResearchContextR30R1"
mut="MutationOpsR27"
view="ResearchChartViewR82"
# Run the original matrix loop, R13 binning loop, action thresholds and temperature expressions
# with trace and matrix containers supplied by the fixture. No Android execution, birth or RNG.
s="""
import java.util.*;
class ChartFixture{
 static class Trace {
  double[][] probabilityRows = new double[256][10];
  int[] hit=new int[256];
  boolean[] act=new boolean[256],skipped=new boolean[256];
  double[] pHit=new double[256];
 }
 static class Draws {int[][] draws=new int[256][10];}
 static class Context {Context split=this;int selectFrom=0,selectTo=256;}
 static class Policy {int position=1;double threshold=.24,temperature=1;}
 static class StatsR27 { %BASE% }
 static Map<String,Object> feedback=new HashMap<>();
 static Map<String,Object> details(Map<String,Object> m){return m;}
 static double[][] v=new double[3][2]; static long[][] n=new long[3][2];
 static long support(Map<String,Object> m,int r,int c){return n[r][c];}
 static double cell(Map<String,Object> m,int r,int c){return v[r][c];}
 static Double feedbackTemp(Policy base){
  %MATRIXTEST%
  double fitted=base.temperature;
  double %MATRIXTEMP%
  return temperature;
 }
 static Double frameTemp(List<Map<String,Object>> points,Policy base){
  Map<String,Object> f=new HashMap<>();f.put("points",points);
  %FRAMETEST%
  double fitted=base.temperature;
  %FRAMETEMP%
  return temperature;
 }
 static void calibration(){
  Trace trace=new Trace(),tr=trace;
  Policy policy=new Policy(),spec=policy;
  Draws d=new Draws();
  int from=0,to=256;
  String kind="FEEDBACK";
  for(int t=0;t<256;t++){
   double mass=t<200?.55:.53;
   trace.pHit[t]=mass; boolean act;
   %SELECTOR%
   trace.act[t]=act;
   trace.hit[t]=t<124?1:0;
   d.draws[t][0]=trace.hit[t]==1?1:4;
   for(int k=0;k<10;k++)trace.probabilityRows[t][k]=k<3?mass/3:(1-mass)/7;
  }
  %MATRIXLOOP%
  feedback.put("confidenceBinMeanProbability",Arrays.asList(null,null,confidenceSum[2]/confidenceN[2]));
  Context c=new Context();
  %BINLOOP%
  List<Map<String,Object>> rows=new ArrayList<>();
  for(int i=0;i<10;i++)if(count[i]>0)rows.add(Map.of("n",count[i],"value",hits[i]/(double)count[i],"expected",sum[i]/count[i]));
  System.out.println("G01 "+total+" "+n[2][0]+" "+frameTemp(rows,policy)+" "+feedbackTemp(policy));
 }
 %OPS%
 %CREDITS%
 static double share(double[] w){return (w[0]+w[1])/Arrays.stream(w).sum();}
 static void budget(long noop){
  double[] pri=defaultWeights(); Map<String,Double> priors=new LinkedHashMap<>();
  for(int i=0;i<pri.length;i++)priors.put(OPS[i],pri[i]);
  Map<String,Double> m=weights(priors,List.of(new Credit("M_LEAF","A","T",256,.01,.02)),"T",200,.25);
  double[] opWeights=new double[pri.length];for(int i=0;i<pri.length;i++)opWeights[i]=m.get(OPS[i]);
  List<String> out=new ArrayList<>(); long births=100;
  double before=share(opWeights);
  %DIAG%
  System.out.println("G02_"+noop+" "+before+" "+share(opWeights));
 }
 %NEAREST%
 static void pick(){
  float left=56,right=342; int n=10;
  float slot=(right-left)/n;
  int i=0;
  %BAR%
  float click=left+slot*.75f;
  if(click<x0||click>x1)throw new AssertionError();
  System.out.println("G03 "+x0+" "+x1+" "+click+" "+(1+nearest(click,n,left,right))+" "+(1+(int)((click-left)/slot)));
 }
 public static void main(String[] args){calibration(); budget(30); budget(31); pick();}
}
"""
parts={
 "BASE":lines("StatsR27",10),
 "MATRIXTEST":clip(ctx,273,"Object means=","double fitted="),
 "MATRIXTEMP":clip(ctx,273,"temperature=Math.max","PolicySpecR27 child="),
 "FRAMETEST":clip(ctx,275,"double sum=","double fitted="),
 "FRAMETEMP":clip(ctx,275,"double temperature=","PolicySpecR27 child="),
 "SELECTOR":clip("ReplayEvaluatorR27",166,"act=mass-","break;"),
 "MATRIXLOOP":lines("MatrixResearchR30R1",121)+"\n"+lines("MatrixResearchR30R1",123,130),
 "BINLOOP":clip(obs,65,"int[] count=","for(int i=0;i<10;i++)"),
 "OPS":lines(mut,11,13),
 "CREDITS":lines("ResearchActionPolicyR33",42,63),
 "DIAG":lines("EvolutionLoopR27",774),
 "NEAREST":lines("ChartGeometryR82",11),
 "BAR":clip(view,47,"float x0=","for(int k=")}
for key,frag in parts.items():s=s.replace("%"+key+"%",frag)
with tempfile.TemporaryDirectory() as tmp:
    java=Path(tmp)/"ChartFixture.java"
    java.write_text(s,encoding="utf-8")
    output=subprocess.check_output(["java","-Dfile.encoding=UTF-8",str(java)],text=True)
result={a:list(map(float,b)) for a,*b in (row.split() for row in output.splitlines())}
if not (result['G01']==[200,256,2/3,1.5] and result['G02_30'][0]==result['G02_30'][1]
        and result['G02_31'][1]>result['G02_31'][0] and result['G03'][-2:]==[2,1]):
    raise ValueError(result)
result['kind']="296_SOURCE_FRAGMENTS_WITH_CONTROLLED_INPUT"
result['source_sha256']=pins
if args.report:
    from zipfile import ZipFile
    from io import BytesIO
    with ZipFile(args.report) as z:
        if 'UPGRADE_DIAGNOSIS.json' in z.namelist():
            d=z.read('UPGRADE_DIAGNOSIS.json')
        else:
            [inner]=[f for f in z.namelist() if f.endswith('STARCORE_FULL_REPORT.zip')]
            with ZipFile(BytesIO(z.read(inner))) as embedded:
                d=embedded.read('UPGRADE_DIAGNOSIS.json')
    digest=hashlib.sha256(d).hexdigest()
    if digest!='7c219fabc413647106b609aa0460a244a399aa8ba88e219981efcb8acbe6ff89':
        raise ValueError('294 diagnostic fingerprint mismatch')
    fields=('id','currentSourceProducedFrames','actualSourceConsumptionReceipts','ran','shown','consumer','nextAction')
    rows=[dict(index=i,**{k:r[k] for k in fields}) for i,r in enumerate(json.loads(d)['capabilityRepairR32']['rows']) if r['group']=='researchCharts']
    if [x['id'] for x in rows]!=['R%02d'%i for i in range(1,19)] or any(x['currentSourceProducedFrames']!=0 or x['actualSourceConsumptionReceipts']!=0 or x['ran']!='UNKNOWN' or x['shown'] is not None for x in rows):
        raise ValueError('294 diagnostic fields changed')
    result['field294']={'diagnostic_sha256':digest,'rows':rows}
encoded=json.dumps(result,sort_keys=True,ensure_ascii=False,indent=2)+'\n'
if args.out:args.out.write_text(encoded,encoding='utf-8')
print(encoded,end='')
