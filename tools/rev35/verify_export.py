#!/usr/bin/env python3
"""Standalone verifier for a complete Rev35 CP4 ZIP. Never extracts or updates a member."""
import argparse
import codecs
from collections import Counter
from datetime import datetime, timezone
from hashlib import sha256
import json
import math
from pathlib import Path
import re
import struct
import zipfile

JAVA = Path(__file__).resolve().parents[2] / 'app/src/main/java/com/ethk3/novaonepro'
PLAN = 'a9cffbd38e49663ef60cdd7834e1ed60474c2a1a'
ORIGINAL = 'e60d20a39ad3fcd6173761779d892e885d47242a'
WAVE = '932a83f347b49353f8639c205fcf583885ea9213'
ARMS = set('front slowbg expertbg pulsebg all inline evolve frozen'.split())
MANIFEST = 'ARCHIVE_MANIFEST.jsonl'


def need(ok, reason):
    if not ok:
        raise ValueError(reason)


def unique(pairs):
    result = {}
    for k, v in pairs:
        need(k not in result, 'duplicate JSON key ' + k)
        result[k] = v
    return result


class WireFloat(float):
    """Retain the source spelling of finite doubles for the Android JSON receipt."""
    def __new__(cls, token):
        value = float.__new__(cls, token)
        need(math.isfinite(value), 'nonfinite float')
        value.raw = str(token)
        return value


def parse(data):
    def reject(token):
        raise ValueError('invalid number ' + token)
    return json.loads(data, object_pairs_hook=unique, parse_constant=reject, parse_float=WireFloat)


def sha(data):
    return sha256(data).hexdigest()


def digest_file(path):
    digest = sha256()
    with path.open('rb') as f:
        for block in iter(lambda: f.read(1024 * 1024), b''):
            digest.update(block)
    return digest.hexdigest()


def verify_members(z):
    names = z.namelist()
    need(len(names) == len(set(names)) <= 32768 and MANIFEST in names, 'member set')
    need(all(re.fullmatch(r'[A-Za-z0-9_][A-Za-z0-9_.-]*', x) for x in names), 'member path')
    need(z.getinfo(MANIFEST).file_size <= 16 << 20, 'manifest limit')
    raw = z.read(MANIFEST).splitlines(keepends=True)
    header, *middle, footer = [parse(line) for line in raw]
    need(header['kind'] == 'header' and header['format'] == 'STARCORE_REPORT_CP4', 'format')
    need(footer['kind'] == 'footer' and sha(b''.join(raw[:-1])) == footer['manifest_body_sha256'],
         'manifest checksum')
    need(footer['evidence_complete'] is True and footer['checks_complete'] is True, 'incomplete archive')
    records = {}
    parts = 0
    waiting = []
    for row in middle:
        if row['kind'] == 'part':
            parts += 1
            need(row['name'] == f'P{parts:06}.bin' and row['bytes'] > 0 and
                 re.fullmatch('[0-9a-f]{64}', row['sha256']), 'source part descriptor')
            waiting.append(row['member'])
            continue
        name = row['name']
        need(row['kind'] == 'member' and name not in records and name != MANIFEST, 'member identity')
        need(row['part_count'] == len(waiting) and row['first_part'] == parts - len(waiting) + 1
             and all(k == name for k in waiting), 'source part order')
        waiting.clear()
        need(row['raw_bytes'] == z.getinfo(name).file_size, 'size ' + name)
        h = sha256()
        with z.open(name) as stream:
            for block in iter(lambda: stream.read(1024 * 1024), b''):
                h.update(block)
        need(h.hexdigest() == row['raw_sha256'], 'member digest ' + name)
        records[name] = row
    need(not waiting and len(records) == footer['members'] and parts == footer['parts']
         and set(records) == set(names) - {MANIFEST}, 'manifest closure')
    return records


R26_TRACE = 'r26/requirements_trace.json'
R26_CARDS = 'r26/unified_128_cards.json'
R26_REGISTRY = 'r26RegistrationR35'
R26_ORIGINALS = {
    R26_TRACE: (48176, 'b83a8c2003edb54287977c7b662f4e193c58dc5813d9051e7dbdf154e54e348a'),
    R26_CARDS: (225676, '9a13d4c94589ee2f2d88fc34f06fe3ed4136d0bf5e038f0d87e5587f8ad12055'),
}


def r26_canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(',', ':')).encode()


def r26_reference(manifest):
    assets = manifest.get('assets', {})
    need(isinstance(assets, dict), 'R26 asset map')
    if R26_REGISTRY not in manifest:
        need(not set(R26_ORIGINALS).intersection(assets), 'R26 unbound originals')
        return None
    encoded = manifest[R26_REGISTRY]
    need(isinstance(encoded, str) and len(encoded) <= 8192 and sha(encoded.encode()) ==
         '4eb83230442367aa3e58ce2088d6d84ddad8fc9ba7e4ee35fa678d68ae349d1b', 'R26 registration snapshot')
    for name, (size, digest) in R26_ORIGINALS.items():
        ref = assets.get(name)
        need(isinstance(ref, dict) and type(ref.get('bytes')) is int and ref['bytes'] == size
             and ref.get('sha256') == digest and ref.get('member') == 'construction-r26-' + digest + '.json',
             'R26 attachment ' + name)
    return parse(encoded)


def reopen_r26_registry(archive, manifest):
    """Reconstruct from the exact ZIP entries, independently of the Android aggregate."""
    registration = r26_reference(manifest)
    if registration is None:
        return

    def original(path):
        name = manifest['assets'][path]['member']
        size, digest = R26_ORIGINALS[path]
        need(archive.namelist().count(name) == 1 and archive.getinfo(name).file_size == size,
             'R26 raw member ' + path)
        raw = archive.read(name)
        need(sha(raw) == digest, 'R26 changed original ' + path)
        return parse(raw)

    trace, cards = original(R26_TRACE), original(R26_CARDS)
    need(r26_canonical(r26_registration(trace, cards)) == manifest[R26_REGISTRY].encode(),
         'R26 reconstructed originals')


def r26_registration(trace, cards):
    old, added = trace['P001_P124_original'], trace['P125_P156']
    need([r['id'] for r in old] == ['P%02d' % n for n in range(1, 125)], 'R26 previous IDs')
    ids = sorted(r['id'] for r in cards)
    wanted = {'R24-%03d' % k for k in range(1, 49)} | {'R26-%03d' % k for k in range(1, 17)}
    wanted.update('%s:R25-%03d' % (arm, k) for k in range(1, 33) for arm in 'AB')
    need(ids == sorted(wanted), 'R26 unified IDs')
    links = {r['id']: r['card'] for r in added}
    need(len(added) == 32 and links == {'P%d' % (124+i): 'A:R25-%03d' % i for i in range(1, 33)}
         and set(links.values()).issubset(ids), 'R26 additions')
    origins = Counter(row['origin'] for row in cards)
    fresh = sum(row['origin'] != 'R24' for row in cards)
    result = dict(schema='R35_R26_REGISTRATION_1', scope='ORIGINALS_ONLY_NOT_REVERIFIED',
                  traceSha256=R26_ORIGINALS[R26_TRACE][1], cardsSha256=R26_ORIGINALS[R26_CARDS][1],
                  cardIdsSha256=sha(r26_canonical(ids)), linksSha256=sha(r26_canonical(links)),
                  P001_P124=len(old), P125_P156=len(links),
                  byRequirementStatus=dict(Counter(v['implementation_status'] for v in old)),
                  byCardStatus=dict(Counter(v['status'] for v in cards)),
                  newCards=dict(origins, unified=len(ids), afterR24=fresh))
    return result


