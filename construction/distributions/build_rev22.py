"""Repack the thirteen committed plan directories. Optional --base uses the checked REV21 ZIP instead."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import argparse,io
ROOT=Path(__file__).resolve().parents[1]
PREFIX='STARCORE_R34_4_FIELD294_REV'
EXPECTED='b25e4c4b596474f4ddb42484b69d2f6120b25a61248424357e4f670ada431102'
def run():
    parser=argparse.ArgumentParser()
    parser.add_argument('--base',type=Path,help='optional unchanged REV21.zip for sparse checkout')
    parser.add_argument('--out',type=Path,default=Path(PREFIX+'22.zip'))
    arg=parser.parse_args()
    files={}
    if arg.base:
        data=arg.base.read_bytes()
        if sha256(data).hexdigest()!='32a95dea7dbff039d9c06817273e442fc34f28bc6bb668c4e16da95fefd8a847':raise ValueError('wrong REV21.zip')
        with ZipFile(io.BytesIO(data)) as z:
            files.update({n:z.read(n) for n in z.namelist() if n!="START_HERE.md"})
    for n in range(22 if arg.base else 10,23):
        plan=ROOT/'plans'/(PREFIX+str(n))
        sums=(plan/'SHA256SUMS').read_bytes()
        files[plan.name+'/SHA256SUMS']=sums
        for line in sums.decode().splitlines():
            digest,name=line.split('  ',1)
            content=(plan/name).read_bytes()
            if sha256(content).hexdigest()!=digest:raise ValueError('bad plan file '+name)
            files[plan.name+'/'+name]=content
    intro='# STARCORE R34.4　从修订 22 开始\n\n[手机离线阅读与检索](STARCORE_R34_4_FIELD294_REV22/INDEX.html) · [施工提示词](STARCORE_R34_4_FIELD294_REV22/CODEX.txt) · [总入口](STARCORE_R34_4_FIELD294_REV22/README.md) · [十批分项](STARCORE_R34_4_FIELD294_REV22/STATUS.md) · [工程路径与实验](STARCORE_R34_4_FIELD294_REV22/ENGINEERING.md) · [验收与复核](STARCORE_R34_4_FIELD294_REV22/CHECKS.md)\n\n保留修订 10 到 22 十三个同级目录。只从修订 22 启动当前命令。目录中有候选代码和主机实验，不含新 APK、签名或手机原始数据。\n'
    buf=io.BytesIO()
    with ZipFile(buf,'w') as z:
        for path in ['START_HERE.md']+sorted(files):
            info=ZipInfo(path,(2026,12,12,0,0,0))
            info.external_attr=0o100644<<16
            z.writestr(info,intro.encode() if path=='START_HERE.md' else files[path],compress_type=ZIP_DEFLATED,compresslevel=8)
    saved=buf.getvalue()
    with ZipFile(io.BytesIO(saved)) as z:
        if len(z.namelist())!=749 or z.testzip() is not None:raise ValueError('archive integrity')
    if arg.out.exists() and arg.out.read_bytes()!=saved:raise FileExistsError(arg.out)
    if not arg.out.exists():
        with arg.out.open('xb') as out:out.write(saved)
    actual=sha256(arg.out.read_bytes()).hexdigest()
    print(arg.out,len(saved),actual)
    if actual!=EXPECTED:print('Archive bytes differ. Check the compressor version and member digests before distribution.')
if __name__=='__main__':run()
