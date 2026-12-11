#!/usr/bin/env python3
"""Exercise the shipped checker on local synthetic W01/W02 receipts and corrupted evidence."""
import argparse
from hashlib import sha256
import json
import io
import zipfile
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

BASE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
SIGNER = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
IDS = {'W01': ['A01', 'A02', 'A03'], 'W02': ['A04', 'A05', 'A06']}
PROTECT = ('before_export', 'after_export', 'user_saved_zip', 'repeat_export', 'upgrade_readback')


def hash_bytes(data):
    return sha256(data).hexdigest()


def encode(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True).encode('utf-8')


def write(base, name, data):
    path = base/name
    path.write_bytes(data)
    return {'path': name, 'sha256': hash_bytes(data)}


CHECK_IDS = [f'RSEC-{n:03}' for n in (*range(1,8),*range(9,45),48,*range(52,80),*range(301,325))]


def make_report(release, job, mutation=''):
    captured = 200 if 'after_export' in job else 300 if 'repeat_export' in job else 100
    if mutation=='time_reversed':captured=150
    installed={'state':'VERIFIED_INSTALLATION','sourceCommit':release['source'],'installedVersionCode':release['version'],
               'apkSha256':release['apk'],'certificateSha256':release['signer']}
    snapshot=hash_bytes((job+'db').encode())
    src=dict(sourceCommit=release['source'],verifiedInstallationR341=installed,snapshotSha256=snapshot)
    sem=dict(sourceCommit=release['source'],jobId=hash_bytes(job.encode()),snapshotSha256=snapshot)
    src['r341SqlObservationScope']=dict(databaseIdentity='foreign-db' if mutation=='db_replaced' else 'test-nonempty-db',
                                        scopeKind='SQL_SNAPSHOT',sqlWatermark=snapshot,sourceCommit=release['source'])
    sem['rawPayloadCoverageR341']=dict(snapshotSha256=snapshot,snapshotCapturedAt=captured,
                                       mode='FULL_RAW' if mutation=='wrong_profile' else 'DIAGNOSTIC')
    sem['checks']={k:dict(execution_state='EXECUTED',domain_outcome='OBSERVED',completes_contract=True) for k in CHECK_IDS}
    sem['checkAssessmentR342']=dict(execution={'EXECUTED':96},evidenceConclusion={'OBSERVED':96})
    if mutation=='catalog_missing':sem['checks'].pop('RSEC-301')
    if mutation=='catalog_alien':sem['checks']['RSEC-999']=sem['checks'].pop('RSEC-301')
    if mutation in ('false_summary','valid_before_errors'):
        sem['checks']['RSEC-018']=dict(execution_state='READ_ERROR',domain_outcome='READ_ERROR',completes_contract=False)
        if mutation=='valid_before_errors':
            sem['checkAssessmentR342']=dict(execution={'EXECUTED':95,'READ_ERROR':1},evidenceConclusion={'OBSERVED':95,'READ_ERROR':1})
    parts={'source-manifest.json':encode(src),'R31_SEMANTIC_RECEIPT.json':encode(sem)}
    header=encode(dict(kind='header',report_id='f'*64 if mutation=='alien_header' else sem['jobId']))
    footer=encode(dict(kind='footer',members=len(parts),evidence_complete=mutation!='unsealed'))
    parts['ARCHIVE_MANIFEST.jsonl']=b'\n'.join([header]+[encode(dict(kind='member',name=k,raw_sha256=hash_bytes(b),
                                    raw_bytes=len(b))) for k,b in parts.items()]+[footer])
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,'w') as archive:
        for k,v in parts.items():archive.writestr(k,v)
    return buf.getvalue()


