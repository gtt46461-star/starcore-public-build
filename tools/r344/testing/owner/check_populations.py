"""Recompute A29 owner populations and compare with the independent writer and ledger.

Only accepts controls of one source revision. No installation, natural history
or publication receipts are generated here.
"""
import argparse
import copy
import hashlib
import math
import re
from pathlib import Path
from check_host import canon, pair, record, require

STAGES = "structure behavior trained used independent certified frozen settled".split()
FORMAT = "R24_POPULATIONS_1"


def cell(value):
    return (isinstance(value, str) and 0 < len(value.encode("utf-16-be")) <= 2048 and
            not any(ch in value for ch in "\n\r\t\x00"))


def sortkey(value):
    return value.encode("utf-16-be")


def sha(text):
    return isinstance(text, str) and bool(re.fullmatch("[a-f0-9]{64}", text))


def digest(stage, rows, blocked):
    wire = [FORMAT + "\t" + stage]
    wire.extend("\t".join(r) for r in rows)
    wire.extend("!\t" + k + "\t" + blocked[k] for k in sorted(blocked, key=sortkey))
    return hashlib.sha256(("\n".join(wire) + "\n").encode()).hexdigest()


def population(audit):
    require(audit['format'] == FORMAT and audit['canGrant'] is False, "scope")
    require(audit['columns'] == ["id", "actor", "unit", "role", "evidenceSha256"], "columns")
    stages = audit['funnelStages']
    require(set(stages) == set(STAGES), "incomplete stages")
    previous = None
    summary = {}
    for i, stage in enumerate(STAGES):
        g = stages[stage]
        rows, blocked = g['receipts'], g['blocked']
        require(type(rows) is list and type(blocked) is dict and cell(g['unit']), "row type")
        require(all(type(r) is list and len(r) == 5 and all(map(cell, r)) and sha(r[4]) for r in rows)
                and all(cell(k) and cell(v) for k, v in blocked.items()), "row cells")
        require([r[0] for r in rows] == sorted({r[0] for r in rows}, key=sortkey), "duplicate or order")
        actors = {r[1] for r in rows}
        units = {r[2] for r in rows}
        require(type(g['actors']) is type(g['distinct']) is int and
                (g['actors'], g['distinct']) == (len(actors), len(units)), "incorrect denominator")
        expected = digest(stage, rows, blocked)
        require(expected == g['populationDigest'], stage + " digest")
        if previous is not None:
            require(g['previousStage'] == STAGES[i-1] and
                    g['onlyHere'] == sorted(actors - previous, key=sortkey) and
                    g['onlyPrevious'] == sorted(previous - actors, key=sortkey), "set differences")
        previous = actors
        summary[stage] = dict(actors=len(actors), distinct=len(units), receipts=len(rows),
                              blocked=len(blocked), populationDigest=expected)
    return summary


