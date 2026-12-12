"""Repack the eight committed plan directories. Optional --base uses the checked REV16 ZIP instead."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import argparse,io
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
EXPECTED='aac7be9cb6882fd8323050c14d3d0ed5301ea203fe97ac1b08e73725728f5b5a'
def run():
    parser=argparse.ArgumentParser()
    parser.add_argument('--base',type=Path,help='optional unchanged REV16.zip for sparse checkout')
    parser.add_argument('--out',type=Path,default=Path(PREFIX+'17.zip'))
    arg=parser.parse_args()
    files={}
    if arg.base:
        data=arg.base.read_bytes()
        if sha256(data).hexdigest()!='a89a5df87b105c6313a390504d2fd24f77b3c48ff8325631ec181344a01a0217':raise ValueError('wrong REV16.zip')
        with ZipFile(io.BytesIO(data)) as z:
            files.update({n:z.read(n) for n in z.namelist() if n!="START_HERE.md"})
    for n in range(17 if arg.base else 10,18):
        plan=ROOT/'plans'/(PREFIX+str(n))
        sums=(plan/'SHA256SUMS').read_bytes()
        files[plan.name+'/SHA256SUMS']=sums
        for line in sums.decode().splitlines():
            digest,name=line.split('  ',1)
            content=(plan/name).read_bytes()
            if sha256(content).hexdigest()!=digest:raise ValueError('bad plan file '+name)
            files[plan.name+'/'+name]=content
    intro='# STARCORE\u3000从修订 17 开始\n\n[离线搜索](STARCORE_R34_4_FIELD294_REV17/INDEX.html) · [总入口和现状](STARCORE_R34_4_FIELD294_REV17/README.md) · [分项状态和责任批次](STARCORE_R34_4_FIELD294_REV17/STATUS.md) · [可复制执行指令](STARCORE_R34_4_FIELD294_REV17/EXECUTE.md) · [复核方法](STARCORE_R34_4_FIELD294_REV17/VERIFICATION.md)\n\n保留修订 10 到 17 八个目录及其相对路径。只在修订 17 目录执行当前命令。完整方案不含 APK、签名及手机原始数据。\n'
    buf=io.BytesIO()
    with ZipFile(buf,'w') as z:
        for path in ['START_HERE.md']+sorted(files):
            info=ZipInfo(path,(2026,12,12,0,0,0))
            info.external_attr=0o100644<<16
            z.writestr(info,intro.encode() if path=='START_HERE.md' else files[path],compress_type=ZIP_DEFLATED,compresslevel=8)
    saved=buf.getvalue()
    with ZipFile(io.BytesIO(saved)) as z:
        if len(z.namelist())!=505 or z.testzip() is not None:raise ValueError('archive integrity')
    if arg.out.exists() and arg.out.read_bytes()!=saved:raise FileExistsError(arg.out)
    if not arg.out.exists():
        with arg.out.open('xb') as out:out.write(saved)
    actual=sha256(arg.out.read_bytes()).hexdigest()
    print(arg.out,len(saved),actual)
    if actual!=EXPECTED:print('Archive bytes differ. Check the compressor version and member digests before distribution.')
if __name__=='__main__':run()