def generate(folder, wave, previous=None):
    base = folder/wave
    base.mkdir()
    apk = write(base, 'synthetic.apk', ('fake, test only '+wave).encode())
    number = int(wave[1:])
    identity = dict(wave=wave, source=str(number)*40, apk=apk['sha256'], signer=SIGNER,
                    version=577311296+number)
    predecessor = dict(source=BASE)
    if previous:
        prior = json.loads(previous.read_bytes())['identity']
        predecessor = dict(source=prior['source'], receiptSha256=hash_bytes(previous.read_bytes()))
    job = dict(identity=identity, previous=predecessor, apk=apk, cards=[],
               preservation={}, fieldStatus='AWAITING_NEW_REPORT')
    job['deliveryState']='PUBLISHED_READBACK'
    payload=(base/apk['path']).read_bytes()
    remote=write(base,'public-download.apk',payload)
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,'w') as archive:archive.writestr('install.apk',payload)
    install=write(base,'public-install.zip',buf.getvalue())
    root='https://github.com/gtt46461-star/starcore-public-build/releases/download/test-'+wave+'/'
    job['publishedReadback']={key:dict(url=root+record['path'],httpStatus=200,fetchedAt=1000,file=record)
                              for key,record in [('apk',remote),('installZip',install)]}
    for card in IDS[wave]:
        row = {'id': card}
        for kind, outcome in [('producer','ACCEPTED'), ('consumer','READ_BACK'), ('negative','REJECTED')]:
            stem = card+'-'+kind
            event = dict(identity=identity, id=card, kind=kind, outcome=outcome, entry='Owner.'+kind,
                         run=wave+'/fixture', objectKey='key/'+card,
                         valueHash=hash_bytes(card.encode()), raw=write(base, stem+'.raw', stem.encode()))
            if kind == 'negative':
                event['reason'] = 'OUTSIDE_WINDOW'
            row[kind] = write(base, stem+'.json', encode(event))
        job['cards'].append(row)
    if previous:
        old=prior
    else:
        old_apk=write(base,'base-only-fixture.apk',b'test release preceding first W build')
        job['predecessorApk']=old_apk
        old=dict(source='a'*40,version=577311294,apk=old_apk['sha256'],signer=SIGNER)
    for kind in PROTECT:
        section=dict(identity=identity,kind=kind,result='PASS')
        details=dict(testOnly=True,observedOperation=kind)
        if kind in ('before_export','after_export','repeat_export'):
            arch=make_report(old if kind=='before_export' else identity, wave+kind)
            section['archive']=write(base,kind+'.zip',arch)
            details=dict(operation=kind,archiveSha256=hash_bytes(arch),jobId=hash_bytes((wave+kind).encode()),
                         apkSha256=(old if kind=='before_export' else identity)['apk'],
                         eventOriginal=write(base,kind+'.event-source',encode([wave,kind,'test event'])))
        elif kind=='user_saved_zip':
            copied=(base/'after_export.zip').read_bytes()
            section['archive']=write(base,'provider-copy.zip',copied)
            details=dict(state='VERIFIED_READBACK',jobId=hash_bytes((wave+'after_export').encode()),
                         actualSha256=hash_bytes(copied),actualBytes=len(copied),localReceiptDurable=True,
                         destination='content://fixture.tests/document/1')
        else:
            details=dict(beforeInstall=dict(apkSha256=old['apk'],versionCode=old['version'],uid=10034),
                         afterInstall=dict(apkSha256=identity['apk'],versionCode=identity['version'],uid=10034),
                         databaseIdentity='test-nonempty-db')
            keys={'r341_observation_database':['singleton','identity'],'draws':['issue','open_time','draw_hash_v2'],
                  'v48_model_artifact':['model_id','checksum'],'r26_certificate_protocol':['certificate_id','protocol','evidence_digest'],
                  'r27_holdout_exposure':['block_id','policy_hash','looked_at'],
                  'r26_certificate_revocation':['certificate_id','reason','revoked_at']}
            details['tables']={t:dict(originalRows=1,missingRows=0,columns=cols,scope='ORIGINAL_ROWS_READ_BACK')
                               for t,cols in keys.items()}
            details['tables']['v57_batch34_alpha_ledger_r930']=dict(originalRows=1,missingOrRegressed=0,
                                                             scope='FAMILY_INITIAL_ALPHA_AND_MONOTONE_INDEX')
        section['raw']=write(base,kind+'.raw',encode(details))
        job['preservation'][kind]=write(base,kind+'.json',encode(section))
    path = base/'receipt.json'
    path.write_bytes(encode(job))
    return path