def reconcile(audit, pool, journey, reader):
    counts = population(audit)
    route, target, cert = journey['route'], journey['target'], journey['certificate']
    require(pool['pool'] == 'VERIFIED' and pool['canGrant'] is False and
            pool['target'] == target and pool['certificate'] == cert and pool['winner'] and
            sha(pool['receipt']) and sha(pool['roster']), "opening")
    require(pool['trade'] == journey['tradeId'] and pool['ledger'] == 'SETTLED_EXACT' and
            pool['proof'] == reader['proof'][3] and pool['formalHit'] == journey['hit'] and
            pool['consent'] == 'EXPLICIT_SOURCE_CONSENT' and pool['generation'] == journey['authority'],
            "payment or permission")
    events = pool['events']
    require(len({(e[0], e[1]) for e in events}) == len(events) and all(
        len(e) == 4 and cell(e[0]) and cell(e[3]) and e[2] in
        ('SELECTED','REJECTED','ROUTE','ISSUED_ONLY','EMPTY','NOT_PREFLIGHTED') for e in events), "pool")
    require([e for e in events if e[2] == 'SELECTED'] ==
            [[pool['winner'], cert, 'SELECTED', 'ORIGINAL_PRIORITY']], "winner")
    hint = pool['learning']
    require(hint['state'] == 'UPDATED_AND_USED' and sha(hint['step']) and sha(hint['forecast']) and all(
        hint[k] == journey[k] for k in
        'terminal postedAt updatedAt learningBase nextModel usedAt usedFor search'.split()), "learning chain")
    s = audit['funnelStages']
    require(audit['account'] == 'MEASURED' and audit['placed'] == audit['paid'] == 1 and
            audit['hits'] == audit['rate'] == journey['hit'] and
            math.isfinite(audit['net']) and audit['net'] == pool['net'], "controlled single settlement")
    require(len(s['settled']['receipts']) == len(s['frozen']['receipts']) == 1, "controlled counts")
    paid = s['settled']['receipts'][0]
    frozen = s['frozen']['receipts'][0]
    require(paid[:3] == frozen[:3] and frozen[0] == target and frozen[2] == pool['winner'] and
            frozen[3].split('|') == [route, str(pool['generation']), pool['winner'], cert, pool['issuedVersion']] and
            frozen[4] == pool['proof'], "trade binding")
    require(paid[3].startswith(frozen[3]+'|'), "settlement version")
    hit, net, feedback = paid[3][len(frozen[3])+1:].split('|')
    require((int(hit), float.fromhex(net), feedback) == (pool['formalHit'], pool['net'], pool['feedback']),
            "settled receipt")
    require(any(row[1:3] == frozen[1:3] and row[3].endswith('|'+cert) and row[0] == row[4] == pool['issuedVersion']
                for row in s['certified']['receipts']), "issued asset")
    return counts


def controls(audit, pool, journey, reader):
    def change(label):
        a, p = copy.deepcopy(audit), copy.deepcopy(pool)
        if label in STAGES:
            a['funnelStages'][label]['populationDigest'] = '0' * 64
        elif label == "synced":
            g = a['funnelStages']['settled']
            g['receipts'][0][0] = '202610010101'
            g['populationDigest'] = digest("settled", g['receipts'], g['blocked'])
        elif label == 'set':
            a['funnelStages']['certified']['onlyPrevious'].append('invented')
        elif label == 'actors':
            a['funnelStages']['trained']['actors'] += 1
        elif label == 'twice':
            g = a['funnelStages']['frozen']
            g['receipts'] *= 2
            g['populationDigest'] = digest("frozen", g['receipts'], g['blocked'])
        elif label in ('nextModel', 'usedFor', 'postedAt'):
            p['learning'][label] = None
        elif label == 'events':
            p[label] *= 2
        else:
            p[label] = None
        try:
            reconcile(a, p, journey, reader)
        except (ValueError, TypeError):
            return 1
        raise ValueError("accepted mutation " + label)
    return sum(map(change, STAGES + "synced set actors twice events generation trade winner proof certificate issuedVersion nextModel usedFor postedAt".split()))


def examine_audit(path, source):
    lines = path.read_text().splitlines()
    require(lines.count("OK (1 test)") == 1 and "FAILURES!!!" not in lines, "control failed")
    writer = record(lines, "R24_TRANSFER_CONTROL ")
    reader = record(lines, "R24_READBACK_ORIGINAL ")
    pair(writer, reader, source, "HOST_CONTROL")
    route = writer['route']
    audit = record(lines, "R24_AUDIT_CONTROL " + route + " ")
    pool = record(lines, "R24_POOL_CONTROL " + route + " ")
    counts = reconcile(audit, pool, writer, reader)
    return dict(route=route, source=source, target=writer['target'], gaps=audit['outstanding'],
                mutationsRejected=controls(audit, pool, writer, reader),
                populations=counts, externalCalls=writer['externalCalls'], independentFuture=False,
                formalSettlement=False, applicationReceipt=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", required=True)
    parser.add_argument("logs", nargs="+", type=Path)
    args = parser.parse_args()
    out = [examine_audit(p, args.source) for p in args.logs]
    require(len({r['route'] for r in out}) == len(out), "mixed routes")
    print(canon(out).decode())
