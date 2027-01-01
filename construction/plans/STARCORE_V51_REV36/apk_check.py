"""Rev36 S08. Read a real release and a pinned predecessor. No signing, install or network."""
import argparse
from datetime import date
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile

APP = 'com.starcore.research.r13'
CERT = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
PLAN24 = '932a83f347b49353f8639c205fcf583885ea9213'
SUM24 = '16f8ee759565eccebbb9d38876e68d09abad339330c7b379dd7cce5a6e39e4d6'
CONTRACT = '0cbc3c40486fe62eaee7b86bbc0de3b50fb0b4f005d70f705471080c69444df6'
ARCHIVE = {'construction-current-IDENTITY.json','construction-current-REQUIREMENTS_1832.csv',
           'construction-current-CARDS_299.csv','construction-current-SUBITEMS.csv'}
FILES = ('apksigner', 'lib/apksigner.jar', 'aapt2')
LABEL = re.compile(rb'R34\.2-B12-20[0-9]{2}-[0-9]{2}-[0-9]{2}-[0-9]{9}(?![0-9])')


class Reject(ValueError):
    pass


def need(ok, reason):
    if not ok:
        raise Reject(reason)


def fields(d, **want):
    for key, val in want.items():
        need(type(d) is dict and key in d and type(d[key]) is type(val) and d[key] == val,
             'MISMATCH_' + key)


def parse(raw):
    def unique(pairs):
        obj = dict(pairs)
        need(len(obj) == len(pairs), 'DUPLICATE_JSON_KEY')
        return obj
    return json.loads(raw, object_pairs_hook=unique,
                      parse_constant=lambda _: need(False, 'NON_FINITE'))


def sha(b):
    return hashlib.sha256(b).hexdigest()


def digest(p):
    need(p.is_file() and not p.is_symlink() and p.stat().st_size > 0, 'FILE')
    with p.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def hexid(v, n=64):
    return type(v) is str and re.fullmatch('[0-9a-f]{%d}' % n, v)


def validate_pins(raw, expected):
    need(hexid(expected) and sha(raw) == expected, 'EXTERNAL_PIN')
    p = parse(raw)
    fields(p, schema='STARCORE_S08_APK_PINS_1', certificateSha256=CERT)
    for k in ('sourceCommit','sourceTree','planCommit','controllerCommit'):
        need(hexid(p[k], 40), 'BAD_' + k)
    for k in ('manifestSha256','previousSha256','w09LockSha256','trainingRuleSha256','planSealSha256'):
        need(hexid(p[k]), 'BAD_' + k)
    need(type(p['ciRun']) is str and re.fullmatch('[1-9][0-9]*', p['ciRun']), 'RUN')
    need(set(p['tools']) == set(FILES) and all(hexid(p['tools'][k]) for k in FILES), 'TOOLS')
    high = p['versionCeilings']
    need(type(high) is dict and set(high) == {'source','overlay','release','reserved','installed'}
         and all(type(v) is int and 0 <= v <= 999999999 for v in high.values())
         and high['source'] >= 577311422, 'CEILINGS')
    need(type(p['previousVersion']) is int and 0 < p['previousVersion'] <= max(high['overlay'], high['release'], high['installed']), 'PRIOR_VERSION')
    need(type(p['versionCode']) is int and max(high.values()) < p['versionCode'] <= 999999999, 'VERSION')
    return p


def manifest(raw, p):
    need(sha(raw) == p['manifestSha256'], 'MANIFEST_SHA')
    m = parse(raw)
    fields(m, applicationId=APP, compileSdk=36, minSdk=21, targetSdk=28,
           databaseName='binance_k3_nova_one_pro_v57.db', versionCode=p['versionCode'],
           releaseMode='CONTROLLED_CANDIDATE_MODEL_NOT_PROVEN', gameCode='Binance1-PK10')
    fields(m['schema'], userVersion=36)
    v = m['versionName']
    need(LABEL.fullmatch(v.encode('ascii')) and v.endswith('-' + str(m['versionCode'])), 'LABEL')
    date.fromisoformat(v.split('B12-')[1][:10])
    return v


def signer(out):
    keys = re.findall(r'^Signer #([0-9]+) certificate SHA-256 digest: (.+)$', out, re.M)
    need(keys == [('1', CERT)] and re.findall(r'^Number of signers: (.+)$', out, re.M) == ['1'],
         'ORIGINAL_SIGNER')
    need('Verifies' in out.splitlines(), 'SIGNATURE_STATUS')


