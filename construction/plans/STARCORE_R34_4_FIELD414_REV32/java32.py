"""414 Java kernel initialization and training-stream cross. Only the pinned diagnostic driver is changed."""
from pathlib import Path
import subprocess,tempfile,hashlib,sys,json,re
from itertools import product,combinations
import kernel29 as k
from kernel29 import np,need
PINS={'kernel29.py':'dfc48d03178bdfcd902d359b4954e60e292ca16f6d73e283374182faa378dd98',
      'kernel29.json':'f6c94fef22e7adf9c496661fc610b6fc430ec337624aebbee86708ce47145b2b'}
ROOT=Path(__file__).resolve().parent
# Initialization, shuffle, dropout. In the first nine, the latter two use the original shared stream.
CELLS=[(i,t,t) for i,t in product(range(3),repeat=2)]+[(0,1,0),(0,0,1),(0,2,0),(0,0,2)]

def source(app):
    for fn,sig in PINS.items():need(hashlib.sha256((ROOT/fn).read_bytes()).hexdigest()==sig,fn)
    path=Path(app)/k.SRC
    if not path.is_dir():path=Path(app)
    bodies=[]
    for name,sig in k.PIN.items():
        data=(path/(name+'.java')).read_bytes()
        need(hashlib.sha256(data).hexdigest()==sig,name)
        if name in ('StatsR27','AtomNetR27','AtomNetTrainerR27','NumberRankerAdapterR30'):
            body=re.sub(r'(?m)^(?:package|import) [^;]+;', '',data.decode()).replace('public final class ','final class ')
            bodies.append(body)
    d=k.DRIVER
    edits=[
      ('static void train(int b,long seed)', '''static final DataOutputStream out=new DataOutputStream(new BufferedOutputStream(System.out));
 static void train(int b,long seed,long orderSeed,long dropSeed)'''),
      ('new StatsR27.SplitMix(seed+29);','''new StatsR27.SplitMix(dropSeed);
  StatsR27.SplitMix ord=new StatsR27.SplitMix(orderSeed);'''),
      ('int l=rng.nextInt(j+1);','int l=ord.nextInt(j+1); rng.nextInt(j+1);'),
      ('net.trainBatch(xx,yy,zz,.001,rng);','''net.trainBatch(xx,yy,zz,.001,rng);
    for(int t=0;t<m*(AtomNetR27.H1+AtomNetR27.H2);t++)ord.nextLong();
    check(ord.state-orderSeed==rng.state-dropSeed);'''),
      ('System.out.println("E "+epoch+" "+score+" "+nsteps+" "+win.updatesR24());',
       'out.writeDouble(epoch);out.writeDouble(score);out.writeDouble(nsteps);out.writeDouble(win.updatesR24());'),
      ('System.out.print(p[j]+(j==9?"\\n":" "));','out.writeDouble(p[j]);'),
      ('for(int b=0;b<3;b++)train(b,29001+b);',
       'for(int b=0;b<3;b++){'+''.join('train(b,29001L+b+%d,29030L+b+%d,29030L+b+%d);'%(101*i,101*j,101*l) for i,j,l in CELLS)+'}out.flush();')]
    for a,b in edits:
        need(d.count(a)==1,'harness drift')
        d=d.replace(a,b)
    first=d.index('public class Test29');stub=d.index('class Cooperative')
    return d[:stub]+'import java.nio.*;import java.nio.charset.*;import java.security.*;\n'+d[first:]+'\n'+d[stub:first]+'\n'.join(bodies)
def run(app,path):
    past,labels,_=k.load414(path)
    y=labels.reshape(3,820,10)[:,620:].reshape(-1,10)
    with tempfile.TemporaryDirectory() as tmp:
        f=Path(tmp)/'Test29.java';f.write_text(source(app))
        raw=subprocess.run(['java','-Xmx320m','-Dfile.encoding=UTF-8',str(f),'audit32'],input=k.build(past,labels),
                           stdout=subprocess.PIPE,check=True,timeout=240).stdout
    rows=np.frombuffer(raw,dtype='>f8').astype(float).reshape(3,len(CELLS),20004)
    need(np.isfinite(rows).all() and (rows[:,:,2]==324).all(),'steps')
    p=rows[:,:,4:].transpose(1,0,2).reshape(len(CELLS),600,10,10)
    need(np.allclose(p.sum(3),1) and np.min(p)>=0,'probability check')
    actions=[];summary={}
    for i,idx in enumerate(CELLS):
        score,d,m,h=k.metrics(p[i],y)
        actions.append((d,(1<<m).sum(1),h))
        meta=[dict(best_epoch=int(e),dev_ce=round(float(ce),8),executed_steps=int(n),restored_step=int(step))
              for e,ce,n,step in rows[:,i,:4]]
        summary[''.join(map(str,idx))]=dict(meta=meta,review=score)
    need(summary['000']==json.loads((ROOT/'kernel29.json').read_text())['joint'],'original 414 parity')
    def pair(i,j):
        d,a,h=actions[i];q,b,u=actions[j]
        change=(d!=q)|(a!=b)
        need(not ((h!=u)&~change).any(),'proposal identity')
        return [int(change.sum()),int((u&~h).sum()),int((h&~u).sum())]
    def grouped(edges):
        r=np.array([pair(i,j) for i,j in edges])
        return dict(pairs=len(r),changes=r[:,0].tolist(),mean_changes=round(float(r[:,0].mean()),6),
                    mean_hit_flips=round(float(r[:,1:].sum(1).mean()),6))
    by=np.array([summary[name]['review']['hits_by_window'] for name in list(summary)[:9]]).reshape(3,3,3)
    count=by.sum(2);mean=count.mean()
    mu=count.mean(1,keepdims=True)-mean;noise=count.mean(0,keepdims=True)-mean
    parts=np.array([(mu**2).mean(),(noise**2).mean(),((count-mean-mu-noise)**2).mean()])
    need(np.isclose(parts.sum(),count.var()),'variance')
    paths=by.reshape(9,3)
    leaders=[]
    for t in [1,2]:
        rank=paths[:,:t].sum(1);j=int(rank.argmax())
        leaders.append(dict(cell=list(summary)[j],past=int(rank[j]),ties=int((rank==rank[j]).sum()),
                            next=int(paths[j,t]),remaining=int(paths[j,t:].sum()),next_max=int(paths[:,t].max())))
    # Another diagnostic uses only this window's development loss to choose the configuration.
    dev=rows[:,:9,1].argmin(1)
    res={'scope':'JAVA_414_KERNEL_ONLY','promotions':0,'source_count':len(k.PIN),'original_verified':True,
      'stream_alignment':True,'cell_summary':summary,'table':count.tolist(),
      'mean_hits':round(float(mean),6),'window_mean':np.round(paths.mean(0),6).tolist(),
      'sum_of_squares_share':np.round(parts/parts.sum(),8).tolist(),
      'init_varied':grouped([(i,j) for i,j in combinations(range(9),2) if i%3==j%3]),
      'training_varied':grouped([(i,j) for i,j in combinations(range(9),2) if i//3==j//3]),
      'from_original':{list(summary)[i]:pair(0,i) for i in range(1,len(CELLS))},
      'forecast_mean9':k.metrics(p[:9].mean(0),y)[0],
      'dev_ce_pick':dict(cells=[list(summary)[i] for i in dev],hits=[int(paths[j,i]) for i,j in enumerate(dev)]),
      'leaders':leaders}
    return res

if __name__=='__main__':print(json.dumps(run(*sys.argv[1:]),sort_keys=True,indent=2,allow_nan=False))
