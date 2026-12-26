#!/usr/bin/env python3
"""414 基线复核和 F01..F10 分派工具。只读输入，不接触数据库，不给业务结果判通过。"""
import argparse
import ast
import csv
import gzip
import hashlib
import io
import json
import re
import sys
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

APP = 'e60d20a39ad3fcd6173761779d892e885d47242a'
TREE = 'e74e2cb1300abb671ccfa4c1963b991132e9a1e7'
R997 = {
    'REQUIREMENTS_LEDGER.csv': '952d92d89296cd08d1990b61eb8cbdde8f5a516a25a909ecfb65814ce5173765',
    'CARD_LEDGER.csv': '09937fccc9a15f300e592fb41327e9da87f965ae80aeb4e6cfe78ac1f79efd9b',
    'SUBITEMS.csv': '04aa7322bf15f369061741d55302a2afdc393ed688898001542e11b310e85e5e',
}
IDENTITY = 'fd69cefadb968298cc91bba5ba73263db506147bf0b52f9384478c2bd2014852'
PLANS = {
    '16/audit/contracts16.json': '0cbc3c40486fe62eaee7b86bbc0de3b50fb0b4f005d70f705471080c69444df6',
    '23/audit/scenarios.json': '78d2d5d43332b6ed21ed229877d80d74fe3782b02f024ea89d38b108aa7e9273',
    '24/audit/tasks.json': '91d07614f17e99889f02b357746bde5bf50e8f8840ac50656c5f05563097f39a',
}
MODULE = [
    'CARD DOC ISSUE SEQUENCE OWNER INTERFACE PATCH ROOT CALL',
    'BACKGROUND STATE SCHEMA PERF QUEUE RECOVERY RETENTION THREAD MEMORY',
    'PIT HISTORY CLOCK TARGET',
    'SETTLE FREEZE PREDRAW POST',
    'MATRIX ATOM AST ATOM_MATH CREATOR ADMISSION',
    'CAL TRAIN RESEARCH',
    'EVOLUTION RETIRE',
    'CERT GATE FUTURE MAINLINE STREAK',
    'UI REPORT REASON',
    'BUILD TEST',
]
# 逐组列出原文件卡序号。空绑定卡也应审查当前职责及迁移/退役状态。
CARDS = [
    '27 40 84 104 166-169 171 174 184 185 190 219 220 254 256 296',
    '5 13 14 20 21 24 25 26 31 47-53 56 80 82 108 110 113 148 153 155-165 170 173 175 176 178 179 186-188 200 218 227 242 251 288',
    '15 33 45 46 64 65 68 75 109 191 192 201 247',
    '35 66 73 74 83 94 99 102 105 131 138 150 180-182 197 202 203 229 248 252',
    '6-8 17-19 72 97 112 137 149 193 198 207-217 228 233-241 243 244 249 255 258 259 294 295 298',
    '11 28 29 69 77 78 90-93 100 106 134 141-143 154 199 206 221-223 231 250 253 257',
    '79 95 96 135 136 189 224-226 232 245 246',
    '22 30 36-39 42-44 54 55 67 70 71 98 101 103 107 132 140 144-146 183 195 293',
    '10 12 23 32 34 41 57-63 76 81 85-89 111 115-130 133 139 147 151 152 177 194 196 204 205 230 260-287',
    '1-4 9 16 114 172 289-292 297 299',
]
# 每个 A 母卡一个主责，其后为跨批联验。W 仍使用原编号。
A = [
    '1 10', '9 1 2', '1 9', '2 9', '2 3', '2 4',
    '3 2', '3 2 4', '4 2 3', '4 3', '4 8', '4 6', '4 2 6',
    '6 7', '3 6', '6 8', '6 4', '6 2', '6 8',
    '5 6 7', '7 5', '7 6', '5 4 6 9', '9 5 7', '9 8',
    '8 6', '8 5 7', '8 4', '8 4 9', '10 1 2 3 4 5 6 7 8 9', '10 1 9',
]
LIMIT = 8 * 1024 * 1024
FIELDS = 'kind key primary joint source status bindings'.split()


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def hashed(data, expected):
    require(hashlib.sha256(data).hexdigest() == expected, '基线字节不符 ' + expected[:12])
    return data


