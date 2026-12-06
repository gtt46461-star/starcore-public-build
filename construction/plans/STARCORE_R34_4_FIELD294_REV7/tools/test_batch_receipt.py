#!/usr/bin/env python3
"""Exercise the shipped checker on local synthetic W01/W02 receipts and corrupted evidence."""
import argparse
from hashlib import sha256
import json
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
    for kind in PROTECT:
        section = dict(identity=identity, kind=kind, result='PASS', raw=write(base, kind+'.raw', kind.encode()))
        job['preservation'][kind] = write(base, kind+'.json', encode(section))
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
        facts={}
        cases=[('valid_W01','',None),('valid_W02','',None),('missing_card','remove',''),
               ('duplicate_card','duplicate',''),('wrong_key','objectKey','key/foreign'),
               ('same_reader','entry','  Owner.producer  '),('same_original','raw',''),
               ('altered_original','corrupt',''),('wrong_digest','sha',''),('previous_source','version',''),
               ('previous_bytes','',None),('invalid_previous','',None),('missing_previous','',None),
               ('positive_rejected','producer_outcome','REJECTED'),('readback_failed','consumer_outcome','FAILED'),
               ('negative_accepted','negative','ACCEPTED'),('outside_path','external',''),
               ('export_regression','preserve','')]
        for name,edit,value in cases:
            case=root/name
            case.mkdir()
            before=generate(case,'W01')
            if name=='invalid_previous':
                change(before,'remove','')
            after=generate(case,'W02',before)
            if edit:
                change(after,edit,value)
            if name=='previous_bytes':
                before.write_bytes(before.read_bytes()+b' ')
            args=[sys.executable,'-B',str(checker),str(before if name=='valid_W01' else after)]
            if name not in ('valid_W01','missing_previous'):
                args+=['--previous',str(before)]
            proc=subprocess.run(args,capture_output=True,text=True)
            if name.startswith('valid'):
                assert proc.returncode==0, (name,proc.stderr)
                assert json.loads(proc.stdout)['result']=='RECEIPT_INTEGRITY_AND_JOINS_OK'
                facts[name]='ACCEPT'
            else:
                assert proc.returncode!=0 and proc.stderr.startswith('REJECTED '), (name,proc)
                facts[name]='REJECT'
        assert list(facts.values()).count('REJECT')==16
        print(json.dumps({'scope':'SYNTHETIC_RECEIPT_CHECKER_ONLY','accepted':2,'rejected':16,'cases':facts}))


if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    default=Path(__file__).resolve().parents[1]
    cli.add_argument('--plan',type=Path,default=default if (default/'audit/repair_cards.json').is_file() else None)
    main(cli.parse_args().plan)