def build_assets(m, b):
    originals = b['historicalAssets']
    need(set(originals) == {'construction-current-' + key for key in
                             ['IDENTITY.json', 'REQUIREMENTS_1832.csv', 'CARDS_299.csv', 'SUBITEMS.csv']},
         'missing historical originals')
    assets = {'diagnostics/' + key: digest for key, digest in
              {**originals, 'construction-rev35.json': sha(m['rev35Build'].encode())}.items()}
    if r26_reference(m) is not None:
        assets.update({k: v[1] for k, v in R26_ORIGINALS.items()})
    return assets


def verify_apk(m, b, apk):
    # A matching file digest alone does not prove the embedded build payload
    # matches a re-serialized source manifest. Read the package independently.
    with zipfile.ZipFile(apk) as z:
        def original(name):
            member = 'assets/' + name
            need(z.namelist().count(member) == 1, 'APK original ' + name)
            return z.read(member)
        for name, expected in build_assets(m, b).items():
            body = original(name)
            ref = m['assets'][name]
            need(sha(body) == expected == ref['sha256'] and len(body) == ref['bytes'],
                 'APK original ' + name)
        source = parse(original('diagnostics/build-identity-r334.json'))
        need(source['source_dirty'] is False and source['source_tree'] == b['sourceTree']
             and source['source_commit'] == b['sourceCommit'], 'APK source tree')


def verify_build(m, expected, apk):
    raw = m['rev35Build'].encode()
    b = parse(raw)
    if expected:
        need(expected == m['sourceCommit'], 'wrong expected commit')
    if apk:
        need(digest_file(apk) == m['apkSha256'], 'wrong installed APK')
    need(b['plan'] == PLAN and b['wavePlan'] == WAVE and b['sourceCommit'] == m['sourceCommit']
         and b['releaseSha256'] == m['releaseSha256'], 'source binding')
    need(m['assets']['diagnostics/construction-rev35.json']['sha256'] == sha(raw), 'build asset')
    parts = ['STARCORE_REPORT_R35_1', PLAN, WAVE, b['wave'], b['app'], str(b['versionCode']),
             b['sourceCommit'], b['sourceTree'], b['releaseSha256'], m['generatedRuleSha256'],
             b['clock'], m['apkSha256'], m.get('signingCertificateSha256', ''), sha(raw)]
    need(sha('|'.join(parts).encode()) == m['rev35Fingerprint'], 'build fingerprint')
    if apk:
        verify_apk(m, b, apk)
    # ReportAttachmentClosureCP12 writes exactly one of the certificate digest
    # and the unavailable-state field. Neither branch confers release authority.
    installed = m.get('verifiedInstallationR341')
    need(isinstance(installed, dict) and installed.get('apkSha256') == m['apkSha256'],
         'installation APK binding')
    state = installed.get('state')
    result = {'commit': m['sourceCommit'], 'role': b['role'], 'identity': state, 'apk': m['apkSha256']}
    if state == 'VERIFIED_INSTALLATION':
        cert = m.get('signingCertificateSha256')
        need('signingCertificateState' not in m and isinstance(cert, str) and re.fullmatch('[0-9a-f]{64}', cert)
             and installed.get('certificateSha256') == cert
             and installed.get('sourceCommit') == m['sourceCommit']
             and type(installed.get('installedVersionCode')) is int
             and installed['installedVersionCode'] == b['versionCode']
             and installed.get('releaseManifestSha256') == b['releaseSha256'], 'installation binding')
        result.update(certificateState=state, certificateSha256=cert)
    else:
        need(state == 'UNVERIFIED_IDENTITY' and 'signingCertificateSha256' not in m
             and m.get('signingCertificateState') == 'MATCHED_RUNTIME_FINGERPRINT_UNAVAILABLE'
             and all(installed.get(k) is None for k in
                     ('sourceCommit', 'certificateSha256', 'installedVersionCode', 'releaseManifestSha256')),
             'unverified installation binding')
        result['certificateState'] = m['signingCertificateState']
    return result


def due(issue):
    need(re.fullmatch('2[0-9]{11}', issue) and 1 <= int(issue[8:]) <= 1440, 'invalid issue')
    day = datetime.strptime(issue[:8], '%Y%m%d').replace(tzinfo=timezone.utc)
    return int(day.timestamp()) * 1000 + 60000 * int(issue[8:]) + 3000


def sequence(rows, key):
    need(1 <= len(rows) <= 120, 'calendar length')
    times = [due(r[key]) for r in rows]
    need(all(b - a == 60000 for a, b in zip(times, times[1:])), 'calendar order')
    return {'calendar': len(rows), 'first': rows[0][key], 'last': rows[-1][key]}


def primary(body, m):
    need(body['format'] == 'R35_VERSION_CALENDAR_1' and body['datasetRole'] == 'DIAGNOSTIC_ONLY'
         and body['canGrant'] is False and body['snapshot'] == m['snapshotSha256'], 'primary scope')
    result = {k: body[k] for k in ('format', 'database', 'snapshot', 'asOf')}
    for scope, commit in [('original', ORIGINAL), ('rev35', m['sourceCommit'])]:
        src = body[scope]
        need(src['commit'] == commit and src['release'] == (
            '85158ae5eda44168a1201c461ed60927cc3c5fde5c9802344d5a26268429f0d1'
            if scope == 'original' else m['releaseSha256']), 'version filter')
        out = result[scope] = {k: src[k] for k in ('release', 'commit', 'state')}
        if src['state'] != 'OBSERVED':
            need('rows' not in src and src['state'] != 'READ_ERROR', 'primary read ' + scope)
            if src['state'] == 'NO_SCOPED_EVENTS':
                out['calendar'] = 0
            continue
        rows = src['rows']
        out.update(sequence(rows, 'target'))
        out['gaps'] = sum(r['events'] == 0 for r in rows)
        out['conflicts'] = sum('conflict' in r or r.get('duplicateCanonical') is True
                               or r.get('outcome') == 'SETTLEMENT_CONFLICT' for r in rows)
        out['ticketUnknown'] = sum('ticketUnknown' in r or r.get('ticketState') == 'READ_ERROR' for r in rows)
        for key in ['invalid', 'otherOrUnscoped', 'requests']:
            out[key] = sum(r[key] for r in rows)
        census = 'requested started bound canonical rejected expired settled learned submitted paid hit'.split()
        for event, proof in [('historyWait', 'waitProof'), ('settlementReturn', 'settlementProof'),
                             ('engines', 'commitProof'), ('durable', 'commitProof')]:
            out[proof] = src[proof] if scope == 'rev35' else 'NOT_INSTRUMENTED'
            if out[proof] == 'READ':
                census.append(event)
        for key in census:
            out[key] = sum(r.get(key) is True for r in rows)
        for r in rows:
            if r.get('durable'):
                need(scope == 'rev35' and all(r[k] is True for k in ['engines', 'canonical', 'bound', 'requested'])
                     and 0 <= r['frozenMs'] <= r['durableMs'] <= 5000 and r['depth'] >= 24, 'ineligible ACK')
            need((not r.get('paid') or r.get('submitted')) and (not r.get('hit') or r.get('paid')), 'ticket chain')
            if 'firstReject' in r:
                out.setdefault('firstReject', r['firstReject'])
                out.setdefault('firstRejectedTarget', r['target'])
            if 'depth' in r:
                out.update(lastInput=r['target'], depth=r['depth'], inputEnd=r['inputEnd'])
            if 'trigger' in r:
                out.update(lastTrigger=r['trigger'], triggerIssue=r['target'])
            for k in ('frozenMs', 'durableMs', 'settlementMs'):
                if k in r:
                    name = 'max' + k[0].upper() + k[1:]
                    out[name] = max(out.get(name, 0), r[k])
        out['pending'] = out['submitted'] - out['paid']
        out.update(hitLower=out['hit'], hitUpper=out['hit'] + out['pending'])
    need(result == body['summary'], 'primary recount')
    return result


