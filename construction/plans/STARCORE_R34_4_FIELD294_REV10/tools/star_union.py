"""Construct the 179-file union from the two frozen static-graph audits."""
import argparse
import csv
from collections import Counter
import gzip
import io
from pathlib import Path

# These eleven have explicit compiled paths despite the lexical scan. Ports name observed code; acceptance remains to be proven.
EXTRA = {
    'RetentionDurableModelQuotaCP12': ('W02','r952/ResearchMigrationRegistryR952.java:277 → RetentionDurableModelQuotaCP12.schema','现有库升级后读回模型计量触发器，合法样本正常写入；越过已配置配额时返回可判定原因并保持旧模型完整。'),
    'RetentionWorkingStorageQuotaCP12': ('W02','r952/ResearchMigrationRegistryR952.java:280 → RetentionWorkingStorageQuotaCP12.schema','覆盖升级前后重算在用训练引用与计量，模拟配额拒绝并重试，既有引用不丢失且同一引用不重复占用。'),
    'StallStacksR27': ('W10','strategyv2/RuntimeCoordinatorR26.java:805 → StallStacksR27.start','在相应调试变体初始化时至多生成一个栈采样线程；发布变体按 BuildConfig.DEBUG 跳过，原有业务保持可运行。'),
    'CapabilityTracePageR952': ('W10','ReportCheckRegistryCP12.java:150 → CapabilityTracePageR952.renderSnapshotCP4','从普通检测导出重新打开 RSEC-025，核对冻结快照内能力来源及缺失原因，导出过程不写入训练或决策。'),
    'ModernResearchProgressR78': ('W07','RuntimeTruthSnapshotR906.java:362,1573 → ModernResearchProgressR78.render','同一业务水位比较普通读取和固定报告快照的现代研究进度；有数据时匹配持久行，空时列出原因，历史待结算不得算作现代训练。'),
    'ResearchSettlementHookRegistryR952': ('W04','SettlementCoordinatorR815.java:284 → ResearchSettlementHookRegistryR952.dispatchCompleted','经唯一结算入口传递游戏/期号及结算哈希；重复回放不重复应用已完成反馈，缺前件时保留可追溯待办。'),
    'FrozenSurfaceR26': ('W03','strategyv2/FrozenSurfaceStoreR26.java:21 → FrozenSurfaceR26 构造器','用固定赛前原件复算与读回位置、三个号码及选择掩码；非法维度或重复号码拒绝，不写新的决策。'),
    'FrozenSurfaceStoreR26': ('W03','ReportExportServiceCP4.java:607 → FrozenSurfaceStoreR26.exportJson','固定快照导出 R26_FROZEN_SURFACE.json，按期核读当时的概率面和选中动作；缺数据时保持空或归因，不回填赛后结果。'),
    'StartupProbePolicyR343': ('W10','StartupStageJournalR341.java:359–379 → StartupProbePolicyR343.hasProbeBudget/due','验证同一启动早于五分钟不放行、到期及新启动可尝试；同依赖最多三次，获得探测资格不产生 READY 或 BET。'),
    'StrategyRuntimeSU1': ('W07','r952/ResearchDirectorR952.java:28,174 → StrategyRuntimeSU1.capture/completed','从真实研究调度读出预开奖 capture 与同一期开奖后 completed 的记录、哈希与重试行为；不因研究钩子产生第二个真实下注。'),
    'Su2CommitAuthorityR30': ('W10','CertifiedPredictionR974.java:400 → Su2CommitAuthorityR30.verifyFrozen','同一候选走既有唯一授权门；预冻结证明与动作一致时按现行其他约束裁决，错期/改动作必须拒绝，不新增写者。'),
}
def table(path,key='path'):
    with gzip.open(path,'rt',encoding='utf-8',newline='') as fh:
        rows=list(csv.DictReader(fh,delimiter='\t'))
    result={row[key]:row for row in rows}
    if len(rows)!=len(result): raise ValueError('duplicate keys in '+str(path))
    return result
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('plan',type=Path)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    root=args.plan/'audit'
    call=table(root/'product_port_followup.tsv.gz');syntax=table(root/'fullscan/unresolved_java_uses.tsv.gz')
    inventory=table(root/'java_inventory_app.tsv.gz');bytecode=table(root/'product_bytecode.tsv.gz','source')
    x,y=set(call),set(syntax)
    assert (len(x),len(y),len(x&y),len(x-y),len(y-x),len(x|y))==(168,132,121,47,11,179)
    assert {Path(p).stem for p in y-x}==set(EXTRA)
    entries=[]
    for path in sorted(x|y):
        raw=inventory[path]
        if path in call:
            r=call[path];wave=r['wave'];port=r['port_to_investigate'];accept=r['acceptance_for_this_file']
            assert r['blob']==raw['git_blob']
            group='both' if path in syntax else 'bytecode_followup_only'
            basis='product_port_followup.tsv.gz'
        else:
            wave,port,accept=EXTRA[Path(path).stem]
            assert raw['review_waves']==wave and bytecode[path]['manifest_roots_via_file_call_edges']
            group='lexical_followup_only'
            basis='java_inventory_app.tsv.gz + current caller in port'
        assert wave and port and accept
        entries.append((path,raw['git_blob'],group,wave,port,accept,basis,syntax.get(path,{}).get('observed_evidence','')))
    args.output.parent.mkdir(parents=True,exist_ok=True)
    with args.output.open('wb') as stream,gzip.GzipFile(filename='',fileobj=stream,mode='wb',mtime=0) as gz,io.TextIOWrapper(gz,encoding='utf-8',newline='') as fh:
        writer=csv.writer(fh,delimiter='\t',lineterminator='\n')
        writer.writerow(['path','git_blob','comparison','wave','port_to_investigate','acceptance','routing_source','lexical_usage_evidence'])
        writer.writerows(entries)
    print(dict(sorted(Counter(row[2] for row in entries).items())),len(entries))
if __name__=='__main__':main()