def read(path):
    with path.open('rb') as stream:
        raw = stream.read(LIMIT + 1)
    require(len(raw) <= LIMIT, '超出基线大小上限')
    return raw


def original(path):
    """只解析三张原表与身份文件，不解压报告到磁盘。"""
    if path.is_file():
        with zipfile.ZipFile(path) as z:
            files = {}
            for info in z.infolist():
                if info.filename.startswith('construction-current-'):
                    require(info.filename not in files and info.file_size <= LIMIT, '重复或过大附件')
                    files[info.filename] = z.read(info)
    elif (path / 'construction/r997').is_dir() or (path / 'CARD_LEDGER.csv.gz').is_file():
        root = path / 'construction/r997' if (path / 'construction/r997').is_dir() else path
        result = []
        for name, expected in R997.items():
            f = root / name
            if name == 'SUBITEMS.csv' or (name.startswith('REQUIREMENTS') and f.is_file()):
                data = read(f)
            else:
                with gzip.open(str(f) + '.gz', 'rb') as stream:
                    data = stream.read(LIMIT + 1)
            result.append(hashed(data, expected))
        return result
    else:
        files = {p.name: read(p) for p in path.glob('construction-current-*')}
    require(len(files) == 4, '414 应有四个施工附件')
    def take(h):
        return hashed(files['construction-current-' + h + '.txt'], h)
    ident = json.loads(take(IDENTITY))
    require((ident['sourceCommit'], ident['sourceTree']) == (APP, TREE), '报告提交或树不符')
    return [take(h) for h in R997.values()]


def index(groups):
    mapping = {}
    for i, group in enumerate(groups, 1):
        for token in group.split():
            span = token.split('-')
            items = range(int(span[0]), int(span[-1]) + 1) if token[0].isdigit() else [token]
            for item in items:
                require(item not in mapping, '批次重复 ' + str(item))
                mapping[item] = 'F%02d' % i
    return mapping


def item(kind, key, primary, joint, source, status='待同版核实', bindings=()):
    return dict(zip(FIELDS, [kind, key, primary, ';'.join(sorted(set(joint) - {primary})),
                             source, status, ';'.join(sorted(bindings))]))


def map_r997(data, summary, source):
    reqs, cards, subs = [list(csv.DictReader(io.StringIO(b.decode('utf-8-sig'), newline=''))) for b in data]
    mods, numbers = index(MODULE), index(CARDS)
    require(set(numbers) == set(range(1, 300)), '卡序不全')
    require(set(mods) == {r['module'] for r in reqs}, '模块映射不全')
    rp = {r['requirement_id']: mods[r['module']] for r in reqs}
    cp = {r['card_id']: numbers[int(r['card_id'].split('-')[-1])] for r in cards}
    require(len(reqs) == len(rp) == 1832 and len(cp) == len(cards) == 299 and len(subs) == 5, '分母不符')
    pair, reverse = set(), set()
    req_cards, card_reqs = defaultdict(set), defaultdict(set)
    for r in reqs:
        hashed(r['exact_requirement'].encode(), r['exact_requirement_sha256'])
        rid = r['requirement_id']
        for cid in r['construction_card'].split(';'):
            if cid.startswith('FILE-CAN-'):
                pair.add((rid, cid))
                req_cards[rid].add(cid)
    for r in cards:
        hashed(r['original_card'].encode(), r['original_card_sha256'])
        cid = r['card_id']
        for rid in ast.literal_eval(r['bound_requirement_ids']):
            reverse.add((rid, cid))
            card_reqs[cid].add(rid)
    require(pair == reverse and len(pair) == 7084, '双向绑定丢失')
    summary.update(requirements=Counter(r['current_status'] for r in reqs),
                   cards=Counter(r['current_status'] for r in cards), links=len(pair),
                   requirements_without_cards=len(reqs)-len(req_cards),
                   cards_without_requirements=len(cards)-len(card_reqs))
    result = []
    for r in reqs:
        rid = r['requirement_id']
        result.append(item('REQ', rid, rp[rid], [cp[c] for c in req_cards[rid]], r['module'],
                           r['current_status'], req_cards[rid]))
    compare = Counter()
    for r in cards:
        cid = r['card_id']
        result.append(item('FILE', cid, cp[cid], [rp[k] for k in card_reqs[cid]], r['path'],
                           r['current_status'], card_reqs[cid]))
        if source:
            p = source / r['path']
            if not p.is_file():
                compare['absent'] += 1
            else:
                h = hashlib.sha256()
                with p.open('rb') as fh:
                    for chunk in iter(lambda: fh.read(65536), b''):
                        h.update(chunk)
                compare['same' if h.hexdigest() == r['current_sha256'] else 'different'] += 1
    if source:
        summary['local_bytes_vs_r997_current_sha'] = compare
    for r, owner in zip(subs, ('F04','F05','F05','F04','F09')):
        ids = r['requirement_ids'].split(';')
        result.append(item('SUB', r['id'], owner, [rp[k] for k in ids], 'R997', r['status'], ids))
    return result