def comparison(group, r):
    key = r['tree']
    fixed = {k: r[k] for k in ('generation', 'tree', 'lineageDepth', 'support', 'selection', 'sealedAt')}
    result = group.setdefault(key, dict(fixed, first=r['issue'], calendar=0))
    need(all(result[k] == v for k, v in fixed.items()) and
         r['lineageDepth'] == r['generation'] + 1 and r['sealedAt'] < r['firstVisible'] and
         ('parentHit' in r) == (r['generation'] > 0), 'lineage binding')
    result['calendar'] += 1
    result['last'] = r['issue']
    keys = ('common rescued lost childOnly childOnlyHits controlOnly controlOnlyHits neither '
            'childActions childHits controlActions controlHits').split()
    for name in ['parent', 'original', 'naive', 'frozen']:
        if name + 'Hit' not in r:
            continue
        p = result.setdefault(name, dict.fromkeys(keys, 0))
        a, b = r['childHit'], r[name + 'Hit']
        need(a in (-1, 0, 1) and b in (-1, 0, 1), 'paired result')
        for k, value in [('child', a), ('control', b)]:
            p[k + 'Actions'] += value >= 0
            p[k + 'Hits'] += value == 1
        if min(a, b) >= 0:
            p['common'] += 1
            p['rescued'] += a > b
            p['lost'] += a < b
        elif a == b:
            p['neither'] += 1
        else:
            k = 'childOnly' if a >= 0 else 'controlOnly'
            p[k] += 1
            p[k + 'Hits'] += max(a, b)
        p['netCommon'] = p['rescued'] - p['lost']
        p['netHits'] = p['childHits'] - p['controlHits']
        actions = p['childActions'] - p['controlActions']
        p['netExcessPerPeriod'] = (10 * p['netHits'] - 3 * actions) / (10 * result['calendar'])


def arms(r):
    a = unique((p['arm'], p) for p in r['arms'])
    need(set(a) == ARMS and r['queue'] == 2, 'missing study arm')
    for p in a.values():
        pick, hit = p['selected'], p['hit']
        need(p['prior'] != p['version'] and ((pick == hit == -1) or
             (0 <= pick < 1200 and hit in (0, 1))), 'invalid study receipt')
    need(a['evolve']['hit'] == r['childHit'] and a['evolve']['decision'] == r['evolveDecision']
         and a['frozen']['hit'] == r['frozenHit'], 'study receipt mismatch')


def shadow(body, main):
    need(body['format'] == 'R35_SHADOW_REVIEW_1' and body['mode'] == 'SHADOW_ONLY'
         and body['protocol'] == 'Binance1-PK10.rev35.utc3.all.v1' and body['canGrant'] is False
         and body['snapshot'] == main['snapshot'] and body['database'] == main['database']
         and body['primarySample'] == main['asOf'], 'shadow scope')
    out = {'state': body['state']}
    if body['state'] != 'OBSERVED':
        if body['state'] == 'EMPTY_LEDGER':
            out['calendar'] = 0
        need(body.get('rows', []) == [] and out == body['summary'], 'unavailable ledger')
        return out
    rows = body['rows']
    out.update(sequence(rows, 'issue'), quarantined=body['quarantined'])
    counts = ('planned gaps unrecorded rowErrors confirmed early background shortHistory pendingReceipts '
              'receipts matched learned learnOutstanding trialOutstanding writtenNotReturned paired '
              'verifiedArms unknownLabels riskObserved alarms pulses eligibleInline appliedInline tickets '
              'settled hit comparedEarly modelUsed').split()
    out.update(dict.fromkeys(counts, 0))
    models, groups = {}, {}
    for r in rows:
        i = r['issue']
        need(r['due'] == due(i), 'due')
        if 'firstNotice' in r:
            out.setdefault('firstNotice', r['firstNotice'])
            out.setdefault('noticeIssue', i)
        if r['state'] != 'PLANNED':
            need(r['state'] in ('GAP', 'UNRECORDED'), 'unknown issue state')
            out['gaps'] += 1
            out['unrecorded'] += r['state'] == 'UNRECORDED'
            continue
        out['planned'] += 1
        out['trialOutstanding'] += 'queue' in r and r['queue'] != 2
        out['writtenNotReturned'] += r.get('queue') == 1
        if 'error' in r:
            out['rowErrors'] += 1
            out.setdefault('firstError', i)
            out.setdefault('errorType', r['error'])
        if not r.get('confirmed'):
            continue
        out['confirmed'] += 1
        early = r['lane'] == 'EARLY' and r['depth'] >= 24
        need(r['early'] is early, 'early entitlement')
        out['early' if early else 'background'] += 1
        out['shortHistory'] += r['depth'] < 24
        out.update(lastInput=i, inputWatermark=r['inputWatermark'], feedbackWatermark=r['feedbackWatermark'],
                   lastDepth=r['depth'], maxElapsedMs=max(out.get('maxElapsedMs', 0), r['elapsedMs']))
        if r['model'] in models:
            out['modelUsed'] += 1
            out.update(usedFrom=models[r['model']], usedIn=i)
        if 'risk' in r:
            need(math.isfinite(r['risk']), 'invalid risk')
            out['riskObserved'] += 1
            out['alarms'] += int(r['alarm'])
            out['pulses'] += int(r['pulse'])
            out.update(risk=r['risk'], riskIssue=i)
        out['eligibleInline'] += r.get('projectionEligibility') == 'ELIGIBLE'
        out['appliedInline'] += r.get('inlineState') == 'TEMPORARY_ONLY'
        ticket = r['ticket'] != 'PASS'
        out['tickets'] += ticket
        if not r.get('receipt'):
            out['pendingReceipts'] += 1
            continue
        out['receipts'] += 1
        if not r.get('linked'):
            out['unknownLabels'] += 1
            continue
        out['matched'] += 1
        if ticket:
            need(r['hit'] in (0, 1), 'settlement')
            out['settled'] += 1
            out['hit'] += r['hit']
        if not r.get('learned'):
            out['learnOutstanding'] += 1
            continue
        out['learned'] += 1
        out['maxLearnMs'] = max(out.get('maxLearnMs', 0), r['learnMs'])
        need(r['publishedModel'] not in models, 'reused model')
        models[r['publishedModel']] = i
        if 'error' in r or r.get('study') != 'RECHECKED':
            continue
        arms(r)
        out['paired'] += 1
        out['verifiedArms'] += 8
        if early:
            out['comparedEarly'] += 1
            comparison(groups, r)
    out.update(generations=list(groups.values()), hitLower=out['hit'],
               hitUpper=out['hit'] + out['tickets'] - out['settled'])
    need(out == body['summary'], 'shadow recount')
    return out


