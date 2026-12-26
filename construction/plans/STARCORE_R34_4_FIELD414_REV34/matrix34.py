"""Verify the Java rolling matrix against an independent bank of Python prefix sums.
Raw inputs and per-row outputs flow through pipes only. No network or application writes."""
from windows34 import load,index,need,np,predict
from pathlib import Path
import sys,subprocess,tempfile,json,hashlib

WINDOWS=(12,20,24,50,64,100,120,200,300,500,1000,2000,3400,5000)
LAGS=(1,2,5,10)
ARMS=('frequency','flow','multi','conditional')
DRIVER="""
import java.io.*;
import java.util.Arrays;
public class Driver34 {
 static void need(boolean ok){ if(!ok) throw new AssertionError(); }
 static void checks(){
  int[] v={9,8,7,6,5,4,3,2,1,0};
  WindowMatrix34 c=new WindowMatrix34(12);
  for(int i=1;i<=12;i++) c.append(i,i==3?300:10,v);
  need(!c.available(13,300) && c.available(13,301) && !c.available(14,301));
  int[] z=c.snapshot(13,301);
  z[0]=1234567;
  need(c.snapshot(13,301)[0]!=z[0]);
  try{c.append(13,5,new int[10]);throw new AssertionError();}catch(IllegalArgumentException ok){}
  try{c.append(12,5,v);throw new AssertionError();}catch(IllegalArgumentException ok){}
  need(c.available(13,301));
  c.append(14,5,v);need(!c.available(15,500));
  try{c.proposals(15,500);throw new AssertionError();}catch(IllegalStateException ok){}
 }
 public static void main(String[] args)throws Exception{
  checks();
  DataInputStream in=new DataInputStream(new BufferedInputStream(System.in));
  DataOutputStream out=new DataOutputStream(new BufferedOutputStream(System.out,65536));
  WindowMatrix34[] bank=new WindowMatrix34[args.length];
  for(int i=0;i<args.length;i++)bank[i]=new WindowMatrix34(Integer.parseInt(args[i]));
  int n=in.readInt();int[] row=new int[10];
  for(int i=0;i<n;i++){
    long id=in.readLong(),cut=in.readLong();
    for(int j=0;j<bank.length;j++){
      WindowMatrix34 b=bank[j];
      if(!b.available(id,cut))continue;
      out.writeInt(j);out.writeInt(i);
      int[] q=b.proposals(id,cut);
      for(int a:q)out.writeInt(a);
      for(int a:b.snapshot(id,cut))out.writeInt(a);
    }
    long when=in.readLong();for(int j=0;j<10;j++)row[j]=in.readUnsignedByte();
    for(WindowMatrix34 b:bank)b.append(id,when,row);
  }
  out.flush();
 }
}
"""
def java(t,c,seen,y):
    path=Path(__file__).with_name('WindowMatrix34.java')
    with tempfile.TemporaryDirectory() as d:
        z=Path(d,'Driver34.java');z.write_text(DRIVER+'\n'+path.read_text().replace('public final class WindowMatrix34', 'final class WindowMatrix34'))
        a=np.empty(len(t),dtype=[('id','>i8'),('cut','>i8'),('when','>i8'),('draw','u1',(10,))])
        a['id']=t;a['cut']=c;a['when']=seen;a['draw']=y
        stream=len(t).to_bytes(4,'big')+a.tobytes()
        raw=subprocess.check_output(['java',str(z),*map(str,WINDOWS)],input=stream)
        return np.frombuffer(raw,dtype='>i4').reshape(-1,806)
def prefix(ids,n):
    return np.vstack([np.zeros((1,n),int),
            np.cumsum(np.eye(n,dtype=np.int8)[ids].sum(1),axis=0)])
def make(y):
    r=y.argsort(1)
    terms=[(0,prefix(y+10*np.arange(10),100))]
    for lag in LAGS:terms.append((lag,prefix(r[:-lag]*10+r[lag:],100)))
    sign=np.sign(r[1:-1]-r[:-2])+1
    terms.append((2,prefix(sign*100+10*r[1:-1]+r[2:],300)))
    return terms
