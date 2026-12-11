"""Replay two 296 read paths with fixed product source and isolated rows, without a phone."""
import argparse
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile

REV='3d1743718be7905fd700856f6a336e26afe9f7c9'
BASE='app/src/main/java/com/ethk3/novaonepro/'
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('repo',type=Path)
def run(repo):
    def src(name):
        return subprocess.check_output(['git','-C',str(repo),'show',REV+':'+BASE+name+'.java']).decode()
    with tempfile.TemporaryDirectory() as td:
        tmp=Path(td)
        feature=tmp/'DeepFeatureEngine.java'
        feature.write_text(src('DeepFeatureEngine'))
        probe=Path(__file__).resolve().with_name('LegacyFeatureProbe.java')
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-d',str(tmp),str(feature),str(probe)],check=True)
        feature_result=subprocess.check_output(['java','-cp',str(tmp),'LegacyFeatureProbe'],text=True).strip()
    history=src('HistoryActivity')
    raw=re.search(r'String sql=(.*?);\s*c=store',history,re.S)[1]
    tables=dict(re.findall(r'\b(TABLE_[A-Z0-9_]+)\s*=\s*"([^"]+)"',src('DbHelper')))
    limit=int(re.search(r'\bUI_PAGE_SIZE = (\d+)',src('AppConfig'))[1])
    def sql(offset):
        tokens=re.split(r'\s*\+\s*',raw)
        def decode(token):
            if token.startswith('"'):return json.loads(token)
            if token.startswith('DbHelper.'):return tables[token.split('.')[1]]
            return {'AppConfig.V50.UI_PAGE_SIZE':str(limit),'requestedOffset':str(offset)}[token]
        return ''.join(map(decode,tokens))
    db=sqlite3.connect(':memory:')
    statement=sql(0)
    for table,alias in re.findall(r'(?:FROM|JOIN) (\w+) (\w+)',statement):
        cols=sorted(set(re.findall(r'\b'+alias+r'\.(\w+)',statement)))
        db.execute('CREATE TABLE '+table+'('+','.join(c+(' TEXT' if c in ('issue','target_issue') else ' INTEGER') for c in cols)+')')
    draws=tables['TABLE_DRAWS']
    db.executemany('INSERT INTO '+draws+'(issue,dirty) VALUES (?,0)',[(str(202612060101+i),) for i in range(2*limit)])
    first=[r[0] for r in db.execute(sql(0))]
    next_before=[r[0] for r in db.execute(sql(limit))]
    no_more=[r[0] for r in db.execute(sql(2*limit))]
    db.execute('INSERT INTO '+draws+'(issue,dirty) VALUES (?,0)',('202612060200',))
    next_after=[r[0] for r in db.execute(sql(limit))]
    assert not set(first)&set(next_before) and len(next_before)==limit and not no_more
    assert set(first)&set(next_after)=={first[-1]} and next_before[-1] not in next_after
    assert 'next.setEnabled(rows.size()>=AppConfig.V50.UI_PAGE_SIZE)' in history
    return dict(feature=feature_result,history={'page_size':limit,'overlap_after_new_draw':first[-1],'pushed_to_later_page':next_before[-1],
        'full_last_page_size':len(next_before),'following_page_size':len(no_more)})
if __name__=='__main__':
    print(json.dumps(run(parser.parse_args().repo),indent=2))