def registry(code, raw):
    # Parse only the original six quoted arguments, required flag and kind.
    # No evaluator is called, and no contract is inferred from its result.
    entries = {}
    pattern = re.compile(r'new ReportCatalogCP4\.CheckSpec\((.+),(true|false),'
                         r'ReportCatalogCP4\.CheckKind\.([A-Z]+),input->run\("(RSEC-\d+)",ctx\)')
    for match in pattern.finditer(code):
        key, section, path, method, query, evidence = parse('[' + match[1] + ']')
        need(key == match[4] and key not in entries, 'registry identity ' + key)
        entries[key] = dict(kind='check_contract', id=key, section=section, source_path=path,
                            source_method=method, query_contract=query, required=match[2] == 'true',
                            check_kind=match[3], evidence_member=evidence if raw else 'DIAGNOSTIC_SCOPE.json')
    need(len(entries) == 96, 'expected source-bound registry')
    return entries


TEXT_SET = 'reportTextSetSha256R35'
TEXT_TOKEN = re.compile(r'\x1eSTARCORE_REPORT_REF_CP12\|report-text-([0-9a-f]{64})\.txt\|\1\|([1-9][0-9]{0,18})\x1e')


def body_refs(z, body, key):
    """Check the independent content address even if the ZIP and its manifest agree."""
    refs = []
    end = 0
    tag = 'body reference ' + key
    for marker in re.finditer(r'\x1e|STARCORE_REPORT_REF_CP12\|', body):
        if marker.start() < end:
            continue
        token = TEXT_TOKEN.match(body, marker.start())
        need(token, tag + ' syntax')
        end = token.end()
        digest, size = token.groups()
        name = 'report-text-' + digest + '.txt'
        try:
            need(z.getinfo(name).file_size == int(size) < 1 << 63, tag + ' size')
            h = sha256()
            decode = codecs.getincrementaldecoder('utf-8')()
            meaningful = False
            with z.open(name) as stream:
                for chunk in iter(lambda: stream.read(65536), b''):
                    h.update(chunk)
                    chars = decode.decode(chunk)
                    if not meaningful:
                        meaningful = any(c > ' ' and not c.isspace() for c in chars)
            decode.decode(b'', final=True)
            need(meaningful and h.hexdigest() == digest, tag + ' content')
        except (KeyError, UnicodeDecodeError, zipfile.BadZipFile) as err:
            raise ValueError(tag + ' unavailable') from err
        refs.append(dict(name=name, bytes=int(size), sha256=digest))
    return refs


def rendered_set(z):
    lines = []
    for info in z.infolist():
        if info.filename.startswith('report-text-'):
            match = re.fullmatch(r'report-text-([0-9a-f]{64})\.txt', info.filename)
            need(match and info.file_size > 0, 'rendered text name or size')
            h = sha256()
            with z.open(info.filename) as stream:
                for chunk in iter(lambda: stream.read(65536), b''):
                    h.update(chunk)
            need(match[1] == h.hexdigest(), 'rendered text digest')
            lines.append(f'{match[1]} {info.file_size}\n')
    return sha(''.join(sorted(lines)).encode())


def readable(z, s, source, contracts, results, records, digest, code):
    raw = s['rawEvidence']
    need(type(raw) is bool and raw is source['rawEvidenceIncluded'], 'wrong evidence profile')
    specs = registry(code, raw)
    if raw:
        content = sha256()
        with z.open('snapshot.db') as archive:
            for block in iter(lambda: archive.read(1024 * 1024), b''):
                content.update(block)
        need(content.hexdigest() == s['snapshotSha256'], 'snapshot member')
    else:
        need(parse(z.read('DIAGNOSTIC_SCOPE.json'))['snapshotSha256'] == s['snapshotSha256'], 'scope member')
    text = z.read('REPORT_DETAILS.txt')
    lines = text.split(b'\n')
    located = 'readableSha256R35' in s
    observed = [(lines[i-1] if i else b'', raw_line, parse(raw_line))
                for i, raw_line in enumerate(lines) if raw_line.startswith(
                    (b'{"kind":"check_contract"', b'{"kind":"check_result"'))]
    expected = []
    reference_lines = []
    for i, (key, spec) in enumerate(specs.items()):
        contract, result = contracts[key], results[key]
        need(contract == spec and type(contract['required']) is bool, 'source contract ' + key)
        body = result.get('evidence')
        need(type(body) is str and body.strip() and result.get('state') == result['domain_outcome'],
             'no original evidence ' + key)
        for ref in body_refs(z, body, key):
            reference_lines.append(f"正文附件 {key} {ref['name']} {ref['bytes']} 字节".encode())
        for n, row in enumerate((contract, result)):
            address, encoded, obj = records[2*i+n]
            need(obj == row, 'catalog pair ' + key)
            if located or n == 1:
                expected.append((address, encoded, row))
    need(len(observed) == len(expected), 'readable body count')
    for (location, encoded, obj), (address, actual, row) in zip(observed, expected):
        need(obj == row and (not located or location == address and encoded == actual),
             'readable evidence ' + row['id'])
    if located:
        need(s['readableSha256R35'] == sha(text), 'readable member digest')
    if TEXT_SET in s:
        need(s[TEXT_SET] == rendered_set(z), 'rendered text set')
        need(reference_lines == [line for line in lines if line.startswith('正文附件 '.encode())],
             'readable text references')
    need(s['catalogHashXor'] == '%064x' % digest, 'catalog page digest')