def score(u,w,prev,now):
    n=len(u);a=u.reshape(n,8,10,10);ix=np.arange(n)[:,None]
    freq=(a[:,0]+1.)/(w+10)
    flows=np.stack([(a[:,1+j][ix,now]+1.)/(w-lag+10) for j,lag in enumerate(LAGS)],axis=1)
    cond=a[:,5:][ix,np.sign(now-prev)+1,now]
    totals=cond.sum(2,keepdims=True)
    smoothed=(cond+10*flows[:,0])/(totals+10.)
    selected=smoothed/smoothed.sum(1,keepdims=True)
    boards=np.stack([freq,flows[:,0].transpose(0,2,1),flows.mean(1).transpose(0,2,1),selected.transpose(0,2,1)],1)
    need(np.max(abs(boards.sum(3)-1))<1e-10,'row')
    need(np.max(abs(boards[:,:3].sum(2)-1))<1e-10,'column')
    q=np.floor(boards*1.e9+.5).astype('int64')
    keys=now[:,None,None,:]-11*q
    tri=keys.argsort(3)[:,:,:,:3]
    mass=np.take_along_axis(q,tri,axis=3).sum(3)
    pos=mass.argmax(2)
    res=(pos<<10)|np.take_along_axis((1<<tri).sum(3),pos[:,:,None],axis=2)[:,:,0]
    rounded=res[:,:2].copy()
    integer=np.stack((a[:,0],a[:,1][ix,now].transpose(0,2,1)),1)
    need(np.array_equal(tri[:,:2],(now[:,None,None,:]-11*integer).argsort(3)[:,:,:,:3]),'within site')
    exact=np.take_along_axis(integer,tri[:,:2],axis=3).sum(3)
    pos=exact.argmax(2)
    need(np.all(np.take_along_axis(exact,(rounded>>10)[:,:,None],2)[:,:,0]==exact.max(2)),'changed outside tie')
    res[:,:2]=(pos<<10)|np.take_along_axis((1<<tri[:,:2]).sum(3),pos[:,:,None],axis=2)[:,:,0]
    signed=(a[:,1:5]/(w-np.array(LAGS))[None,:,None,None]-.10)
    need(np.abs(signed.sum(3)).max()<1e-10,'flow')
    return res,rounded,dict(conditional_zero=int((totals==0).sum()),queried=len(u)*10,
        min_support=int(totals.min()),median_support=float(np.median(totals)),
        negative_flow=int((signed<0).sum()))
def hit(z,y):
    return ((z&1023)>>np.take_along_axis(y,z>>10,axis=1))&1
def paired(a,b,h,k):
    return dict(changed=int((a!=b).sum()),saved=int((h<k).sum()),lost=int((h>k).sum()),net=int((k-h).sum()))
def main(path):
    t,c,seen,y=load(path);v=java(t,c,seen,y)
    terms=make(y);r=y.argsort(1)
    report={};n=0
    for j,w in enumerate(WINDOWS):
        ids=index(t,c,seen,w)[0]
        rows=v[v[:,0]==j]
        need(np.array_equal(ids,rows[:,1]),'eligibility')
        if len(ids)==0:report[str(w)]=None;continue
        n+=len(ids)
        ref=np.hstack([a[ids-lag]-a[ids-w] for lag,a in terms])
        need(np.array_equal(ref,rows[:,6:]),'counts')
        a,rounded,s=score(ref,w,r[ids-2],r[ids-1])
        need(np.array_equal(a,rows[:,2:6]),'proposals '+str(w))
        for start in range(0,len(ids),64):
            sl=slice(start,start+64)
            m,d,_,_=predict(y,r,ids[sl],w)
            act=(d<<10)|np.take_along_axis(m,d[:,:,None],2)[:,:,0]
            need(np.array_equal(a[sl,:2],act[:,[0,3]]),'window rule parity')
        h=hit(a,y[ids]);k=hit(rounded,y[ids])
        rounding={arm:paired(a[:,i],rounded[:,i],h[:,i],k[:,i]) for i,arm in enumerate(ARMS[:2])}
        report[str(w)]=dict(eligible=len(ids),support=s,rounded_minus_exact=rounding,hits=dict(zip(ARMS,h.sum(0).tolist())),
          flow_to_conditional=paired(a[:,1],a[:,3],h[:,1],h[:,3]),flow_to_multi=paired(a[:,1],a[:,2],h[:,1],h[:,2]))
    need(n==len(v),'complete')
    print(json.dumps(dict(scope='DEV_JAVA_PYTHON_414',source=hashlib.sha256(Path(__file__).with_name('WindowMatrix34.java').read_bytes()).hexdigest(),
        windows=report,rows=n,cells=n*800,actions=n*4,authorized=False,checks=['eligibility','counts','actions','missing','gap','order','snapshot_copy','permutation','window_rule_parity','rounding_only_at_tied_max']),indent=2,sort_keys=True))
if __name__=='__main__':main(sys.argv[1])
