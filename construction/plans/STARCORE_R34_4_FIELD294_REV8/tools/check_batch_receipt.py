#!/usr/bin/env python3
"""Validate W-batch evidence bytes, card membership and producer/consumer joins."""
import argparse
from hashlib import sha256
import zipfile
import subprocess
import json
from pathlib import Path
import re
import sys

PLAN = Path(__file__).resolve().parents[1]
BASELINE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
SIGNER = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
COMMON = ('producer', 'consumer', 'negative')
PROTECT = ('before_export', 'after_export', 'user_saved_zip', 'repeat_export', 'upgrade_readback')


def must(condition, message):
    if not condition:
        raise ValueError(message)


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def no_duplicates(pairs):
    result = {}
    for name, value in pairs:
        must(name not in result, 'duplicate JSON key '+name)
        result[name] = value
    return result


def read_json(path):
    return json.loads(path.read_bytes(), object_pairs_hook=no_duplicates)


def digest(path):
    h = sha256()
    with path.open('rb') as reader:
        for chunk in iter(lambda: reader.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def read_ref(base, ref, identity, *, json_body=True):
    relative = Path(ref['path'])
    must(not relative.is_absolute() and '..' not in relative.parts, 'external reference')
    path = (base / relative).resolve()
    must(base in path.parents and path.is_file(), 'missing or external evidence '+str(path))
    must(path.stat().st_size > 0 and digest(path) == ref['sha256'], 'empty or changed artifact '+str(path))
    if not json_body:
        return path
    body = read_json(path)
    must(body['identity'] == identity, 'observation refers to a different release')
    return body


def release(identity):
    return {k: identity[k] for k in ('source','apk','signer','version')}


def report_evidence(base, ref):
    """Read the normal report ZIP saved by DocumentsUI; check its member manifest."""
    path = read_ref(base, ref, None, json_body=False)
    with zipfile.ZipFile(path) as z:
        names = z.namelist()
        must(len(names) == len(set(names)), 'duplicate ZIP member')
        members = [json.loads(line, object_pairs_hook=no_duplicates)
                   for line in z.read('ARCHIVE_MANIFEST.jsonl').splitlines()]
        rows = [row for row in members if row.get('kind') == 'member']
        must(len(rows) == len(names)-1 and {r['name'] for r in rows} ==
             set(names)-{'ARCHIVE_MANIFEST.jsonl'}, 'incomplete member manifest')
        for row in rows:
            with z.open(row['name']) as stream:
                h = sha256()
                for chunk in iter(lambda: stream.read(1 << 20), b''):
                    h.update(chunk)
            must(row['raw_sha256'] == h.hexdigest() and
                 row['raw_bytes'] == z.getinfo(row['name']).file_size, 'report member changed')
        src = json.loads(z.read('source-manifest.json'), object_pairs_hook=no_duplicates)
        sem = json.loads(z.read('R31_SEMANTIC_RECEIPT.json'), object_pairs_hook=no_duplicates)
        installed = src['verifiedInstallationR341']
        must(installed['state']=='VERIFIED_INSTALLATION' and installed['sourceCommit']==src['sourceCommit']==sem['sourceCommit']
             and src['snapshotSha256']==sem['snapshotSha256'] and re.fullmatch('[0-9a-f]{64}',src['snapshotSha256'])
             and re.fullmatch('[0-9a-f]{64}',sem['jobId']), 'unverified report installation/job/snapshot')
        measured = dict(source=installed['sourceCommit'], apk=installed['apkSha256'],
                        signer=installed['certificateSha256'], version=installed['installedVersionCode'])
        must(re.fullmatch('[0-9a-f]{40}', measured['source']) and re.fullmatch('[0-9a-f]{64}', measured['apk'])
             and measured['signer']==SIGNER and type(measured['version']) is int, 'report release identity')
    return measured,sem['jobId']


def verify_android(apk, measured, build_tools):
    if build_tools is None:
        return
    def output(program,*args):
        result=subprocess.run([str(build_tools/program),*map(str,args)],text=True,
                              stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
        must(result.returncode==0, program+' could not verify '+str(apk))
        return result.stdout
    signatures = re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$',
                            output('apksigner','verify','--verbose','--print-certs',apk),re.MULTILINE)
    must([s.lower() for s in signatures]==[measured['signer']], 'APK signed certificate')
    badging=output('aapt','dump','badging',apk)
    info=re.search(r"^package: name='([^']+)' versionCode='([0-9]+)'",badging,re.MULTILINE)
    must(info and info.group(1)=='com.starcore.research.r13' and int(info.group(2))==measured['version'],
         'APK package/version metadata')


UPGRADE_KEYS = {
    'r341_observation_database': ['singleton','identity'],
    'draws': ['issue','open_time','draw_hash_v2'],
    'v48_model_artifact': ['model_id','checksum'],
    'r26_certificate_protocol': ['certificate_id','protocol','evidence_digest'],
    'r27_holdout_exposure': ['block_id','policy_hash','looked_at'],
    'r26_certificate_revocation': ['certificate_id','reason','revoked_at'],
}


def external_report_matches(original, batch_root, expected_hash, job_id):
    path=original.resolve(strict=True)
    must(batch_root not in path.parents and path.is_file(), 'use the independently supplied field original')
    if digest(path)==expected_hash:
        return
    with zipfile.ZipFile(path) as archive:
        names=archive.namelist()
        must(len(names)==len(set(names)), 'duplicate field wrapper member')
        indices=[n for n in names if n.rsplit('/',1)[-1]=='index.json']
        must(len(indices)==1,'external field report does not match receipt')
        index=json.loads(archive.read(indices[0]),object_pairs_hook=no_duplicates)
        rows=[row for row in index['files'] if row['name']=='STARCORE_FULL_REPORT.zip']
        inner=[n for n in names if n.rsplit('/',1)[-1]=='STARCORE_FULL_REPORT.zip']
        must(len(rows)==len(inner)==1 and rows[0]['sha256']==expected_hash and index['jobId']==job_id
             and rows[0]['bytes']==archive.getinfo(inner[0]).file_size,'external field wrapper identity')
        h=sha256()
        with archive.open(inner[0]) as inp:
            for chunk in iter(lambda: inp.read(1 << 20), b''):
                h.update(chunk)
        must(h.hexdigest()==expected_hash,'external field original bytes')


def preservation(base, job, build_tools):
    ident=job['identity']
    sections={}
    raw_hashes=set()
    for kind in PROTECT:
        section=read_ref(base,job['preservation'][kind],ident)
        must(section['kind']==kind and section.get('result')=='PASS','preservation '+kind)
        original=read_ref(base, section['raw'], ident, json_body=False)
        must(section['raw']['sha256'] not in raw_hashes,'reused preservation observation')
        raw_hashes.add(section['raw']['sha256'])
        sections[kind]=(section,original)
    runs={}
    events=set()
    for kind in ('before_export','after_export','repeat_export'):
        sec=sections[kind][0]
        runs[kind]=report_evidence(base,sec['archive'])
        measured,job_id=runs[kind]
        raw=read_json(sections[kind][1])
        must(raw['jobId']==job_id and raw['apkSha256']==measured['apk'] and
             raw['archiveSha256']==sec['archive']['sha256'] and raw['operation']==kind,
             'export observation differs from actual report')
        read_ref(base,raw['eventOriginal'],ident,json_body=False)
        must(raw['eventOriginal']['sha256'] not in events,'same export event reused')
        events.add(raw['eventOriginal']['sha256'])
    old,first_job=runs['before_export']
    new,second_job=runs['after_export']
    again,third_job=runs['repeat_export']
    must(new==again==release(ident) and old['source']!=new['source'] and old['apk']!=new['apk']
         and old['version']<new['version'] and len({first_job,second_job,third_job})==3,
         'old/current/repeated export identity or job')
    if ident['wave']=='W01':
        previous_apk=read_ref(base,job['predecessorApk'],ident,json_body=False)
        must(job['predecessorApk']['sha256']==old['apk'],'installed previous APK bytes')
        verify_android(previous_apk,old,build_tools)
    # Provider receipt is generated by the existing successful SAF copy branch.
    saved=sections['user_saved_zip'][0]
    provider=read_json(sections['user_saved_zip'][1])
    saved_path=read_ref(base,saved['archive'],ident,json_body=False)
    must(saved_path!=(base/sections['after_export'][0]['archive']['path']).resolve(), 'provider archive reused private output path')
    must(provider['state']=='VERIFIED_READBACK' and provider['jobId']==second_job
         and provider['actualSha256']==saved['archive']['sha256']==sections['after_export'][0]['archive']['sha256']
         and provider['actualBytes']==saved_path.stat().st_size and provider['localReceiptDurable'] is True
         and provider['destination'].startswith('content://'),'saved provider ZIP readback')
    upgrade=read_json(sections['upgrade_readback'][1])
    devices=[]
    for name,release_info in [('beforeInstall',old),('afterInstall',new)]:
        dev=upgrade[name]
        must(type(dev['versionCode']) is int and dev['versionCode']==release_info['version']
             and dev['apkSha256']==release_info['apk'] and str(dev['uid']).isdigit(),'installed upgrade identity')
        devices.append(str(dev['uid']))
    must(devices[0]==devices[1] and nonempty(upgrade['databaseIdentity']), 'upgrade identity continuity')
    tables=upgrade['tables']
    for table,columns in UPGRADE_KEYS.items():
        stat=tables[table]
        n=stat['originalRows']
        must(type(n) is int and n>=0 and stat['columns']==columns and
             stat['scope']==('ORIGINAL_ROWS_READ_BACK' if n else 'NO_ORIGINAL_ROWS_IN_FIXTURE') and
             type(stat['missingRows']) is int and stat['missingRows']==0, 'upgrade row preservation '+table)
        if table=='r341_observation_database':
            must(n==1,'database singleton required')
    alpha=tables['v57_batch34_alpha_ledger_r930']
    must(type(alpha['originalRows']) is int and alpha['originalRows']>=0 and
         type(alpha['missingOrRegressed']) is int and alpha['missingOrRegressed']==0 and
         alpha['scope']=='FAMILY_INITIAL_ALPHA_AND_MONOTONE_INDEX','alpha ledger preservation')
    must(any(row['originalRows']>0 for name,row in tables.items() if name in (*UPGRADE_KEYS,'v57_batch34_alpha_ledger_r930') and name!='r341_observation_database'),
         'only database identity, nonempty business fixture still required for overlay regression')
    field=job['fieldStatus']
    must(field in ('AWAITING_NEW_REPORT','SEPARATE_FIELD_EVIDENCE'),'field status')
    return old,(first_job,second_job,third_job)


def local_check(receipt, build_tools=None):
    base = receipt.resolve().parent
    job = read_json(receipt)
    identity = job['identity']
    wave = identity['wave']
    must(re.fullmatch('W(0[1-9]|10)', wave), 'wave')
    for key, size in [('source', 40), ('apk', 64)]:
        must(re.fullmatch('[0-9a-f]{'+str(size)+'}', identity[key]), key)
    must(identity['signer'] == SIGNER, 'original release signer identity required')
    must(type(identity['version']) is int and identity['version'] > 577311296, 'version')
    apk=read_ref(base, job['apk'], identity, json_body=False)
    verify_android(apk,release(identity),build_tools)
    must(job['apk']['sha256'] == identity['apk'], 'actual APK')
    cards = read_json(PLAN/'audit/repair_cards.json')
    needed = {c['id'] for c in cards if c['wave'] == wave}
    ids = [row['id'] for row in job['cards']]
    must(needed and len(ids) == len(set(ids)) and set(ids) == needed, 'incomplete or duplicate batch cards')

    for row in job['cards']:
        seen = {}
        for kind in COMMON:
            event = read_ref(base, row[kind], identity)
            must(event['id'] == row['id'] and event['kind'] == kind and nonempty(event['entry']),
                 'wrong card, event kind or runtime entry')
            read_ref(base, event['raw'], identity, json_body=False)
            must(nonempty(event['objectKey']) and nonempty(event['run']), 'empty recorded evidence')
            seen[kind] = event
        a, b, n = (seen[k] for k in COMMON)
        must(a['outcome'] == 'ACCEPTED' and b['outcome'] == 'READ_BACK', 'positive acceptance or readback failed')
        must(a['run'] == b['run'] and a['objectKey'] == b['objectKey'] and a['valueHash'] == b['valueHash']
             and re.fullmatch('[0-9a-f]{64}', a['valueHash']), 'producer/consumer join')
        must(a['entry'].strip() != b['entry'].strip() and a['raw']['sha256'] != b['raw']['sha256'],
             'independent consumer observation')
        must(n['outcome'] == 'REJECTED' and nonempty(n['reason'])
             and n['raw']['sha256'] not in (a['raw']['sha256'], b['raw']['sha256']), 'negative case missing')
    measured_predecessor,engineering_jobs=preservation(base,job,build_tools)
    predecessor = job['previous']
    if wave == 'W01':
        must(predecessor['source'] == BASELINE, 'W01 baseline')
    else:
        must(re.fullmatch('[0-9a-f]{40}', predecessor['source'])
             and re.fullmatch('[0-9a-f]{64}', predecessor['receiptSha256']), 'predecessor identity')
    must(identity['source'] != predecessor['source'], 'unchanged source commit')
    return job,measured_predecessor,engineering_jobs


def check(receipt, previous=None, build_tools=None, field_report=None):
    job,measured_predecessor,engineering_jobs = local_check(receipt,build_tools)
    identity, predecessor = job['identity'], job['previous']
    wave = identity['wave']
    if wave == 'W01':
        must(previous is None, 'unexpected W01 predecessor receipt')
    else:
        must(previous and digest(previous) == predecessor['receiptSha256'], 'previous receipt bytes required')
        prior = local_check(previous,build_tools)[0]['identity']
        must(release(prior)==measured_predecessor,'actual previous installed APK differs from previous receipt')
        must(prior['wave'] == f"W{int(wave[1:])-1:02d}" and prior['source'] == predecessor['source']
             and prior['version'] < identity['version'] and prior['apk'] != identity['apk'],
             'wrong predecessor')
    if job['fieldStatus']=='SEPARATE_FIELD_EVIDENCE':
        must(field_report is not None,'independent field original required only for a field claim')
        proof=job['fieldEvidence']
        ref=proof['archive']
        base=receipt.resolve().parent
        observed,field_job=report_evidence(base,ref)
        must(observed==release(identity) and field_job not in engineering_jobs and nonempty(proof['definition'])
             and nonempty(proof['observationWindow']), 'separate field observation')
        external_report_matches(field_report,base,ref['sha256'],field_job)
    else:
        must(field_report is None,'field original supplied while field claim is pending')
    return {'wave':wave, 'cards':len(job['cards']), 'result':'RECEIPT_INTEGRITY_AND_JOINS_OK',
            'fieldStatus':job['fieldStatus'], 'androidApkVerification':'VERIFIED' if build_tools else 'NOT_RUN'}


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('receipt', type=Path)
    cli.add_argument('--previous', type=Path)
    cli.add_argument('--android-build-tools', type=Path, help='directory containing apksigner and aapt')
    cli.add_argument('--field-report', type=Path, help='independent original supplied outside this engineering packet; only for a field claim')
    args = cli.parse_args()
    try:
        print(json.dumps(check(args.receipt, args.previous,args.android_build_tools,args.field_report), ensure_ascii=False))
    except (ValueError, KeyError, TypeError, OSError, zipfile.BadZipFile, AttributeError, RuntimeError) as failure:
        sys.exit('REJECTED '+str(failure))