def catalog(z, s, source):
    code = (JAVA / 'ReportCheckRegistryCP12.java').read_text()
    ids = re.findall(r'new ReportCatalogCP4\.CheckSpec\("(RSEC-\d+)"', code)
    need(len(set(ids)) == len(ids) == 96, 'expected legacy registry')
    pages = sorted(n for n in z.namelist() if n.startswith('catalog-'))
    need(pages == [f'catalog-{n:04}.jsonl' for n in range(1, s['catalogPages'] + 1)], 'catalog pagination')
    rows, records = [], []
    digest = 0
    for page in pages:
        need(z.getinfo(page).file_size <= 2 << 20, 'catalog page budget')
        data = z.read(page)
        need(data.endswith(b'\n'), 'incomplete catalog line')
        digest ^= int(sha((page+'\0'+sha(data)).encode()), 16)
        for number, line in enumerate(data[:-1].split(b'\n'), 1):
            item = parse(line)
            rows.append(item)
            if item['kind'] in ('check_contract', 'check_result'):
                records.append((f'{page}#L{number}'.encode(), line, item))
    header, end = rows[0], rows[-1]
    need(header['kind'] == 'catalog' and end['kind'] == 'catalog_result'
         and header['snapshot_id'] == header['snapshot_sha256'] == s['snapshotSha256']
         and header['consistency'] == 'SINGLE_IMMUTABLE_SNAPSHOT', 'catalog scope')
    sets = [unique((x['id'], x) for x in rows if x['kind'] == kind)
            for kind in ('check_contract', 'check_result')]
    contracts, results = sets
    need(set(ids) == set(contracts) == set(results) == set(s['checks']), 'missing legacy check')
    states = Counter()
    health = Counter()
    for key, row in results.items():
        need(set(s['checks'][key]) == {'execution_state', 'domain_outcome', 'health', 'completes_contract'}
             and all(row[k] == v for k, v in s['checks'][key].items()), 'result changed ' + key)
        states[row['execution_state']] += 1
        health[row['health']] += 1
        need(row['completes_contract'] is True, 'incomplete check ' + key)
    readable(z, s, source, contracts, results, records, digest, code)
    summary = source['checksR341']
    coverage = s['coverageR24']
    need(end['checks_complete'] and summary['catalogComplete'] and summary['executionComplete']
         and coverage['executed'] == states['EXECUTED'] == summary['recorded'] == end['checks'] == 96
         and end['errors'] == summary['queryErrors'] == coverage['readErrors'] == 0
         and end['unevaluated'] == coverage['cancelled'] == 0
         and coverage['registered'] == 96 and summary['allPassed'] == end['all_checks_passed'], 'read errors')
    need(sum(x['kind'] == 'schema_object' for x in rows) == end['objects'] and
         sum(x['kind'] == 'table_count' for x in rows) == end['tables'], 'catalog truncation')
    return dict(pages=len(pages), executed=states['EXECUTED'], readErrors=summary['queryErrors'],
                health=health, failures=[k for k in ids if results[k]['health'] == 'FAIL'],
                sparse=results['RSEC-018']['domain_outcome'], domainAllPassed=summary['allPassed'])


# Pinned to Rev34 objects.csv (770f8ed893a66fe89beb691cad11d1b18b4fa6b9e4a5fd9eef8f99b9c2b242d6).
LEGACY = """status p01_three_scores p02_generation_holdout p03_evolution_events p04_seven_counters p05_lineage p06_idea_survival p07_funnel p08_bss p09_rolling200 p10_train_holdout_loss p11_eprocess p12_mainline_weight p13_runtime_health p14_atom_scores p15_paired_improvement_r30 p16_capability_coverage_r30 r83_algorithm_all r83_algorithm_rank r83_best_curve r83_action_candles r83_all_hit r83_act_hit r83_number_candles r83_number_line r83_omission_heat r83_hot_cold r83_calibration r83_brier20""".split()


def wire(value):
    # JsonR27 sorts UTF-16 keys. Keep the exact Java double tokens (including
    # exponential notation), while handling escape sequences independently.
    if isinstance(value, dict):
        keys = sorted(value, key=lambda k: k.encode('utf-16-be'))
        return '{' + ','.join(wire(k) + ':' + wire(value[k]) for k in keys) + '}'
    if isinstance(value, list):
        return '[' + ','.join(wire(v) for v in value) + ']'
    if isinstance(value, WireFloat):
        return value.raw
    if isinstance(value, str):
        escape = {'"': '\\"', '\\': '\\\\', '\n': '\\n', '\r': '\\r', '\t': '\\t'}
        return '"' + ''.join(escape.get(ch, f'\\u{ord(ch):04x}' if ord(ch) < 32 else ch) for ch in value) + '"'
    return json.dumps(value, ensure_ascii=False, allow_nan=False)


def signed(value):
    return sha(wire(value).encode())


def probability(key, row):
    state = row['probabilityStateR35']
    if key == 'T03' and state != 'READ_ORIGINAL':
        need(state in ('SKIPPED_GAP', 'DEADLINE_MISSED', 'ABSTAIN_SET_SUPPORT') and row['freeze_status'] == state
             and all(type(row[k]) is int and row[k] == 0 for k in ('act', 'n1', 'n2', 'n3'))
             and row.get('probabilityVectorR35') is None and row['probabilityDigestR35'] == sha(bytes(80)),
             'inconsistent abstention')
        return
    v = row['probabilityVectorR35']
    need(state == 'READ_ORIGINAL' and type(row['position']) is int and 1 <= row['position'] <= 10
         and len(v) == 10 and all(isinstance(x, (float, int)) and not isinstance(x, bool) and
                                  math.isfinite(x) and 0 <= x <= 1 for x in v)
         and abs(sum(v) - 1) <= 1e-6, 'invalid probability mass')
    computed = sha(struct.pack('>10d', *v))
    need(row['probabilityDigestR35'] == computed and
         (key == 'T03' or row['probability_hash'] == computed), 'probability digest')
    if key == 'T03':
        nums = [row[k] for k in ('n1', 'n2', 'n3')]
        need(row['freeze_status'] == 'FROZEN' and type(row['act']) is int and row['act'] in (0, 1)
             and len(set(nums)) == 3 and all(type(x) is int and 1 <= x <= 10 for x in nums), 'original K3')


def reading(key, item, obs):
    status = obs['status']
    if key.startswith('T'):
        return {'EMPTY_NO_ROWS': 'EMPTY', 'READ_ERROR': 'READ_ERROR',
                'READ_OK': 'PARTIAL' if obs['hasMore'] else 'READ_OK'}[status]
    if status.startswith('READ_ERROR_SNAPSHOT_') or status == 'READ_ERROR_FRAME_ID':
        return 'WRONG_SOURCE'
    if 'ERROR' in status or (status.startswith('READ_') and status != 'READ_OK') or status == 'SOURCE_LOCKED':
        return 'READ_ERROR'
    if 'MISSING' in status or status in ('SOURCE_NOT_PRESENT', 'SOURCE_UNAVAILABLE', 'PERMISSION_DENIED'):
        return 'UNAVAILABLE'
    if obs.get('historical') or status.startswith('STALE'):
        return 'STALE'
    if item['produced'] is True:
        return 'PARTIAL' if status.startswith('PARTIAL') else 'READ_OK'
    if status.startswith(('WAITING', 'INSUFFICIENT', 'EMPTY_NEEDS', 'EMPTY_WAITING')):
        return 'WAITING'
    if status.startswith('EMPTY'):
        return 'EMPTY'
    if obs.get('sourceMismatchR35') not in (None, 'UNVERIFIED_ORIGINAL'):
        return 'WRONG_SOURCE'
    return 'STATUS_ONLY' if key == 'status' and obs['verifiedSource'] else 'UNVERIFIED'


def object_review(report, semantic):
    summary = dict(report=semantic['reportSha256'], commit=semantic['sourceCommit'],
                   snapshot=semantic['snapshotSha256'], seen=[], consumed=[])
    for group in ('legacyCharts', 'researchCharts', 'logicalTables'):
        rows = {}
        for item in report['objectIndex'][group]['objects']:
            key = item['id']
            if group == 'logicalTables':
                rows[key] = reading(key, item, item)
                continue
            obs = item.get('chartObservationR24')
            rows[key] = reading(key, item, obs) if obs else 'UNAVAILABLE'
            if item['shown'] is True:
                summary['seen'].append(key)
            if item.get('consumptionScope') == 'DISPLAYED_RUN_ONLY' and item['consumed'] is True:
                summary['consumed'].append(key)
        summary[group] = rows
    summary['seen'].sort()
    summary['consumed'].sort()
    summary['sha256'] = signed(summary)
    need(summary == semantic['objectReadbackR35'], 'object outcome summary')
    return summary


