"""Independent NumPy checks of the public six-band computation on permutations.
No private coefficients or historical performance data are used."""
from pathlib import Path
import subprocess,struct,tempfile
import numpy as np

def reference(y):
    n=len(y)
    p=y.argsort(1)
    u=p[-1]
    vel=u-p[-2]
    idx=np.arange(10)
    eye=np.eye(10)
    frames=[];support=[];turns=[]
    lo=0
    for hi in (6,24,96,384,1536,5000):
        w=y[max(0,n-hi):max(0,n-lo)].astype(int);lo=hi
        m=len(w)
        q=w.argsort(1)
        edges=max(0,m-1)
        support.extend([m,edges,edges,max(0,m-2),edges,edges,edges])
        # Contract by token for transport and by site for replacement.
        move=np.einsum('tki,tkj->ij',eye[q[:-1]],eye[q[1:]])
        repl=np.einsum('tdi,tdj->ij',eye[w[:-1]],eye[w[1:]])
        prob=(1+move)/(10+edges)
        heading=np.sign(q[1:-1]-q[:-2])
        count=np.zeros((10,10))
        for k in idx:
            mask=(heading==np.sign(vel[k])) & (q[1:-1]==u[k])
            count[k]=np.bincount(q[2:][mask],minlength=10)
        turns.extend(count.sum(1))
        adj=(np.abs(idx[None,:]-u[:,None])==1).astype(float)
        adj=adj/adj.sum(1,keepdims=True)
        back=(prob*prob.T)[u]; back/=back.sum(1,keepdims=True)
        base=np.zeros((10,10))
        frames.extend([(1+eye[w].sum(0))/(10+m),prob[u].T,
                       (1+repl[y[-1]])/(10+edges),
                       ((count+10*prob[u])/(10+count.sum(1,keepdims=True))).T if m>=3 else base,
                       (adj@prob).T,(prob@prob)[u].T,back.T])
    dif=idx[:,None]-u
    acc=vel-(p[-2]-p[-3])
    choose=(p[:-2]==p[-2]) & (p[1:-1]==u)
    counts=(eye[p[2:]]*choose[:,:,None]).sum(0).T
    frames.extend([1/(1+abs(dif-vel)),1/(1+abs(dif+vel)),
                   (np.sign(dif)==np.sign(vel)).astype(float),
                   1/(1+abs(dif-vel-acc)),(1+counts)/(10+counts.sum(0))])
    support.extend([1,1,1,1,n-2])
    x=np.stack(frames)
    x-=x.mean(1,keepdims=True);x-=x.mean(2,keepdims=True)
    return np.array(turns+support,dtype=int),x

def main():
    here=Path(__file__).resolve().parent
    root=here.parents[1]
    code=root/'app/src/main/java/com/ethk3/novaonepro/research/slowstage/PositionFieldsR35.java'
    rng=np.random.default_rng(41435)
    mats=[]
    for n in [12,13,20,23,24,25,26,27,47,48,63,64,95,96,97,98,99,240,241,383,384,385,386,387,1535,1536,1537,1538,1539,3400,4999,5000]:
        mats.append(rng.random((n,10)).argsort(1).astype('u1'))
    mats.extend([np.tile(np.arange(10,dtype='u1'),(5000,1)),
                 ((np.arange(10)+np.arange(5000)[:,None])%10).astype('u1'),mats[-1][::-1],mats[-1][:,::-1]])
    with tempfile.TemporaryDirectory() as t:
        subprocess.run(['javac','-d',t,str(code),str(here/'matrix/FieldProbe35.java')],check=True)
        raw=b''.join(struct.pack('>i',len(y))+y.tobytes() for y in mats)+bytes(4)
        data=subprocess.check_output(['java','-cp',t,'FieldProbe35'],input=raw)
    results=np.frombuffer(data,dtype=[('n','>i4',(107,)),('fields','>f8',(47,10,10))])
    worst=0.
    for y,o in zip(mats,results,strict=True):
        supports,x=reference(y)
        np.testing.assert_array_equal(supports,o['n'])
        np.testing.assert_allclose(x,o['fields'],rtol=0,atol=4e-15)
        for axis in (1,2):
            assert np.abs(o['fields'].sum(axis)).max()<4e-14
        worst=max(worst,np.abs(x-o['fields']).max())
    assert not np.allclose(results[-1]['fields'],results[-2]['fields'])
    print(f'SYNTHETIC_FIELD_DC cuts={len(results)} cells={len(results)*4700} max_abs={worst} counts_exact=True')
if __name__=='__main__':main()
