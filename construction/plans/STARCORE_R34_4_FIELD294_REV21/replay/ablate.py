"""Instrument the original five archived high-rate programs on the identical trajectory."""
import subprocess as sp,struct
def probe(root,elite):
 s=(root/'Replay.java').read_text().replace('public class Replay','public class Probe')
 s=s.replace('int pos;','int pos,noPenalty;boolean flat;')
 s=s.replace('int best=-1;','double hi=-1,lo=2;int best=-1;')
 s=s.replace('double margin=score-', 'if(score>hi){hi=score;noPenalty=k;}lo=Math.min(lo,score);double margin=score-')
 s=s.replace('obs=x[best].clone();','flat=hi==lo;obs=x[best].clone();')
 s=s.replace('flat=hi==lo;obs=x[best].clone();','''flat=hi==lo;
   if(flat){
    int ref=0;double min=spread[0];
    for(int m=1;m<1200;m++){
     if(spread[m]<min)min=spread[m];
     if(hi-0.10d*spread[m]>hi-0.10d*spread[ref])ref=m;
    }
    if(best!=ref||noPenalty!=0||spread[best]-min>1e-12)throw new AssertionError("margin only");
   }
   obs=x[best].clone();''')
 s=s.replace('int[] pick=new int[pool.size()];','int ref=0;for(int a=1;a<1200;a++)if(spread[a]<spread[ref])ref=a;out.writeShort(ref);int[] pick=new int[pool.size()];')
 s=s.replace('out.writeShort(pick[i]);','out.writeShort(pick[i]);out.writeShort(pool.get(i).noPenalty);out.writeShort(pool.get(i).flat?1:0);')
 (root/'Probe.java').write_text(s)
 lines=(root/'pool').read_text().splitlines()
 (root/'small').write_text(''.join(lines[i]+'\n' for i in elite))
 sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(root),'-d',str(root),root/'Probe.java'],check=True)
 sp.run(['java','-Xmx512m','-cp',str(root),'com.ethk3.novaonepro.Probe',root/'small',root/'clock',root/'probe'],check=True)
 return list(zip(*struct.iter_unpack('>16H',(root/'probe').read_bytes())))