def chart_original(key, obs):
    """Derive a visit identity from the read binding, not the pixels alone."""
    src = obs.get('readBindingR35', obs)
    if src.get('drawWindowSha256R35'):
        keys = ('drawWindowSha256R35', 'drawWindowRowsR35', 'positionSource', 'positionIssueR35', 'positionR35')
    elif src.get('payloadSha256'):
        keys = ('sourceCommit', 'sourceIssue', 'objectId', 'payloadSha256', 'pageSetSha256', 'pageIndex', 'pageSha256')
    elif src.get('originalPageSha256') and src.get('view') == key:
        keys = ('source_commit', 'originalPageSha256', 'sourceState', 'page', 'pageRows', 'totalRows', 'pageCount')
    elif src.get('originalSha256') and src.get('view') == key:
        keys = ('source_commit', 'run_id', 'frame_id', 'payload_hash', 'dataset_hash', 'role', 'inputHash', 'originalSha256')
    elif src.get('settledWindowR35'):
        keys = ('settledWindowR35', 'windowRowsR35', 'rejectedIssuesR35')
    else:
        return None
    return signed([key] + [src.get(k) for k in keys])


def check_source(key, obs, obj):
    if obs.get('originalSha256R35') is not None:
        need(obs.get('verifiedSource') is True and obs['originalSha256R35'] == chart_original(key, obs), 'original window ' + key)
    if 'settledWindowR35' in obs:
        need(re.fullmatch('[a-f0-9]{64}', obs['settledWindowR35']) and
             0 <= obs['rejectedIssuesR35'] <= obs['windowRowsR35'], 'window totals ' + key)
    raw = obs.get('readBindingR35')
    if raw is not None:
        need(obs['verifiedSource'] is True and raw['view'] == key and raw['source_commit'] == obs['observedBy'],
             'foreign research binding ' + key)
        if key in {'R11', 'R14', 'R18'}:
            need(obs['directOriginal'] and obj.get('consumed') is None
                 and re.fullmatch('[a-f0-9]{64}', raw['originalPageSha256']), 'read-only page')
        else:
            need(raw['run_id'] == obs['validatedRun'] and raw['frame_id'] == obs['selectedFrame']
                 and all(re.fullmatch('[a-f0-9]{64}', raw[k])
                         for k in ('run_id', 'dataset_hash', 'inputHash', 'originalSha256', 'frame_id', 'payload_hash')),
                 'invalid selected run ' + key)
    if obj.get('consumptionScope') == 'DISPLAYED_RUN_ONLY' and obj.get('consumed') is True:
        proof = obj['frameConsumptionR35']
        need(raw is not None and raw['role'] == 'SELECT' and raw['run_id'] == proof['run']
             and proof['consumed'] is True and raw['payload_hash'] == raw['frame_id']
             and signed([key, raw, obs['displaySha256']]) == proof['binding']
             and proof['state'] in ('VERIFIED_WORK', 'FIT_AND_DEVELOPMENT_ACTION', 'DEVELOPMENT_SCORED',
                                    'CONTROL_EXECUTED'), 'unverified consumer ' + key)
        if proof['state'] == 'VERIFIED_WORK':
            need(bool(proof.get('work')), 'missing budget receipt ' + key)
        if proof['state'] == 'FIT_AND_DEVELOPMENT_ACTION':
            need(proof['fittedChildrenWithActions'] > 0 and proof['scoredChildren'] > 0, 'missing fit receipt ' + key)


def objects(report):
    index = report['objectIndex']
    wm = report['snapshotWatermark']
    need(index['sourceCommit'] == wm['sourceCommit'] and index['sourceSnapshot'] == wm['factsReadAt'],
         'object scope')
    tables = unique((t['id'], t) for t in report['researchTables'])
    expected = {'legacyCharts': LEGACY, 'researchCharts': [f'R{i:02}' for i in range(1, 19)],
                'logicalTables': [f'T{i:02}' for i in range(1, 17)]}
    need(set(tables) == set(expected['logicalTables']), 'logical page list')
    out = {}
    for category, ids in expected.items():
        item = index[category]
        entries = unique((x['id'], x) for x in item['objects'])
        need(set(entries) == set(ids) and len(ids) == item['expected'] == item['total'] == item['shown']
             and item['omitted'] == 0, 'object list ' + category)
        results = {}
        for key in ids:
            obj = entries[key]
            if category == 'logicalTables':
                page = tables[key]
                need(all(obj[k] == v for k, v in page.items()) and page['readOnly'] is True and
                     page['returnedRows'] == page['pageRows'] == len(page['rows']) and
                     page['readStartedAt'] <= page['readFinishedAt'], 'table projection ' + key)
                need(signed({k: v for k, v in page.items() if k != 'receiptSha256'}) == page['receiptSha256'],
                     'table receipt ' + key)
                if key in ('T03', 'T11'):
                    for row in page['rows']:
                        if row.get('probabilityStateR35') == 'INVALID_ORIGINAL':
                            need(page['status'] == 'READ_ERROR' and row.get('projectionError') and
                                 row.get('probabilityVectorR35') is None, 'bad wire misreported ' + key)
                        elif 'probabilityStateR35' in row:
                            probability(key, row)
                if page['status'] == 'EMPTY_NO_ROWS':
                    need(page['totalKnown'] and not page['rows'] and page['offset'] >= page['totalMatchingRows'],
                         'false empty ' + key)
                if page['status'] == 'READ_OK':
                    need(page['totalKnown'] and len(page['rows']) > 0 and
                         page['pageOffset'] + len(page['rows']) <= page['totalMatchingRows'], 'page size ' + key)
                results[key] = {k: page.get(k) for k in ('status', 'totalMatchingRows', 'totalRetained',
                                'currentSourceRows', 'pageRows', 'hasMore', 'receiptSha256', 'reason')}
            else:
                obs = obj.get('chartObservationR24')
                if obs is None:
                    need(obj['shown'] is None and obj['produced'] is None, 'missing original ' + key)
                    results[key] = {'status': 'UNAVAILABLE'}
                    continue
                check_source(key, obs, obj)
                need(obs['id'] == key and obs['observedBy'] == index['sourceCommit']
                     and obs['shown'] == obj['shown'], 'chart binding ' + key)
                if obj['produced'] is True:
                    need(obs['verifiedSource'] is True and obs['produced'] is True and obs['canDraw'] is True
                         and not obs['historical'] and (obs['finiteSamples'] > 0 or obs['drawableNodes'] > 0),
                         'unverified chart production ' + key)
                if obj['shown'] is True:
                    event = obs['lastMatchingVisit']
                    need(obs['verifiedSource'] is True and obs['canDraw'] is True
                         and event.get('versionCode') == parse(wm['sourceManifest']['rev35Build'].encode())['versionCode']
                         and event['displaySha256'] == obs['displaySha256'] and event['view'] == key
                         and event['sourceCommit'] == obs['observedBy'] and event['failure'] == ''
                         and event.get('originalSha256R35') == obs.get('originalSha256R35') == chart_original(key, obs)
                         and all(type(event.get(n)) is int and event[n] > 0
                                 for n in ('versionCode', 'observedAt', 'visibleMarks', 'drawnMarks'))
                         and event['visibleMarks'] <= event['drawnMarks'] <= 2147483647, 'unverified visit ' + key)
                results[key] = {k: obs.get(k) for k in ('status', 'reason', 'verifiedSource', 'pointsRead',
                                'finiteSamples', 'sourceMismatchR35', 'displaySha256', 'validatedRun')}
                results[key].update({k: obj.get(k) for k in ('produced', 'shown', 'consumed', 'effective')})
        out[category] = dict(status=Counter(row['status'] for row in results.values()), entries=results)
    return out