def change(path, key, value):
    job = json.loads(path.read_bytes())
    row = job['cards'][0]
    if key in ('objectKey', 'raw', 'entry', 'consumer_outcome', 'producer_outcome', 'negative'):
        role = {'producer_outcome':'producer', 'negative':'negative'}.get(key, 'consumer')
        event = json.loads((path.parent/row[role]['path']).read_bytes())
        if key == 'raw':
            producer = json.loads((path.parent/row['producer']['path']).read_bytes())
            event['raw'] = producer['raw']
        else:
            event['outcome' if 'outcome' in key or key=='negative' else key] = value
        row[role] = write(path.parent, row[role]['path'], encode(event))
    elif key == 'remove':
        job['cards'].pop()
    elif key == 'duplicate':
        job['cards'][1] = row
    elif key == 'sha':
        row['producer']['sha256'] = 'a'*64
    elif key == 'version':
        job['previous']['source'] = 'e'*40
    elif key == 'external':
        row['producer']['path'] = '../W01/A01-producer.json'
    elif key == 'preserve':
        ref = job['preservation']['repeat_export']
        doc = json.loads((path.parent/ref['path']).read_bytes())
        doc['result']='FAILED'
        job['preservation']['repeat_export'] = write(path.parent, ref['path'], encode(doc))
    elif key in ('same_raw','same_apk','same_job','bad_provider','provider_cache','uid','wrong_before',
                 'not_zip','wrong_field','no_field','field_reused','valid_field','old_rows','shared_event'):
        sections=job['preservation']
        def sec(kind):
            return json.loads((path.parent/sections[kind]['path']).read_bytes())
        def replace(kind,obj):
            sections[kind]=write(path.parent,kind+'.json',encode(obj))
        if key=='old_rows':
            item=sec('upgrade_readback')
            original=json.loads((path.parent/item['raw']['path']).read_bytes())
            original['tables']['draws']['missingRows']=1
            item['raw']=write(path.parent,'lost-draws.raw',encode(original))
            replace('upgrade_readback',item)
        elif key=='shared_event':
            item=sec('repeat_export')
            body=json.loads((path.parent/item['raw']['path']).read_bytes())
            other=sec('after_export')
            body['eventOriginal']=json.loads((path.parent/other['raw']['path']).read_bytes())['eventOriginal']
            item['raw']=write(path.parent,'event-recycled.raw',encode(body))
            replace('repeat_export',item)
        elif key in ('same_raw','same_apk','same_job','wrong_before','not_zip'):
            kind='repeat_export' if key=='same_job' else 'before_export'
            obj=sec(kind)
            if key=='same_raw':
                obj['raw']=sec('after_export')['raw']
            elif key=='wrong_before':
                foreign=dict(source='a'*40,apk='a'*64,version=577311294,signer=SIGNER)
                obj['archive']=write(path.parent,'foreign.zip',make_report(foreign,'foreign'))
                measures=json.loads((path.parent/obj['raw']['path']).read_bytes())
                measures.update(jobId=hash_bytes(b'foreign'),archiveSha256=obj['archive']['sha256'],apkSha256=foreign['apk'])
                obj['raw']=write(path.parent,'foreign-observation.json',encode(measures))
                u=sec('upgrade_readback')
                evidence=json.loads((path.parent/u['raw']['path']).read_bytes())
                evidence['beforeInstall'].update(apkSha256=foreign['apk'],versionCode=foreign['version'])
                u['raw']=write(path.parent,'new-upgrade.raw',encode(evidence))
                replace('upgrade_readback',u)
            elif key=='not_zip':
                obj['archive']=write(path.parent,'invalid.zip',b'not a ZIP')
            else:
                obj['archive']=sec('after_export')['archive']
            replace(kind,obj)
        elif key in ('bad_provider','provider_cache','uid'):
            kind='upgrade_readback' if key=='uid' else 'user_saved_zip'
            obj=sec(kind)
            evidence=json.loads((path.parent/obj['raw']['path']).read_bytes())
            if key=='uid':
                evidence['afterInstall']['uid']=20034
            elif key=='bad_provider':
                evidence['actualSha256']='e'*64
            else:
                obj['archive']=sec('after_export')['archive']
            obj['raw']=write(path.parent,kind+'.raw',encode(evidence))
            replace(kind,obj)
        else:
            job['fieldStatus']='SEPARATE_FIELD_EVIDENCE'
            if key!='no_field':
                job['fieldEvidence']=dict(archive=sec('after_export' if key=='field_reused' else 'before_export')['archive'],
                                          definition='test only', observationWindow='one fixture')
                if key=='valid_field':
                    job['fieldEvidence']['archive']=write(path.parent,'separate-fixture-field.zip',
                                                        make_report(job['identity'],'separate-fixture-field-job'))
    elif key in ('valid_empty_optional','valid_empty_draws','missing_db_identity','empty_scope_lie','empty_business','missing_column','alpha_regression'):
        section_ref=job['preservation']['upgrade_readback']
        section=json.loads((path.parent/section_ref['path']).read_bytes())
        evidence=json.loads((path.parent/section['raw']['path']).read_bytes())
        tables=evidence['tables']
        def empty(name):
            tables[name]['originalRows']=0
            if 'columns' in tables[name]:
                tables[name]['scope']='NO_ORIGINAL_ROWS_IN_FIXTURE'
        if key in ('valid_empty_optional','empty_business','empty_scope_lie'):
            for t in tables:
                if t not in ('r341_observation_database','draws'):
                    empty(t)
            if key=='empty_business':empty('draws')
            if key=='empty_scope_lie':tables['r26_certificate_protocol']['scope']='ORIGINAL_ROWS_READ_BACK'
        if key=='valid_empty_draws':empty('draws')
        if key=='missing_db_identity':empty('r341_observation_database')
        if key=='missing_column':tables['draws']['columns']=['issue']
        if key=='alpha_regression':tables['v57_batch34_alpha_ledger_r930']['missingOrRegressed']=1
        section['raw']=write(path.parent,'upgrade-observations.raw',encode(evidence))
        job['preservation']['upgrade_readback']=write(path.parent,section_ref['path'],encode(section))
    elif key in ('catalog_missing','catalog_alien','wrong_profile','false_summary','alien_header','unsealed',
                 'db_replaced','time_reversed','valid_before_errors'):
        kind='before_export' if key=='valid_before_errors' else 'repeat_export'
        sec_ref=job['preservation'][kind]
        obj=json.loads((path.parent/sec_ref['path']).read_bytes())
        ident=job['identity'].copy()
        if kind=='before_export':
            # This mutator is used for W02. Read the actual earlier release recorded in its ordinary report.
            with zipfile.ZipFile(path.parent/obj['archive']['path']) as z:
                old=json.loads(z.read('source-manifest.json'))['verifiedInstallationR341']
            ident.update(source=old['sourceCommit'],version=old['installedVersionCode'],apk=old['apkSha256'])
        data=make_report(ident,job['identity']['wave']+kind,key)
        obj['archive']=write(path.parent,kind+'.zip',data)
        raw=json.loads((path.parent/obj['raw']['path']).read_bytes())
        raw['archiveSha256']=obj['archive']['sha256']
        obj['raw']=write(path.parent,obj['raw']['path'],encode(raw))
        job['preservation'][kind]=write(path.parent,sec_ref['path'],encode(obj))
    elif key in ('valid_candidate','bad_release_zip','private_release','published_alias','hardlink_provider'):
        if key=='valid_candidate':
            job['deliveryState']='CANDIDATE_ONLY'
            job.pop('publishedReadback')
        elif key=='published_alias':
            job['publishedReadback']['apk']['file']=job['apk']
        elif key=='private_release':
            job['publishedReadback']['apk']['url']='file:///tmp/cache.apk'
        elif key=='hardlink_provider':
            copy=path.parent/'provider-copy.zip'
            copy.unlink()
            copy.hardlink_to(path.parent/'after_export.zip')
        else:
            buf=io.BytesIO()
            with zipfile.ZipFile(buf,'w') as archive:archive.writestr('install.apk',b'other APK bytes')
            job['publishedReadback']['installZip']['file']=write(path.parent,'swapped.zip',buf.getvalue())
    elif key == 'corrupt':
        (path.parent/'A04-producer.raw').write_bytes(b'replaced')
    else:
        raise AssertionError(key)
    path.write_bytes(encode(job))


