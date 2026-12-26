#!/usr/bin/env python3
"""Generate report attachments from the complete construction ledgers; never infer acceptance."""
from pathlib import Path
import csv,gzip,hashlib,json,os,subprocess,re,io
ROOT=Path(__file__).resolve().parents[1]
source=ROOT/'construction/r997';out=ROOT/'app/build/generated/assets/r997/diagnostics'
out.mkdir(parents=True,exist_ok=True)
def read_ledger(name):
    # Only the tracked, compressed originals are build inputs. Reject a conflicting
    # local expansion even when Git ignores that path.
    plain = source / name
    archive = source / (name + '.gz')
    if archive.is_symlink() or not archive.is_file():
        raise SystemExit('R997_REQUIRED_ORIGINAL_MISSING:' + name)
    data = gzip.decompress(archive.read_bytes())
    if plain.is_symlink() or (plain.exists() and (not plain.is_file() or plain.read_bytes() != data)):
        raise SystemExit('R997_CONFLICTING_LEDGER_INPUT:' + name)
    return data


raw = read_ledger('REQUIREMENTS_LEDGER.csv')
rows=list(csv.DictReader(io.StringIO(raw.decode('utf-8-sig'))))
allowed={'未检查','未实现','实现错误','已修改待验证','验证失败','已验证','外部验收待完成'}
if len(rows)!=1832 or len({r['requirement_id'] for r in rows})!=1832:
    raise SystemExit('R997_COMPLETE_PLAN_DENOMINATOR_INVALID')
for row in rows:
    if row['current_status'] not in allowed:raise SystemExit('R997_REQUIREMENT_STATUS_INVALID')
    if hashlib.sha256(row['exact_requirement'].encode()).hexdigest()!=row['exact_requirement_sha256']:
        raise SystemExit('R997_ORIGINAL_REQUIREMENT_CHANGED:'+row['requirement_id'])
card_raw = read_ledger('CARD_LEDGER.csv')
subitems = (source/'SUBITEMS.csv').read_bytes()
cards=list(csv.DictReader(io.StringIO(card_raw.decode('utf-8-sig'))))
if len(cards)!=299 or len({c['card_id'] for c in cards})!=299:
    raise SystemExit('R997_COMPLETE_CARD_DENOMINATOR_INVALID')
for card in cards:
    if card['current_status'] not in allowed:raise SystemExit('R997_CARD_STATUS_INVALID')
    if hashlib.sha256(card['original_card'].encode()).hexdigest()!=card['original_card_sha256']:
        raise SystemExit('R997_ORIGINAL_CARD_CHANGED:'+card['card_id'])
# The source commit is recorded in generated assets, avoiding a commit/self-hash cycle.
# A recovered ZIP checkout uses a remotely verified receipt; an ordinary clean Git
# checkout uses its own HEAD. No user credential is read or written here.
paths=['app/src/main','app/build.gradle','build.gradle','settings.gradle','gradle.properties',
       'gradle','scripts','release','construction/r997/REQUIREMENTS_LEDGER.csv.gz',
       'construction/r997/CARD_LEDGER.csv.gz','construction/r997/SUBITEMS.csv']
listed=subprocess.check_output(['git','ls-files','-z','--',*paths],cwd=ROOT).decode().split('\0')
files={name:hashlib.sha256((ROOT/name).read_bytes()).hexdigest() for name in sorted(listed) if name and (ROOT/name).is_file()}
receipt=os.environ.get('STARCORE_SOURCE_RECEIPT','')
if receipt:
    remote=json.loads(Path(receipt).read_text())
    if remote.get('files')!=files:raise SystemExit('R997_REMOTE_BUILD_INPUT_DRIFT')
    commit,tree=remote['commit'],remote['tree']
else:
    if subprocess.check_output(['git','status','--porcelain','--',*paths],cwd=ROOT).strip():
        raise SystemExit('R997_UNCOMMITTED_BUILD_INPUTS_RELEASE_BLOCKED')
    commit=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
    tree=subprocess.check_output(['git','rev-parse','HEAD^{tree}'],cwd=ROOT,text=True).strip()
if not re.fullmatch('[0-9a-f]{40}',commit) or not re.fullmatch('[0-9a-f]{40}',tree):
    raise SystemExit('R997_SOURCE_GIT_IDENTITY_INVALID')
identity={'format':'R997_CONSTRUCTION_LEDGER_NOT_FULL_ACCEPTANCE','requirements':1832,
          'states':{s:sum(r['current_status']==s for r in rows)for s in sorted(allowed)},
          'requirementLedgerSha256':hashlib.sha256(raw).hexdigest(),
          'subitemsSha256':hashlib.sha256(subitems).hexdigest(),
          'cards':299,'cardStates':{s:sum(c['current_status']==s for c in cards)for s in sorted(allowed)},
          'cardLedgerSha256':hashlib.sha256(card_raw).hexdigest(),
          'sourceCommit':commit,'sourceTree':tree,
          'buildInputsSha256':hashlib.sha256(json.dumps(files,sort_keys=True,separators=(',',':')).encode()).hexdigest(),
          'acceptanceBoundary':'HOST_REPLAY_IS_NOT_DEVICE_OR_NATURAL_FUTURE; PARTIAL_PARENT_STATUS_IS_NOT_COMPLETION'}
# R997 is an archival layer. The separate revision record is never a W release receipt.
role = os.environ.get('STARCORE_REV35_ROLE', 'DEVELOPMENT')
if role not in ('INSPECTION', 'OVERLAY', 'W_CANDIDATE', 'DEVELOPMENT'):
    raise SystemExit('REV35_UNKNOWN_ROLE')
release = json.loads((ROOT/'release/release_manifest.json').read_bytes())
wave = (ROOT/'release/repair_wave.txt').read_text().strip()
if not re.fullmatch('W(0[1-9]|10)', wave):
    raise SystemExit('REV35_WAVE')
build = dict(format='REV35_BUILD_1', role=role, wave=wave,
             plan='a9cffbd38e49663ef60cdd7834e1ed60474c2a1a',
             wavePlan='932a83f347b49353f8639c205fcf583885ea9213',
             sourceCommit=commit, sourceTree=tree,
             releaseSha256=files['release/release_manifest.json'],
             app=release['applicationId'] + ('.inspection' if role == 'INSPECTION' else ''),
             versionCode=release['versionCode'], inputs=identity['buildInputsSha256'],
             clock='PREVIOUS_PLANNED_STRICT_4000_ACK_5000_V1',
             originalFiles={k: files['construction/r997/'+k] for k in
                            ('REQUIREMENTS_LEDGER.csv.gz','CARD_LEDGER.csv.gz','SUBITEMS.csv')})
def encode(value):
    return (json.dumps(value,ensure_ascii=False,indent=2)+'\n').encode()


assets = {'construction-current-IDENTITY.json':encode(identity),
          'construction-current-REQUIREMENTS_1832.csv':raw,
          'construction-current-CARDS_299.csv':card_raw,
          'construction-current-SUBITEMS.csv':subitems}
build['historicalAssets'] = {path: hashlib.sha256(data).hexdigest() for path,data in assets.items()}
assets['construction-rev35.json'] = encode(build)
for name, data in assets.items():
    temporary = out.parent / (name+'.tmp')
    temporary.write_bytes(data)
    temporary.replace(out/name)
print('R997_CONSTRUCTION_ASSETS_GENERATED requirements=1832 statuses_preserved=TRUE')
