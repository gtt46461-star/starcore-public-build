"""Verify an Android 14 overlay, its report through DocumentsUI and the ordinary background service."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import shutil
import sqlite3
import struct
import subprocess
import sys
import time
import uuid
import zipfile

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'r33'))

from b04_realtime_cases import continuity_provider
from b01_report_cases import instrument_command, verify_native_log

BYTES = 6241619968
BASELINE = "4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be"
PACKAGE = "com.starcore.research.r13"
DB = "binance_k3_nova_one_pro_v57.db"


def sized_prefix(source, dest):
    """Build an engineering fixture with equivalent file length and valid SQLite free pages."""
    shutil.copyfile(source,dest)
    with sqlite3.connect(dest) as conn:
        assert conn.execute("pragma page_size").fetchone() == (4096,)
        assert conn.execute("pragma auto_vacuum").fetchone() == (0,)
    original = dest.stat().st_size // 4096
    end = BYTES // 4096
    assert end*4096 == BYTES
    lock_page = (1 << 30)//4096 + 1
    count = end-original-1
    trunks = (count+1016)//1017
    leaves = iter(n for n in range(original+trunks+1,end+1) if n != lock_page)
    with dest.open('r+b') as file:
        file.seek(32)
        old_head, old_count = struct.unpack('>II',file.read(8))
        file.seek(28)
        file.write(struct.pack('>III',end,original+1,count+old_count))
        file.seek(0,2)
        import itertools
        for t in range(1,trunks+1):
            page = list(itertools.islice(leaves,1016))
            values = [original+t+1 if t<trunks else old_head,len(page),*page]
            file.write(struct.pack('>'+'I'*len(values),*values).ljust(4096,b'\0'))
        assert next(leaves,None) is None
        prefix = file.tell()
        file.truncate(BYTES)
    with sqlite3.connect(dest.resolve().as_uri()+'?mode=ro&immutable=1',uri=True) as conn:
        assert conn.execute('PRAGMA quick_check').fetchall() == [('ok',)]
    # Android receives only the nonzero prefix and extends its private file to the verified size.
    with dest.open('r+b') as file:
        file.truncate(prefix)


def main():
    parser=argparse.ArgumentParser()
    for flag in ('baseline','intermediate','candidate','tests','fixture','build','out'):
        parser.add_argument('--'+flag,type=Path,required=True)
    parser.add_argument('--pressure-tail', type=int, choices=(13,14),
                        help='offline A30 high cardinality and migration run on a fresh emulator')
    parser.add_argument('--pressure-rows',type=int,default=131072)
    args=parser.parse_args()
    sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'r342'))
    import report_ui_driver as driver
    from report_interactions import install_menu_navigator,open_report

    def shell(*params):
        return driver.adb('shell',*params).strip()

    def case(method,real=False,tag=None,options=(),phase=None):
        cmd=instrument_command(driver.DEVICE,method,"R344-field-"+uuid.uuid4().hex,real=real)
        if tag:
            token=base64.urlsafe_b64encode(json.dumps(dict(identity,case=tag)).encode()).decode()
            cmd[-1:-1]=['-e','field173Context',token,*options]
        elif options:
            cmd[-1:-1]=list(options)
        result=subprocess.run(cmd,capture_output=True,timeout=1200 if phase else 540)
        log=args.out/(method.split('#')[-1]+('-'+phase if phase else '')+'.log')
        log.write_bytes(result.stdout+result.stderr)
        verify_native_log(log.read_bytes())
        print('Passed',method,flush=True)

    def installed():
        path=shell('pm','path',PACKAGE).splitlines()[0].removeprefix('package:')
        return shell('pm','list','packages','-U',PACKAGE),shell('sha256sum',path).split()[0]

    def file_hash(path):
        with path.open('rb') as f:
            return hashlib.file_digest(f,'sha256').hexdigest()

    assert shell('getprop','ro.kernel.qemu')=='1' and shell('getprop','ro.build.version.sdk')=='34'
    build=json.loads(args.build.read_text())
    identity=dict(sourceCommit=build['sourceCommit'],sourceTree=build['sourceTree'],apkSha256=build['apkSha256'],
                  run=str(build['ciRun']),batch='FIELD_294')
    assert file_hash(args.baseline)==BASELINE and file_hash(args.candidate)==identity['apkSha256']
    args.out.mkdir(exist_ok=True,parents=True)
    driver.adb('root')
    driver.adb('wait-for-device')
    shell('cmd','connectivity','airplane-mode','enable')
    shell('svc','wifi','disable')
    shell('wm','size','480x850')
    shell('wm','density','195')
    assert 'Success' in driver.adb('install','-r',str(args.baseline))
    assert 'Success' in driver.adb('install','-r','-t',str(args.tests))
    before,digest=installed()
    assert BASELINE==digest
    uid=before.split('uid:')[-1]
    parent='/data/user/0/'+PACKAGE+'/databases'
    path=parent+'/'+DB
    shell('am','force-stop',PACKAGE)
    shell('mkdir','-p',parent)
    fixture=args.fixture
    population=None
    if args.pressure_tail:
        from population_r24 import make
        fixture=args.out/'pressure-source.db'
        population=make(args.fixture,fixture,args.pressure_tail,args.pressure_rows)
        (args.out/'population.json').write_text(json.dumps(population,sort_keys=True))
    def verify_load(phase):
        if population:
            encoded=base64.urlsafe_b64encode(json.dumps(population).encode()).decode()
            case('OverlayPopulationR24AndroidTest#reopenOriginalRows',True,
                 options=('-e','r24Population',encoded),phase=phase)
    prefix=fixture.with_name('field-sized-prefix.db')
    sized_prefix(fixture,prefix)
    driver.adb('push',str(prefix),path)
    shell('truncate','-s',str(BYTES),path)
    shell('chown','-R',uid+':'+uid,parent)
    shell('restorecon','-RF',parent)
    case('VivoReportOverlayTest#previousVersionOpensThePreservedHistory',True)
    verify_load('original')
    assert file_hash(args.intermediate)=='867b4c1d74f90500563194afdbc5924af8fb6ad275640efc9ed04dd55f3471b3'
    assert 'Success' in driver.adb('install','-r',str(args.intermediate))
    assert installed()==(before,file_hash(args.intermediate))
    case('VivoReportOverlayTest#overlayReadsThePreviousWrite',True)
    verify_load('intermediate')
    assert 'Success' in driver.adb('install','-r',str(args.candidate))
    assert installed()==(before,identity['apkSha256'])
    case('VivoReportOverlayTest#overlayReadsThePreviousWrite',True)
    verify_load('overlay')
    for method in ['ReportCheckSliceR344Test#damagedForeignAndExhaustedCursorsCannotComplete',
                   'ReportCheckSliceR344Test#sealedPrefixKeepsErrorsAndTextAfterClosingReader',
                   'ReportCheckSliceR344Test#completeCatalogSurvivesAnInterruptedLaterSection',
                   'DrawDependencyAndroidCP12Test#confirmedLiveRetriesRetainTheirExactObligationsWhenOriginalsAreMissing']:
        case(method)
    shell('pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    driver.commit=build['sourceCommit']
    driver.out={'reportReadbacks':[],'activeProfile':'COMPACT_DIAGNOSTIC'}
    install_menu_navigator(driver)
    started=time.monotonic()
    open_report(driver)
    ready=driver.wait_for_report('field295')
    ready_ms=int((time.monotonic()-started)*1000)
    record=driver.save_report(ready,'field295')
    elapsed=int((time.monotonic()-started)*1000)
    archive=driver.OUT/record['file']
    with zipfile.ZipFile(archive) as zipped:
        source=json.loads(zipped.read('source-manifest.json'))
        assert source['apkSha256']==identity['apkSha256'] and source['snapshotBytes']>=BYTES
        checks=json.loads(zipped.read('R31_SEMANTIC_RECEIPT.json'))['checks']
        missing=[key for key, value in checks.items() if not value['completes_contract']]
    assert elapsed<1_800_000 and record['checks']==96
    (args.out/'export.json').write_text(json.dumps(dict(record,readyMs=ready_ms,includingSafMs=elapsed,
            databaseBytes=source['snapshotBytes'],incompleteChecks=missing,scope=('OFFLINE_INDEXED_LOAD' if population else 'ARCHIVED_LAYOUT_SYNTHETIC_FREE_PAGES'),uid=uid),indent=2))
    if missing:
        raise RuntimeError('Incomplete check execution: '+','.join(missing))
    print('DocumentsUI readback',ready_ms,elapsed,flush=True)
    if population:
        # Never enable a live provider on a population containing synthetic openings.
        shell('am','force-stop',PACKAGE)
        verify_load('after-export')
        (args.out/'pressure-result.json').write_text(json.dumps(dict(identity,baseline=BASELINE,
            uid=uid,export=record['sha256'],scope='ISOLATED_PRESSURE_ONLY',independentFuture=False,
            formalSettlement=None,continuity='SEPARATE_UNSEEDED_SERVICE_RUN_REQUIRED'),sort_keys=True))
        return
    # This case uses the production connectivity gate even with a loopback provider.
    shell('cmd','connectivity','airplane-mode','disable')
    shell('svc','wifi','enable')
    shell('svc','data','enable')
    for attempt in range(60):
        networks=shell('dumpsys','connectivity')
        if any('Active default network:' in line and line.split(':',1)[1].strip().isdigit()
               for line in networks.splitlines()):
            break
        time.sleep(1)
    else:
        raise RuntimeError('Android has no active default network for the realtime service')
    with continuity_provider(driver.DEVICE,args.out/'continuity.json') as options:
        case('R344B04RealtimeNativeTest#normalServiceFreezesAndSettlesWhileActivityIsStopped',tag='activity-stopped',options=options)
    (args.out/'device.json').write_text(json.dumps(dict(identity,baseline=BASELINE,uid=uid,export=record['sha256']),indent=2))


if __name__=='__main__':
    main()
