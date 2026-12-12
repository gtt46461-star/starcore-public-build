"""Read-only R908 last-definition slices and controlled feedback probes."""
from pathlib import Path as P
import csv,hashlib,io,struct,json,argparse,math,subprocess,tempfile
from collections import Counter
J=P('app/src/main/java/com/ethk3/novaonepro')
A=P('app/src/main/assets/research/r967_history/R908_125_algorithms.tsv')
B=P('docs/5.4.2/10_ORIGINAL_SNAPSHOT/STARCORE_R926_CLOSURE_PLAN_20260907/05_基线证据/用户原始5.4.0检测报告.txt')
def check(x,why):
 if not x:raise ValueError(why)
MEM=['S'+str(i) for i in range(8)]+['G'+str(i) for i in range(8)]
def ancestry(seq,out,update):
 # Conservative dependency set plus live instructions. Later writes supersede earlier ones.
 r=[(set(),set()) for _ in range(16)];m={k:({k},set()) for k in MEM};defs=[]
 for i,token in enumerate(seq.split(';'),1):
  op,d,a,b,h=token.split(',');d,a,b=map(int,(d,a,b))
  k=struct.unpack('>d',int(h,16).to_bytes(8,'big'))[0]
  if d==out:defs.append([i,op])
  if op=='LOAD_X':src=({'X'+str(a)},set())
  elif op=='LOAD_PEER':src=({'P'+str(a)},set())
  elif op in ('LOAD_S','LOAD_G'):src=m[op[-1]+str(a)]
  elif op=='CONST':src=(set(),set())
  elif op in ('WRITE_S','WRITE_G'):src=r[d]
  elif op in ('ABS','NEG','TANH','SIGMOID','SOFTSIGN','CLIP01','SQ'):src=r[a]
  elif op in ('ADD','SUB','MUL','SAFE_DIV','MIN','MAX','GT_SELECT','MIX'):
   if op=='MIX' and abs(k)>=1:src=r[b]
   elif op=='MIX' and k==0:src=r[a]
   else:src=(r[a][0]|r[b][0],r[a][1]|r[b][1])
  else:raise ValueError(op)
  r[d]=(src[0],src[1]|{i})
  if op in ('WRITE_S','WRITE_G'):
   check(update,'score writes')
   m[op[-1]+str(a)]=r[d]
 return r[out],m,defs
def analyze(x):
 d=dict(z.split('=',1) for z in x['genome_spec'].split('|')[1:])
 (src,steps),_,writes=ancestry(d['score'],int(d['out']),False)
 _,memory,_=ancestry(d['update'],0,True)
 original={t for t in src if t.startswith('X')}
 normalized=lambda s:{t.replace('P','S') for t in s}
 read=normalized(src)-original
 outcomes={'X9','X12','X13'}
 direct={k for k,(y,_) in memory.items() if y&outcomes}
 effects=direct.copy()
 while True:
  expanded=effects|{k for k,(y,_)in memory.items()if normalized(y)&effects}
  if expanded==effects:break
  effects=expanded
 n=len(d['score'].split(';'))
 return dict(noInstruction=not writes,noVariable=not src,noCurrentFeature=not original,lessThanTwoCurrent=len(original)<2,
   noMemory=not read,noOutcomeWrite=not direct,noOutcomePath=not effects&read,
   outputReassigned=len(writes)>1,dead=n-len(steps),scoreLength=n,live=sorted(steps),
   sources=sorted(src),outputRegister=int(d['out']),definitions=writes,directOutcomeSlots=sorted(direct),
   structuralMinimum=(len(original)>=2 and bool(effects&read)))