def main(plan):
    with TemporaryDirectory() as work:
        root=Path(work)
        local=root/'plan'
        (local/'tools').mkdir(parents=True)
        (local/'audit').mkdir()
        checker=local/'tools/check_batch_receipt.py'
        shutil.copyfile(Path(__file__).with_name(checker.name), checker)
        if plan:
            data=(plan/'audit/repair_cards.json').read_bytes()
            registry=json.loads(data)
            for wave, cards in IDS.items():
                assert {r['id'] for r in registry if r['wave']==wave}==set(cards), wave
        else:
            data=encode([dict(wave=wave,id=card) for wave,cards in IDS.items() for card in cards])
        (local/'audit/repair_cards.json').write_bytes(data)
        catalog=dict(checks=[dict(id=k) for k in CHECK_IDS])
        if plan:
            catalog=json.loads((plan/'audit/report_coverage.json').read_bytes())
            assert set(CHECK_IDS)=={r['id'] for r in catalog['checks']}
        (local/'audit/report_coverage.json').write_bytes(encode(catalog))
        facts={}
        cases=[('valid_W01','',None),('valid_W02','',None),('missing_card','remove',''),
               ('duplicate_card','duplicate',''),('wrong_key','objectKey','key/foreign'),
               ('same_reader','entry','  Owner.producer  '),('same_original','raw',''),
               ('altered_original','corrupt',''),('wrong_digest','sha',''),('previous_source','version',''),
               ('previous_bytes','',None),('invalid_previous','',None),('missing_previous','',None),
               ('positive_rejected','producer_outcome','REJECTED'),('readback_failed','consumer_outcome','FAILED'),
               ('negative_accepted','negative','ACCEPTED'),('outside_path','external',''),
               ('export_regression','preserve','')]
        cases += [(k,k,'') for k in ('same_raw','same_apk','same_job','bad_provider','provider_cache','uid','wrong_before',
                                      'not_zip','wrong_field','no_field','field_reused','old_rows','shared_event','valid_field')]
        cases += [(k,k,'') for k in ('valid_empty_optional','valid_empty_draws','missing_db_identity',
                                      'empty_scope_lie','empty_business','missing_column','alpha_regression')]
        cases += [(k,'valid_field','') for k in ('valid_field_wrapped','no_external_field',
                                            'other_external_field','self_field_reference')]
        cases += [('valid_previous_private_unavailable','',None)]
        cases += [(k,k,'') for k in ('catalog_missing','catalog_alien','wrong_profile','false_summary','alien_header',
                                      'unsealed','db_replaced','time_reversed','valid_before_errors')]
        cases += [(k,k,'') for k in ('valid_candidate','bad_release_zip','private_release','published_alias','hardlink_provider')]
        cases += [('unpublished_previous','',None)]
        for name,edit,value in cases:
            case=root/name
            case.mkdir()
            before=generate(case,'W01')
            if name=='unpublished_previous':
                change(before,'valid_candidate','')
            if name=='invalid_previous':
                change(before,'remove','')
            if name=='valid_previous_private_unavailable':
                change(before,'valid_field','')
                original=before.parent/'separate-fixture-field.zip'
                # Prior engineering evidence remains available after a private field workcopy is retired.
                original.unlink()
            after=generate(case,'W02',before)
            if edit:
                change(after,edit,value)
            if name=='previous_bytes':
                before.write_bytes(before.read_bytes()+b' ')
            args=[sys.executable,'-B',str(checker),str(before if name=='valid_W01' else after)]
            if name not in ('valid_W01','missing_previous'):
                args+=['--previous',str(before)]
            if name in ('valid_field','valid_field_wrapped','other_external_field','self_field_reference'):
                original=after.parent/'separate-fixture-field.zip'
                ref=case/'independent-input.zip'
                if name=='valid_field_wrapped':
                    body=original.read_bytes()
                    item=dict(name='STARCORE_FULL_REPORT.zip',bytes=len(body),sha256=hash_bytes(body))
                    index=dict(jobId=hash_bytes(b'separate-fixture-field-job'),files=[item])
                    with zipfile.ZipFile(ref,'w') as archive:
                        archive.writestr('report/index.json',encode(index))
                        archive.writestr('report/STARCORE_FULL_REPORT.zip',body)
                elif name=='self_field_reference':
                    ref=original
                elif name=='other_external_field':
                    shutil.copyfile(before.parent/'before_export.zip',ref)
                else:
                    shutil.copyfile(original,ref)
                args+=['--field-report',str(ref)]
            proc=subprocess.run(args,capture_output=True,text=True)
            if name.startswith('valid'):
                assert proc.returncode==0, (name,proc.stderr)
                assert json.loads(proc.stdout)['result']=='RECEIPT_INTEGRITY_AND_JOINS_OK'
                facts[name]='ACCEPT'
            else:
                assert proc.returncode!=0 and proc.stderr.startswith('REJECTED '), (name,proc)
                facts[name]='REJECT'
        assert list(facts.values()).count('REJECT')==50
        print(json.dumps({'scope':'SYNTHETIC_RECEIPT_CHECKER_ONLY','accepted':9,'rejected':50,'cases':facts}))


if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    default=Path(__file__).resolve().parents[1]
    cli.add_argument('--plan',type=Path,default=default if (default/'audit/repair_cards.json').is_file() else None)
    main(cli.parse_args().plan)