R26_SECTIONS = set("""
IDENTITY REQUIREMENTS DATA OPPORTUNITY FETCH SETTLEMENT FREEZE AUTHORITY ATOMS FAMILIES EXPERTS
TRAINING EVOLUTION FAILURES ABLATION EVIDENCE CALIBRATION RANKING ACTION_SURFACE OWNER PERFORMANCE
BACKGROUND RETENTION RECOVERY UI SOURCE DEVICE CONCLUSION POLICY_IDENTITY AVAILABILITY EXPERIMENT_LEDGER
TEST_BUDGET PUBLICATION_RECOVERY BUILD_IDENTITY SUPPLY_CHAIN SLO_BUDGET MERGE CONTINUOUS_RUNTIME
FAIR_CAPABILITY_SERVICE LOSSLESS_IDENTITY
""".split())
R27_SECTIONS = {'R27_01_WIN_RATE_TRUTH', 'R27_02_EVOLUTION_TRUTH', 'R27_03_CONTINUOUS_RUNTIME',
                'R27_04_UPGRADE_CONTINUITY'}


def verify_requirements(chapter, manifest):
    """Reopen the R29 measurement in R26. A registration never proves a rerun."""
    metrics = chapter['metricResults']
    rows = chapter.get('metrics', [])
    need(isinstance(rows, list) and all(isinstance(r, dict) for r in rows), 'R26 requirement rows')
    measured = [r for r in rows if r.get('key') == 'legacy-preservation']
    claim = ('1832Legacy', '299Cards', 'statusCounts')
    more = ('P001_P124', 'newCards')
    registry = r26_reference(manifest)
    if not measured:
        # Earlier archives have the original card cache without a joined ledger.
        need(all(isinstance(metrics.get(k), dict) and metrics[k].get('value') is None
                 and metrics[k].get('status') == 'INSUFFICIENT' for k in claim + more),
             'R26 requirement value without original')
        return
    need(len(measured) == 1 and chapter.get('status') == 'PARTIAL'
         and all(type(chapter.get(k)) is int and chapter[k] == len(rows)
                 for k in ('availableRows', 'exportedRows', 'expectedRows'))
         and chapter.get('truncated') is False, 'R26 requirement count')
    r = measured[0]
    need(r.get('panel_id') == 'r29' and type(r.get('updated_at')) is int and r['updated_at'] > 0
         and isinstance(r.get('payload_json'), str) and 0 < len(r['payload_json'].encode()) <= 32768,
         'R26 requirement origin')
    owner = manifest.get('verifiedInstallationR341')
    need(isinstance(owner, dict) and owner.get('state') == 'VERIFIED_INSTALLATION',
         'R26 requirement installation')
    verify_build(manifest, manifest['sourceCommit'], None)
    m = parse(r['payload_json'])
    fixed = dict(schema='R29_LEGACY_PRESERVATION_1', status='RECORDED_NOT_REVERIFIED',
                 assetSha256='9a7f75dbb11624bbb6b253ba2962ad30f34fa4f11913cb0265954d5e0fc6d948',
                 requirementsRegistrySha256='8458088a6a759f33d9601cbda3b389d8d5cb1e0b2cdd509929ba7009b627fc8d',
                 cardsRegistrySha256='2bff206a0b52f378646aeee449ac9c797081f883fa511b5185c85a25a3bafbc6',
                 requirements=1832, expectedRequirements=1832, uniqueRequirementIds=1832,
                 fileCards=299, expectedFileCards=299, cardRequirementLinks=7084, duplicateIds=0,
                 missingStatusOwnerOrEvidencePath=0, unresolvedCardLinks=0, completionClaimsWithoutReceipt=0,
                 regressionReceipts=0, notYetReverified=1832, ledgerComplete=True)
    need(isinstance(m, dict) and set(m) == set(fixed) | {'byClosure', 'byOriginalStatus'}
         and all(type(m[k]) is type(v) and m[k] == v for k, v in fixed.items()),
         'R26 preserved registry')
    states = m['byOriginalStatus']
    need(m['byClosure'] == {'NOT_VERIFIED': 1832} and type(m['byClosure']['NOT_VERIFIED']) is int
         and isinstance(states, dict) and all(type(n) is int for n in states.values())
         and sha(json.dumps(states, sort_keys=True, separators=(',', ':')).encode())
         == '9f8b895d96bcb78c56409f4f1321119e81aeb5a4829df0485575a1bdda704cff',
         'R26 preserved dispositions')
    for k, expected in zip(claim, (m['requirements'], m['fileCards'], states)):
        item = metrics.get(k)
        need(isinstance(item, dict) and item.get('status') == 'OBSERVED'
             and type(item.get('value')) is type(expected) and item['value'] == expected
             and (k != 'statusCounts' or all(type(n) is int for n in item['value'].values())),
             'R26 displayed registry ' + k)
    for k in more:
        item = metrics.get(k)
        if registry is None:
            need(isinstance(item, dict) and item.get('value') is None and item.get('status') == 'INSUFFICIENT',
                 'R26 unmeasured registry ' + k)
        else:
            need(isinstance(item, dict) and item.get('status') == 'OBSERVED'
                 and r26_canonical(item.get('value')) == r26_canonical(registry[k]), 'R26 displayed registry ' + k)