JAVA=r'''package com.ethk3.novaonepro;
import java.io.*;import java.util.*;
public class Slice {
 static double[] vector(int i){double[] x=new double[14];
  for(int j=0;j<9;j++)x[j]=((i*13+j*37+i*j*3)%101)/100.0;
  return x;
 }
 public static void main(String[] args)throws Exception{
  Scanner in=new Scanner(System.in,"UTF-8");
  while(in.hasNextLine()){
   String[] f=in.nextLine().split("\t",-1);
   AlgorithmGenomeR908 g=AlgorithmGenomeR908.parse(f[2]);
   AlgorithmGenomeVmR908.State u=AlgorithmGenomeVmR908.State.decodeStrict(f[17]),v=AlgorithmGenomeVmR908.State.decodeStrict(f[17]);
   boolean split=false,changed=false,diverged=false;
   double base=AlgorithmGenomeVmR908.score(g,u,1,vector(0));
   for(int k=0;k<64;k++){
    int pos=k%10+1;
    for(int j=1;j<=10;j++){
     double a=AlgorithmGenomeVmR908.score(g,u,j,vector(k)),b=AlgorithmGenomeVmR908.score(g,v,j,vector(k));
     if(Math.abs(a-b)>1e-12)split=true;
     if(Math.abs(a-base)>1e-12)changed=true;
    }
    for(int side=0;side<2;side++){
      AlgorithmGenomeVmR908.State s=side==0?u:v;
      double[] x=vector(k);x[11]=AlgorithmGenomeVmR908.score(g,s,pos,x);x[10]=x[11]-.02;
      x[9]=side;x[12]=side==1?0:1;x[13]=side-x[11];
      AlgorithmGenomeVmR908.update(g,s,pos,x);
    }
    if(!u.encode().equals(v.encode()))diverged=true;
   }
   System.out.println(g.algorithmGrade()+" "+changed+" "+diverged+" "+split);
  }
 }
}'''
def run(a):
 java=['AlgorithmGenomeR908','AlgorithmGenomeVmR908','V51ChecksumEngine']
 for p in [A,B]+[J/(k+'.java') for k in java+['FrozenConsumerRecipeR932','AlgorithmInventionLabR908']]:
  check((a.source/p).read_bytes()==(a.candidate/p).read_bytes(),'source drift')
 raw=(a.source/A).read_bytes();later=(a.source/B).read_bytes()
 check(hashlib.sha256(raw).hexdigest()=='3697570b8db5ad0b14285685e7c2c12712dd02433d7efa6019e123838100ef80' and hashlib.sha256(later).hexdigest()=='26f44893b8ed207a6a7fcdaf487b61db00fd1147d144c0e5f064a3555a3e4bc8','sources')
 rows=raw.decode().splitlines()
 other=later.decode().split('[TABLE v57_algorithm_genome_r908]\n')[1].split('[END_TABLE rows=153 status=OK]')[0].splitlines()
 check(len(rows)==126 and len(other)==154 and rows[0]==other[0],'snapshots')
 both=rows[1:]+other[1:]
 with tempfile.TemporaryDirectory() as tmp:
  t=P(tmp);(t/'Slice.java').write_text(JAVA)
  for n in java:(t/(n+'.java')).write_bytes((a.source/J/(n+'.java')).read_bytes())
  jp=['java','-XX:ActiveProcessorCount=2','-Xmx256m']
  subprocess.run(jp+['-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',t,*sorted(t.glob('*.java'))],check=True,cwd=t)
  wire=subprocess.check_output(jp+['-cp',t,'com.ethk3.novaonepro.Slice'],input=('\n'.join(both)+'\n').encode(),cwd=t).decode().splitlines()
 check(len(wire)==278,'probe count')
 out={}
 for start,stop in [(0,125),(125,278)]:
  totals=Counter();examples={}
  for i in range(start,stop):
   row=dict(zip(rows[0].split('\t'),both[i].split('\t')));trace=analyze(row)
   g,delta,state,effect=[w=='true'for w in wire[i].split()]
   check(not (effect and trace['noOutcomePath']),'missed dynamic feedback')
   check(not (delta and trace['noVariable']),'missed variable')
   totals.update({k:int(v) for k,v in trace.items() if type(v)==bool or k in ('dead','scoreLength')})
   totals.update(dict(grade=int(g),stateSplit=int(state),scoreSplit=int(effect),varyingProbe=int(delta),gradeWithoutPath=int(g and trace['noOutcomePath'])))
   tag=row['genome_id'][9:17]
   if tag in {'f70133a2','19a211fb','2b54224e','b926b33b','6621f4f9','036321b4'}:
    if start==0 and tag in {'f70133a2','19a211fb','2b54224e','b926b33b'}:
     m=row['state_blob'].split('|')
     check(m[0]=='R914STATE2' and len(m)==90 and set(m[14::8]+m[17::8]+[m[2],m[6]])=={'0'},'saved zero slots')
     written={(v.split(',')[0],v.split(',')[2]) for v in row['genome_spec'].split('|update=')[1].split(';') if v.startswith('WRITE')}
     check(written.isdisjoint({('WRITE_S','4'),('WRITE_S','7'),('WRITE_G','0'),('WRITE_G','4')}),'zero slot can change')
    check(g and not delta and state and not effect and trace['noOutcomePath'],'selected probe')
    examples[tag]=dict(**trace,grade=g,probeVaries=delta,probeFeedbackChangesState=state,probeFeedbackChangesScore=effect)
  check(len(examples)==6,'identity')
  out[str(stop-start)]=dict(summary=totals,selected=examples)
 return dict(scope='R908_STATIC_AND_SYNTHETIC_PROBES_ONLY',snapshots=out)
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','field','plan'):p.add_argument('--'+k,type=P,required=True)
 print(json.dumps(run(p.parse_args()),sort_keys=True,indent=2))
