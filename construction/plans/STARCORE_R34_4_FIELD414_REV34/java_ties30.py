"""Replay one pinned Java ranking method on the frozen Rev29 proposal rows."""
import hashlib, json, subprocess, sys, tempfile
from pathlib import Path
import ties30 as t
from ties30 import f, np, need

PIN = '0ba95d03736e25ad8afccddb70712b000cd7a5e384c47eaa11d13bffcf6e0698'
SRC = 'app/src/main/java/com/ethk3/novaonepro/strategyv2/ReplayEvaluatorR27.java'
DRIVER = """import java.io.*;
class Probe30 {
    public static void main(String[] args) throws IOException {
        var in=new DataInputStream(new BufferedInputStream(System.in));
        var out=new BufferedOutputStream(System.out);
        double[] row=new double[10];
        int[] order=new int[10];
        for (int n=in.readInt();n>0;n--){
            for(int k=0;k<10;k++) row[k]=in.readDouble();
            top3(row,order);
            for(int k=0;k<3;k++) out.write(order[k]);
        }
        out.flush();
    }
    /*method*/
}
"""

def execute(root, rows):
    src=Path(root)
    if src.is_dir():
        src=src/SRC if (src/SRC).is_file() else src/Path(SRC).name
    data=src.read_bytes()
    need(hashlib.sha256(data).hexdigest()==PIN,'source pin')
    method='\n'.join(data.decode().splitlines()[603:611])
    # Validate every possible ordered pattern with three score levels and one close boundary.
    control=np.indices((3,)*10).reshape(10,-1).T+1.
    control/=control.sum(1,keepdims=True)
    edge=np.full((1,10),.1)
    edge[0,-1]=np.nextafter(.1,1.)
    edge[0,0]=np.nextafter(.1,0.)
    batch=np.vstack([rows,control,edge])
    payload=len(batch).to_bytes(4,'big')+batch.astype('>f8').tobytes()
    with tempfile.TemporaryDirectory() as d:
        driver=Path(d)/'Probe30.java'
        driver.write_text(DRIVER.replace('/*method*/',method))
        raw=subprocess.check_output(['java',str(driver)],input=payload,cwd=d,timeout=60)
    actual=np.frombuffer(raw,dtype=np.uint8).reshape(len(batch),3)
    expected=np.argsort(-batch,axis=1,kind='stable')[:,:3]
    need(np.array_equal(actual,expected),'Java disagrees with descending stable sort')
    return actual[:len(rows)],len(batch)-len(rows)

def compare(a,b,y):
    left,right=[(v==y[:,None]).any(1) for v in (a,b)]
    gain=int((right&~left).sum())
    loss=int((left&~right).sum())
    return dict(n=len(y),before=int(left.sum()),after=int(right.sum()),
        changed=int((np.sort(a,1)!=np.sort(b,1)).any(1).sum()),gain=gain,loss=loss,net=gain-loss)

def main(root,report):
    x,y,_=f.load414(report)
    old=json.loads((t.ROOT/'forge29.json').read_bytes())
    need(f.verify_clock(report)==old['clock_min_ms'],'clock')
    rows,orig,truth=[],[],[]
    for e in range(4):
        start=e*615
        k=start+465
        dev=slice(start,k)
        test=slice(k,k+150)
        rng=np.random.default_rng(np.random.SeedSequence([2940,0,e]))
        tape=[rng.permutation(len(pool)) for pool in f.POOL]
        ties=[np.argsort(rng.random((150,10)),axis=1) for _ in range(2)]
        site=ties[0][:,0]
        ii=np.arange(150)
        truth.append(y[test][ii,site])
        for arm in t.ARM:
            program,plan=t.refit(x[dev],y[dev],tape,arm)
            sel,pick,mass=f.act(program,x[test],ties)
            need(np.array_equal(sel,site) and np.all(mass<.34),'site or score')
            if arm!='uniform':
                record=old['chain'][e][arm]
                action=f.digest(np.column_stack((site,np.sort(pick,1))).tolist())
                need((plan,f.digest(program),action)==(record['plan'],record['model'],record['action_digest']),'frozen arm')
            p=np.full((150,10),.1*(1-sum(w for _,w in program)))
            for op,w in program:
                p[ii,f.eval_one(x[test],op)[ii,site]]+=w
            rows.append(p)
            orig.append(pick)
    truth=np.concatenate(truth)
    inputs=np.vstack(rows)
    original=np.vstack(orig)
    java,nctrl=execute(root,inputs)
    values=lambda choice:np.sort(np.take_along_axis(inputs,choice,1),1)
    need(np.array_equal(values(original),values(java)),'non-tie change')
    def split(arr):
        return {name:arr.reshape(4,len(t.ARM),150,3)[:,j].reshape(600,3) for j,name in enumerate(t.ARM)}
    a,b=split(original),split(java)
    arms={}
    for name in t.ARM:
        groups=[slice(k,k+150) for k in range(0,600,150)]
        arms[name]=dict(total=compare(a[name],b[name],truth),
            windows=[compare(a[name][g],b[name][g],truth[g]) for g in groups])
    pairs={key:compare(v['fixed'],v['index'],truth) for key,v in [('original',a),('java',b)]}
    print(json.dumps(dict(scope='METHOD_ONLY_FROZEN_SITES_DEV',source_sha256=PIN,
        dev_rows=len(inputs),controls=nctrl,stable_sort_disagreements=0,score_changes=0,
        original_to_java=arms,fixed_to_index=pairs),indent=2))

if __name__=='__main__':main(*sys.argv[1:])
