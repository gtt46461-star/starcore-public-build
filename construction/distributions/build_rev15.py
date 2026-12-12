"""Repack the six committed plan directories. Optional --base uses the checked REV14 ZIP instead."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import argparse,io
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
EXPECTED='baf6239d5034f28a3be79d3e8b8a68bfc2ca2c81bc8f165481c97cc4d0648fcd'
def run():
    parser=argparse.ArgumentParser()
    parser.add_argument('--base',type=Path,help='optional unchanged REV14.zip for sparse checkout')
    parser.add_argument('--out',type=Path,default=Path(PREFIX+'15.zip'))
    arg=parser.parse_args()
    files={}
    if arg.base:
        data=arg.base.read_bytes()
        if sha256(data).hexdigest()!='cfe1f2a09de40b00e3ac3a80a260a6e05e784344475b3f7a855b42d7a516e97e':raise ValueError('wrong REV14.zip')
        with ZipFile(io.BytesIO(data)) as z:
            files.update({n:z.read(n) for n in z.namelist() if n!="START_HERE.md"})
    for n in range(15 if arg.base else 10,16):
        plan=ROOT/'plans'/(PREFIX+str(n))
        sums=(plan/'SHA256SUMS').read_bytes()
        files[plan.name+'/SHA256SUMS']=sums
        for line in sums.decode().splitlines():
            digest,name=line.split('  ',1)
            content=(plan/name).read_bytes()
            if sha256(content).hexdigest()!=digest:raise ValueError('bad plan file '+name)
            files[plan.name+'/'+name]=content
    intro='# STARCORE\u3000从修订 15 开始\n\n[总入口和现状](STARCORE_R34_4_FIELD294_REV15/README.md) · [十批详细施工表](STARCORE_R34_4_FIELD294_REV15/BATCHES.md) · [可复制执行指令](STARCORE_R34_4_FIELD294_REV15/EXECUTE.md) · [复核方法](STARCORE_R34_4_FIELD294_REV15/VERIFICATION.md)\n\n保留修订 10 到 15 六个目录及其相对路径。只在修订 15 目录执行当前命令。完整方案不含 APK、签名及手机原始数据。\n'
    buf=io.BytesIO()
    with ZipFile(buf,'w') as z:
        for path in ['START_HERE.md']+sorted(files):
            info=ZipInfo(path,(2026,12,12,0,0,0))
            info.external_attr=0o100644<<16
            z.writestr(info,intro.encode() if path=='START_HERE.md' else files[path],compress_type=ZIP_DEFLATED,compresslevel=8)
    saved=buf.getvalue()
    with ZipFile(io.BytesIO(saved)) as z:
        if len(z.namelist())!=406 or z.testzip() is not None:raise ValueError('archive integrity')
    if arg.out.exists() and arg.out.read_bytes()!=saved:raise FileExistsError(arg.out)
    if not arg.out.exists():
        with arg.out.open('xb') as out:out.write(saved)
    actual=sha256(arg.out.read_bytes()).hexdigest()
    print(arg.out,len(saved),actual)
    if actual!=EXPECTED:print('Archive bytes differ. Check the compressor version and member digests before distribution.')
if __name__=='__main__':run()