def metadata(badging, tree, code, name=None):
    lines = badging.splitlines()
    packages = [s for s in lines if s.startswith('package:')]
    need(len(packages) == 1 and packages[0] == lines[0], 'PACKAGE_COUNT')
    attrs = re.findall(r"\b([a-zA-Z0-9_]+)='([^']*)'", packages[0])
    need(len(attrs) == len(dict(attrs)), 'PACKAGE_DUPLICATE')
    pkg = dict(attrs)
    fields(pkg, name=APP, versionCode=str(code))
    need('split' not in pkg and 'versionCodeMajor' not in pkg, 'SPLIT_OR_MAJOR')
    need('application-debuggable' not in badging and 'application-testOnly' not in badging, 'DEBUG_OR_TEST')
    need(len(re.findall(r'^\s*E: application\b', tree, re.M)) == 1, 'MANIFEST_TREE')
    need(not re.search(r'\bA:\s+(?:android:)?(?:split|versionCodeMajor|isSplitRequired|sharedUserId)\b', tree),
         'UNEXPECTED_MANIFEST')
    for line in tree.splitlines():
        if re.search(r'\bA:\s+android:(?:debuggable|testOnly)\b', line):
            need(re.fullmatch(r'(?:\(type 0x12\))?(?:false|0|0x0+)', line.partition('=')[2].strip()), 'DEBUG_OR_TEST')
    if name is not None:
        fields(pkg, versionName=name)
        for key, v in [('sdkVersion','21'), ('targetSdkVersion','28')]:
            need(re.findall('^' + key + r":\s*'([0-9]+)'\s*$", badging, re.M) == [v], 'SDK_' + key)
        need(pkg.get('compileSdkVersion') == '36' or
             re.search(r'android:compileSdkVersion(?:\(0x[0-9a-fA-F]+\))?=(?:36|0x24)\b', tree), 'SDK_COMPILE')
    return pkg['versionName']


def check_tools(bt, p):
    for name in FILES:
        f = bt / name
        need(f.resolve() == f and digest(f) == p['tools'][name], 'SDK_TOOL')


def run(bt, tool, *args):
    # Dedicated Linux verifier. Never inherit signing or arbitrary Java option variables.
    env = {'PATH': '/usr/bin:/bin', 'LC_ALL':'C.UTF-8'}
    if 'JAVA_HOME' in os.environ:
        env['JAVA_HOME'] = os.environ['JAVA_HOME']
        env['PATH'] = str(Path(env['JAVA_HOME'])/'bin') + ':' + env['PATH']
    result = subprocess.run([bt/tool, *args], env=env, stdin=subprocess.DEVNULL,
                            capture_output=True, timeout=180, check=False)
    need(result.returncode == 0, 'SDK_FAILED_' + tool)
    return result.stdout.decode('utf8')


def sdk(bt, apk, code, name=None):
    # Full default Android range plus signer readback on both sides of scheme changes.
    for api in (None, 21, 24, 28, 33, 35):
        limits = [] if api is None else ['--min-sdk-version',str(api),'--max-sdk-version',str(api)]
        signer(run(bt,'apksigner','verify','--verbose','--print-certs',*limits,apk))
    return metadata(run(bt,'aapt2','dump','badging',apk),
                    run(bt,'aapt2','dump','xmltree','--file','AndroidManifest.xml',apk), code, name)


def dex(z, expected):
    names = [i for i in z.namelist() if i.lower().endswith('.dex')]
    need(names and set(names) == {'classes' + (str(i) if i > 1 else '') + '.dex'
                                for i in range(1, len(names)+1)}, 'DEX_SET')
    versions = set()
    for n in names:
        raw = z.read(n)
        need(raw.startswith(b'dex\n'), 'DEX_HEADER')
        versions.update(LABEL.findall(raw))
    need(versions == {expected.encode('ascii')}, 'DEX_VERSION')


def assets(apk, p, ci, name):
    with ZipFile(apk) as z:
        need(len(z.namelist()) == len(set(z.namelist())) and
             all(i.orig_filename == i.filename and not i.flag_bits & 1 for i in z.infolist())
             and z.testzip() is None, 'APK_MEMBERS')
        dex(z, name)
        for abi in ('arm64-v8a','armeabi-v7a','x86_64'):
            need(z.read('lib/'+abi+'/libstarcore_board_r35.so').startswith(b'\x7fELF'), 'NATIVE_BOARD')
        def read(n):
            path = 'assets/diagnostics/' + n
            need(0 < z.getinfo(path).file_size <= 64 << 20, 'ASSET_SIZE')
            return z.read(path)
        a, b, c = [parse(read(k+'.json')) for k in
                   ('build-identity-r31','build-identity-r334','construction-rev35')]
        origin = dict(sourceCommit=p['sourceCommit'], sourceTree=p['sourceTree'])
        for d in (a,b):
            fields(d, source_commit=p['sourceCommit'], source_tree=p['sourceTree'], source_dirty=False)
            need(not {'inspectionOnly','overlayVerification','fieldExecutionR344'}.intersection(d), 'ROLE')
        fields(a, format='R31_BUILD_IDENTITY_V1')
        fields(b, schema='STARCORE_R33_4_BUILD_IDENTITY_1')
        fields(b['checkoutBytes'], headBytesVerified=True, untrackedProductInputs=0)
        fields(c, **origin, format='REV35_BUILD_1', role='W_CANDIDATE', app=APP, wave='W10',
               wavePlan=PLAN24, versionCode=p['versionCode'], releaseSha256=p['manifestSha256'])
        need(set(c['historicalAssets']) == ARCHIVE and
             all(sha(read(k)) == c['historicalAssets'][k] for k in ARCHIVE), 'R997_ARCHIVE')
        fields(parse(read('construction-current-IDENTITY.json')), **origin, buildInputsSha256=c['inputs'],
               requirements=1832, cards=299)
        wave = dict(planCommit=PLAN24, planSha256=SUM24, contractSha256=CONTRACT,
                    repairWave='W10', transportStage='B12', parentReceipt=p['w09LockSha256'])
        for d in (ci,b):
            fields(d, repairWaveR344=wave)
            fields(d['postDeliveryRepair'], versionCode=577311293,
                   ledgerCommit='c8d179800de9de678ed52ef229d32fbc160cdc6b')
            fields(d['fieldRepair211'], **origin, versionName=name, versionCode=p['versionCode'],
                   applicationId=APP, repairBatch='B11', transportStage='B12',
                   trainingRuleSha256=p['trainingRuleSha256'])
        fields(ci, postDeliveryRepair=b['postDeliveryRepair'], fieldRepair211=b['fieldRepair211'],
               planManifestSha256=b['plan_manifest_sha256'])
        fields(b['r342'], **origin, batch='B12', versionName=name, versionCode=p['versionCode'],
               schemaRevision=36)
        need(parse(read('build-identity-r342.json')) == b['r342'], 'R342_ASSET')