def map_plan(root, summary):
    if (root / 'construction/plans').is_dir():
        root = root / 'construction/plans'
    waves, scenarios, tasks = [
        json.loads(hashed(read(root / ('STARCORE_R34_4_FIELD294_REV' + name)), h))
        for name, h in PLANS.items()]
    routes = {'A%02d' % n: ['F%02d' % int(i) for i in owners.split()] for n, owners in enumerate(A,1)}
    require(set(routes) == set(scenarios) == set(tasks), '母卡范围不完整')
    result = []
    for w in waves:
        wave = w['wave']
        for row in w['cases']:
            a = row['owner']
            require(a in w['cards'] and tasks[a]['wave'] == wave, '验收键归属不符')
            owner, *joint = routes[a]
            result.append(item('WKEY', wave + '/' + row['key'], owner, joint, a,
                               bindings=row.get('requires', [])))
        for a in w['cards']:
            owner, *joint = routes[a]
            s = scenarios[a]
            require(s['wave'] == wave and len(s['ids']) == tasks[a]['cases23'], '场景归属或数量不符')
            for tag in s['ids']:
                result.append(item('CASE', wave + '/' + a + '/' + tag, owner, joint, a))
    summary['plan'] = Counter(i['kind'] for i in result)
    require(summary['plan'] == {'WKEY':1504, 'CASE':1562}, '验收键或命名场景丢失')
    return result


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('input', type=Path, help='414 报告 ZIP、解压目录或应用仓库')
    ap.add_argument('--plan-root', type=Path, help='另一个 main 检出目录或其 construction/plans')
    ap.add_argument('--source-root', type=Path, help='可选，对比工作树原 299 路径与 R997 旧摘要')
    ap.add_argument('--out', type=Path, help='只能创建新目录')
    ap.add_argument('--check', type=Path, help='复核已生成的 route.csv 全量键、归属与绑定')
    args = ap.parse_args()
    if args.source_root:
        require((args.source_root / 'app').is_dir(), '需要应用仓库')
    summary = dict(scope='MAPPING_ONLY_NO_ACCEPTANCE', plan='NOT_LOADED')
    rows = map_r997(original(args.input), summary, args.source_root)
    if args.plan_root:
        rows.extend(map_plan(args.plan_root, summary))
    indexed = {(r['kind'], r['key']):r for r in rows}
    require(len(indexed) == len(rows), '路由键重复')
    summary['rows'] = len(rows)
    summary['primary'] = {f'F{n:02d}':Counter(r['kind'] for r in rows if r['primary']==f'F{n:02d}')
                          for n in range(1,11)}
    if args.check:
        with args.check.open(encoding='utf-8-sig', newline='') as f:
            actual = list(csv.DictReader(f))
        require(len(actual) == len(rows) and {(r['kind'],r['key']):r for r in actual} == indexed,
                '路由漏项、重复、串批、改写或混入额外键')
        summary['check'] = 'ROUTING_MATCH'
    if args.out:
        args.out.mkdir(parents=True, exist_ok=False)
        with (args.out / 'route.csv').open('x',encoding='utf-8-sig',newline='') as f:
            writer = csv.DictWriter(f, fieldnames=FIELDS)
            writer.writeheader()
            writer.writerows(rows)
    print(json.dumps(summary, ensure_ascii=False, sort_keys=True, indent=2))


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, KeyError, csv.Error, zipfile.BadZipFile, EOFError) as e:
        sys.exit('NOT_VERIFIED ' + str(e))
