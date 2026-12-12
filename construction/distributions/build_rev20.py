"""Repack the eleven committed plan directories. Optional --base uses the checked REV19 ZIP instead."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import argparse,io
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
EXPECTED='1575e80a99a5498872ae868c7dddb4b0686d72059bbded1b5fa4d847e8046895'
def run():
    parser=argparse.ArgumentParser()
    parser.add_argument('--base',type=Path,help='optional unchanged REV19.zip for sparse checkout')
    parser.add_argument('--out',type=Path,default=Path(PREFIX+'20.zip'))
    arg=parser.parse_args()
    files={}
    if arg.base:
        data=arg.base.read_bytes()
        if sha256(data).hexdigest()!='99fc702a0d7c9b847ac3fe2dc87a189a6efb7efc9c8effdffa83ddfbd220e241':raise ValueError('wrong REV19.zip')
        with ZipFile(io.BytesIO(data)) as z:
            files.update({n:z.read(n) for n in z.namelist() if n!="START_HERE.md"})
    for n in range(20 if arg.base else 10,21):
        plan=ROOT/'plans'/(PREFIX+str(n))
        sums=(plan/'SHA256SUMS').read_bytes()
        files[plan.name+'/SHA256SUMS']=sums
        for line in sums.decode().splitlines():
            digest,name=line.split('  ',1)
            content=(plan/name).read_bytes()
            if sha256(content).hexdigest()!=digest:raise ValueError('bad plan file '+name)
            files[plan.name+'/'+name]=content
    intro='# STARCORE\u3000从修订 20 开始\n\n[离线看板与检索](STARCORE_R34_4_FIELD294_REV20/INDEX.html) · [总入口和现状](STARCORE_R34_4_FIELD294_REV20/README.md) · [分项状态和责任批次](STARCORE_R34_4_FIELD294_REV20/STATUS.md) · [可复制执行指令](STARCORE_R34_4_FIELD294_REV20/EXECUTE.md) · [复核方法](STARCORE_R34_4_FIELD294_REV20/VERIFICATION.md)\n\n保留修订 10 到 20 十一个目录及其相对路径。只在修订 20 目录执行当前命令。完整方案不含 APK、签名及手机原始数据。\n'
    buf=io.BytesIO()
    with ZipFile(buf,'w') as z:
        for path in ['START_HERE.md']+sorted(files):
            info=ZipInfo(path,(2026,12,12,0,0,0))
            info.external_attr=0o100644<<16
            z.writestr(info,intro.encode() if path=='START_HERE.md' else files[path],compress_type=ZIP_DEFLATED,compresslevel=8)
    saved=buf.getvalue()
    with ZipFile(io.BytesIO(saved)) as z:
        if len(z.namelist())!=658 or z.testzip() is not None:raise ValueError('archive integrity')
    if arg.out.exists() and arg.out.read_bytes()!=saved:raise FileExistsError(arg.out)
    if not arg.out.exists():
        with arg.out.open('xb') as out:out.write(saved)
    actual=sha256(arg.out.read_bytes()).hexdigest()
    print(arg.out,len(saved),actual)
    if actual!=EXPECTED:print('Archive bytes differ. Check the compressor version and member digests before distribution.')
if __name__=='__main__':run()