def verify_legacy(data, manifest, receipt):
    """Verify the actual archived report, including exports made before the extra digest."""
    digest = sha(data)
    seal = 'legacyReportSha256R35'
    if seal in receipt:
        need(receipt[seal] == digest, 'R26 receipt digest')
    report = parse(data)
    need(isinstance(report, dict) and report.get('schema') == 'R26_REPORT_2'
         and report.get('metricRegistrySha256') ==
         '9764e8cc8ec9404ad4d526088ef8fbfa71c73af22604d7ae8f700f6dce8cdb6c', 'R26 registry')
    need(report.get('snapshotHash') == manifest['snapshotSha256'] == receipt['snapshotSha256']
         and report.get('sourceCommit') == manifest['sourceCommit'] == receipt['sourceCommit']
         and report.get('apkHash') == manifest['apkSha256'], 'R26 source and snapshot')
    chapters = report.get('sections')
    need(isinstance(chapters, list) and type(report.get('expectedSections')) is int
         and type(report.get('exportedSections')) is int
         and report['expectedSections'] == report['exportedSections'] == len(chapters), 'R26 section counts')
    required = R26_SECTIONS | R27_SECTIONS
    sections = {}
    for section in chapters:
        need(isinstance(section, dict) and isinstance(section.get('sectionId'), str), 'R26 section id')
        key = section['sectionId']
        need(key not in sections, 'R26 duplicate section')
        sections[key] = section
        need(section.get('sourceSnapshotId') == manifest['snapshotSha256']
             and section.get('sourceCommit') == manifest['sourceCommit']
             and section.get('apkHash') == manifest['apkSha256'], 'R26 section binding ' + key)
        if key in R26_SECTIONS:
            fields = section.get('requiredMetrics')
            values = section.get('metricResults')
            need(isinstance(fields, list) and fields and all(isinstance(f, str) for f in fields)
                 and isinstance(values, dict) and len(fields) == len(values)
                 and set(fields) == set(values), 'R26 metric closure ' + key)
    need(set(sections) in (required, required | {'R29_12_ACCEPTANCE_GAPS'}), 'R26 section set')
    build = parse(manifest['rev35Build'])
    verify_requirements(sections['REQUIREMENTS'], manifest)
    identity = sections['IDENTITY']['metricResults']
    clock = identity.get('exportedAt', {}).get('value')
    need(type(clock) is int and clock > 0, 'R26 rendering clock')
    for chapter, wanted in (
            ('IDENTITY', dict(repoCommit=manifest['sourceCommit'], generatedHash=manifest['generatedRuleSha256'],
                              apkHash=manifest['apkSha256'], snapshotHash=manifest['snapshotSha256'], exportedAt=clock)),
            ('BUILD_IDENTITY', dict(checkout=manifest['sourceCommit'], tree=manifest['sourceTreeSha256'],
                                    generated=manifest['generatedRuleSha256'], apk=manifest['apkSha256'],
                                    signature=manifest.get('signingCertificateSha256'), applicationId=build['app'],
                                    versionCode=build['versionCode']))):
        for key, value in wanted.items():
            actual = sections[chapter]['metricResults'].get(key)
            need(isinstance(actual, dict) and 'value' in actual and type(actual['value']) is type(value)
                 and actual['value'] == value and actual.get('status') ==
                 ('INSUFFICIENT' if value is None else 'OBSERVED'), 'R26 identity metric ' + key)
    return dict(sections=len(sections), sha256=digest, receiptBound=seal in receipt,
                renderWallMs=clock, snapshot=report['snapshotHash'], sourceCommit=report['sourceCommit'])


def verify(path, expected=None, apk=None, index=None):
    with zipfile.ZipFile(path) as z:
        records = verify_members(z)
        m, src, report, s = [parse(z.read(x)) for x in
                             ('source-manifest.json', 'source-input-r24.json', 'R30_REPORT.json',
                              'R31_SEMANTIC_RECEIPT.json')]
        build = verify_build(m, expected, apk)
        need('R26_REPORT.json' in records, 'R26 missing legacy report')
        reopen_r26_registry(z, m)
        legacy = verify_legacy(z.read('R26_REPORT.json'), m, s)
        for key, digest in build_assets(m, parse(m['rev35Build'])).items():
            ref = m['assets'][key]
            record = records[ref['member']]
            need(record['raw_sha256'] == digest == ref['sha256'] and record['raw_bytes'] == ref['bytes'],
                 'export original ' + key)
        wm = report['snapshotWatermark']
        source = wm['sourceManifest']
        need(all(k in source and source[k] == v for k, v in m.items()) and
             all(k in m and m[k] == v for k, v in src.items() if k != 'coverage'), 'source drift')
        need(wm['readOnlyConnection'] is True and m['snapshotSha256'] == s['snapshotSha256']
             == s['coverageR24']['snapshotSha256'] and s['coverageR24'] == m['coverageR24']
             and wm['reportJobId'] == s['jobId'] == s['coverageR24']['jobId']
             and m['sourceCommit'] == s['sourceCommit'] == wm['sourceCommit'], 'cross-snapshot reference')
        for field, name in [('reportSha256', 'R30_REPORT.json'), ('sourceInputSha256R24', 'source-input-r24.json'),
                            ('sourceOutputSha256R24', 'source-manifest.json')]:
            need(s[field] == records[name]['raw_sha256'], field)
        need([r['sectionId'] for r in report['chapters']] == [f'R30_{i:02}' for i in range(1, 13)]
             and s['chapters'] == report['exportedChapters'] == report['expectedChapters'] == 12
             and len(report['metricResults']) == s['metrics'], 'chapter or metric list')
        refs = [parse(line) for line in z.read('attachments.jsonl').splitlines()]
        attachments = unique((ref['logicalName'], ref) for ref in refs)
        for n, a in attachments.items():
            need(a['state'] == 'FIXED_VERIFIED' and records[n]['raw_sha256'] == a['sha256']
                 and records[n]['raw_bytes'] == a['bytes'], 'attachment ' + n)
        bodies = {}
        for k, n in [('versionCalendarR35', 'runtime-version-calendar-r35.json'),
                     ('researchCalendarR35', 'shadow-ledger-calendar-r35.json')]:
            ref = m[k]
            a = attachments[n]
            bodies[k] = parse(z.read(n))
            need(s[k] == src[k] == ref and ref['member'] == n and ref['sha256'] == a['sha256']
                 and ref['bytes'] == a['bytes'] and bodies[k]['summary'] == ref['summary'], 'calendar member')
        versions = primary(bodies['versionCalendarR35'], m)
        research = shadow(bodies['researchCalendarR35'], versions)
        status = catalog(z, s, source)
        out = dict(size=path.stat().st_size, sha256=digest_file(path), snapshot=m['snapshotSha256'],
                   build=build, members=len(records) + 1, attachments=len(attachments),
                   chapters=s['chapters'], metrics=s['metrics'], catalog=status, versions=versions,
                   research=research, objects=objects(report), legacy=legacy, singleIndexChecked=False)
        if 'objectReadbackR35' in s:
            out['objectReadbackR35'] = object_review(report, s)
        if index:
            i = parse(index.read_bytes())
            view = i['versionReportR35']
            need(i['jobId'] == s['jobId'] and i['manifestSha256'] == sha(z.read(MANIFEST))
                 and i['checksComplete'] and i['evidenceComplete'] and len(i['files']) == 1
                 and i['allChecksPassed'] == status['domainAllPassed'] and
                 i['exportR24']['sourceCommit'] == m['sourceCommit'] and
                 i['exportR24']['snapshotSha256'] == m['snapshotSha256'], 'index identity')
            need(view['coverage'] == s['coverageR24'] and view['calendar'] == s['versionCalendarR35']
                 and view['researchCalendarR35'] == s['researchCalendarR35']
                 and view['report'] == s['reportSha256'], 'index calendar')
            need(view.get('objectReadbackR35') == s.get('objectReadbackR35'), 'index object results')
            entry = i['files'][0]
            need(entry['kind'] == 'SINGLE_ZIP' and entry['name'] == path.name and
                 entry['sha256'] == out['sha256'] and entry['bytes'] == i['totalVolumeBytes'] ==
                 out['size'] <= 20 << 20, 'published ZIP')
            out['singleIndexChecked'] = True
        return out


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('zip', type=Path)
    cli.add_argument('--index', type=Path, help='verify the single-volume delivery index')
    cli.add_argument('--commit')
    cli.add_argument('--apk', type=Path)
    args = cli.parse_args()
    print(json.dumps(verify(args.zip, args.commit, args.apk, args.index), indent=2, ensure_ascii=False))