def verify(args):
    p = validate_pins(args.pins.read_bytes(), args.pins_sha256)
    here = Path(__file__).resolve().parent
    seals = (here/'SHA256SUMS').read_bytes()
    need(sha(seals) == p['planSealSha256'] and
         digest(here/'apk_check.py') + '  apk_check.py' in seals.decode().splitlines(), 'CONTROL_SEAL')
    folder, bt = args.folder.resolve(), args.build_tools.resolve()
    prior = args.previous.absolute()
    need(folder not in prior.resolve().parents and folder not in args.pins.resolve().parents
         and folder not in bt.parents and folder != bt, 'SEPARATE_TRUST_INPUTS')
    check_tools(bt, p)
    receipt = folder/'candidate.json'
    receipt_hash = digest(receipt)
    d = parse(receipt.read_bytes())
    e = d['_execution']
    fields(e, ticket='S08.1', appCommit=p['sourceCommit'], appTree=p['sourceTree'], planCommit=p['planCommit'])
    fields(d, previousMax=max(p['versionCeilings'].values()))
    def get(key):
        n = d[key]
        f = folder/n
        need(not Path(n).is_absolute() and f.resolve() == f and folder in f.parents and
             digest(f) == e['files'][n], 'REFERENCE_' + key)
        return f
    apk, man, ci_file, log = [get(k+'Ref') for k in ('apk','manifest','ci','log')]
    h = digest(apk)
    need(h == d['apkSha256'] and h != p['previousSha256'] and digest(prior) == p['previousSha256'], 'APK_DIGEST')
    name = manifest(man.read_bytes(), p)
    ci = parse(ci_file.read_bytes())
    fields(ci, schema='STARCORE_R33_4_RELEASE_BUILD_1', apkSha256=h, ciRun=p['ciRun'],
           sourceCommit=p['sourceCommit'], sourceTree=p['sourceTree'], sourceClean=True,
           sourceCleanBeforeBuild=True, sourceUnchangedDuringBuild=True, gradleRelease='PASS',
           identityError=None, buildLaunchError=None, exitCode=0, wrapperExitCode=0, gradleLogSha256=digest(log))
    old = sdk(bt, prior, p['previousVersion'])
    sdk(bt, apk, p['versionCode'], name)
    assets(apk, p, ci, name)
    check_tools(bt, p)
    need(digest(receipt) == receipt_hash and digest(prior) == p['previousSha256'] and
         digest(apk) == h and all(get(k+'Ref') for k in ('apk','manifest','ci','log')), 'INPUT_DRIFT')
    return dict(scope='OFFLINE_APK_ONLY', apkSha256=h, candidateSha256=receipt_hash,
                pinsSha256=args.pins_sha256, sourceCommit=p['sourceCommit'], sourceTree=p['sourceTree'],
                controllerCommit=p['controllerCommit'], ciRun=p['ciRun'], certificateSha256=CERT,
                applicationId=APP, versionCode=p['versionCode'], versionName=name, previousVersionName=old,
                previousVersion=p['previousVersion'], previousSha256=p['previousSha256'],
                previousMax=d['previousMax'], installationVerified=False, authorizationVerified=False,
                publicationVerified=False)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    for k in ('folder','pins','previous','build-tools'):
        ap.add_argument('--'+k, required=True, type=Path)
    ap.add_argument('--pins-sha256', required=True)
    try:
        print(json.dumps(verify(ap.parse_args()), sort_keys=True, ensure_ascii=True))
        return 0
    except Exception as err:
        print('APK_CHECK_FAILED', str(err) if isinstance(err, Reject) else type(err).__name__, file=sys.stderr)
        return 1


if __name__ == '__main__':
    sys.exit(main())
