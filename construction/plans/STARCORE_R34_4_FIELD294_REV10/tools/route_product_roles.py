"""Join the 296 bytecode result to the exact source-role inventory and enumerate role verification work."""
import csv,gzip,io
from pathlib import Path

RULES = [
    (('ResearchSemanticsGeneratedR967','AtomCatalogPinnedCP12','TrainingCodeIdentityR964'),
     'DevelopmentProductionCP12','常量/生成身份，核使用方编译期展开的值和实际快照哈希。'),
    (('V48BuildManifest','V49BuildManifest'),'ReportReadContextCP4','核历史 manifest 的兼容回读，回放已知版本并拒绝错版本。'),
    (('FullInformationLearningEngine','V50FullInformationLearningEngine'),'DevelopmentProductionCP12','以同一赛前样本回放实训投影，核标签可见时点及消费回执。'),
    (('HistoricalDrawImportEngine',),'AutoFetchService','用既有历史导入入口校验一期只入库一次，历史回补不能成为正式赛前冻结。'),
    (('ResearchSchemaR30R1','SqlStatementsSU1'),'DatabaseCoordinator','核实际建表语句和读表方，迁移后重开户，保留旧数据。'),
    (('StructureGeneratorRegistryR30','StructureWindowR30','Batch34ResearchLifecycleR929'),'ModernFamilyFactoryCP12','枚举已声明注册项，回读一条结构哈希、训练义务和消费者。'),
    (('DiagnosisTextSU2','DiagnosticObservationEngine','RootCauseAttributionEngine','V49CauseAttributionEngine','V50CauseResponsibilityEngine','MetricCardMapR29'),'ReportReadContextCP4','从已存在的原始证据验证相同诊断结果和版本；格式化类不另写业务表。'),
    (('Final40ContractAuditor','OosWriteAuditEngine'),'DecisionGateEngine','复验审计观察输入、拒绝分支与唯一写者。'),
    (('AlgorithmRegimeEvidenceR923','CandidateDecisionFunnelLogEngine','StrategyExecutionTraceEngine'),'ResearchDirectorR952','对同一候选找到原事件、研究产物和真实消费者，独立记录兼容读取。'),
]
def build(root):
    audit=root/'audit'
    def rows(name):
        with gzip.open(audit/name,'rt') as stream: return list(csv.DictReader(stream,delimiter='\t'))
    old={r['path']:r for r in rows('java_inventory_app.tsv.gz')}
    out=io.StringIO()
    writer=csv.writer(out,delimiter='\t',lineterminator='\n')
    writer.writerow(['path','blob','wave','type_path_previously','role','port_to_investigate','acceptance_for_this_file'])
    for current in rows('product_bytecode.tsv.gz'):
        if current['manifest_roots_via_file_call_edges']:continue
        path=current['source']
        prev=old[path]
        role=prev['exception_policy']
        port=prev['receiving_port_to_test']
        if port:
            acceptance='按 ROLE_EVIDENCE.md 的 '+role+' 类合同从 '+port+' 普通入口读取该职责的实际输入、原件和消费结果，说明当前文件或等价实现；保留失效/等待反例。'
        else:
            stem=Path(path).stem
            if stem.startswith(('V50','V51')) and stem.endswith('Artifact'):
                port='FrozenCandidateAdapterR958'
                acceptance='读取历史制品的实际字段与版本，比较当前适配器；已有等价行为保留，不给旧模型新增出手权。'
            else:
                port,acceptance=next((port,spec) for names,port,spec in RULES if stem in names)
            role='VERIFY_SOURCE_OR_EQUIVALENT'
        writer.writerow([path,prev['git_blob'],prev['review_waves'],prev['manifest_prev'],role,port,acceptance])
    (audit/'product_port_followup.tsv.gz').write_bytes(gzip.compress(out.getvalue().encode(),mtime=0))
if __name__=='__main__':build(Path(__file__).resolve().parent.parent)
