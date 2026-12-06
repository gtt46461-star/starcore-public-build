#!/usr/bin/env python3
"""Recreate the tracked-Java inventory and conservative type-reference graph from Git."""
import argparse
import collections
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

BASE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
PLAN = '7b051b66cea91a1c661eb87080dec394efa8de08:construction/plans/STARCORE_R34_4_FIELD294_REV5/audit/repair_cards.json'
NS = '{http://schemas.android.com/apk/res/android}'
PROD = 'app/src/main/java/'
GENERATED = 'app/build/generated/source/r967/'
FIXTURE = 'verification/r932/RawUpstreamHarnessR932.java'
REMOVE = re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'')
IMPORT = re.compile(r'\bimport\s+(static\s+)?([\w.*]+)\s*;')
PACKAGE = re.compile(r'\bpackage\s+([\w.]+)\s*;')
TOKENS = re.compile(r'\b[A-Z][\w$]*\b')
QUAL = re.compile(r'\b(?:[a-z_]\w*\.)+[A-Z]\w*\b')
GROUPS = [
    ('W01','报告生成、诊断与导出','Report|Diagnostic|Diagnosis|Export|SnapshotCP4|CheckBudget'),
    ('W02','存储、并发与资源维护','Storage|Disk|Retention|Quota|Heap|Memory|Oom|Persistence|Sqlite|SQLite|DbWrite|Writer|Archive|Maintenance|Database|Cache|Schema'),
    ('W04','精确结算、反馈及恢复','Settle|Feedback|Watchdog|Recover|BootReceiver|ServiceHealth|Outbox|Heartbeat|Reconcile'),
    ('W03','时钟、抓取、赛前分析与冻结','AutoFetch|Fetch|Predraw|PreDraw|Freeze|Frozen|Realtime|Prediction|Countdown|Polling|Canonical|Analysis|ProviderFreshness|Draw|Ingest|SingleFlight|V51Auto|Prepared'),
    ('W05','历史、复现、模型原件与兼容','History|Replay|Historical|Checkpoint|Manifest|Pin|ABI|Abi|Artifact|Restore'),
    ('W09','独立评估、资格与主链授权','Certificate|Certified|Qualification|DecisionGate|Deploy|Authoriz|RealBet|Production|Future|Calibration|FDR|Fdr|AlphaSpend|Holdout|Promotion|Admission|Risk'),
    ('W08','矩阵、图表、表页与研究展示','Matrix|Chart|Panel|GraphView|EvidenceView|Presenter|Workbench|Table|Activity|View$|Projection'),
    ('W06','训练、评估与任务流转','Train|Learning|Teacher|Optimizer|Dataset|Loss|Development|Scheduler|Task|Queue|Feature|Sample|Performance|Ranking|Backtest'),
    ('W07','创造、研究、原子与多机制演化','Formula|Research|Model|Atom|Family|Rule|Factor|Genet|Generation|Evol|Mutation|Fusion|Foundry|Strategy|Candidate|Genome|Campaign|Neural|Kernel|Expert|Probability|Math|Algorithm'),
]
SCOPES = [
    ('TEST_JVM','W10','JVM回归；仅保留工程用例和结果'),('TEST_ANDROID','W10','设备回归；同域模拟或设备结果'),
    ('TEST_COPY','W10','构建只拷入androidTest；核最终测试源集'),
    ('ARCHIVE_PLAN','W01','历史版本、示例和补丁；按引用核验原件'),
    ('ENG_TOOLS','W10','工程工具或参考源码；核调用工具及输出'),
    ('VERIFICATION','W10','验证、回放、历史快照或替身；核对应工程用例')
]

# Fixed audit decisions for files without a manifest-rooted type path.
# A port is the receiving boundary to test, never an instruction to start an extra writer.
REVIEW = [
 ('W01','DIAG','ReportReadContextCP4','B07R2BuildAuditManifest B07R2FullDiagnosticEngine B07ReinforcedDiagnosticEngine Batch34ReportR929 DecisionFunnelDiagnosisEngine DiagnosisFixPlanEngine DiagnosticSnapshotR815 RuntimeHealthLedgerR35 SelfDiagnosisEngine V45BuildIdentity V51CohortDiagnosisEngine V51LedgerDiagnosisEngine V51ModelHealthDiagnosisEngine V51OpportunityDiagnosisEngine ResearchReportRegistryR952 LosslessReportArchiveR971'),
 ('W08','PROJECTION','ResearchWorkbenchActivityR30R1','CollapsibleSectionController ReasonListAdapter UiSnapshotBuilder ResearchPageRegistryR952'),
 ('W02','MAINT','StorageMaintenanceServiceR82','DatabaseBackupEngine DatabaseCompactionSU2 LongTextStoreR815 ChunkedWriterR30'),
 ('W04','LEGACY_OWNER','AutoFetchService','AnalysisSingleFlightR35 BusinessReconcilerR35 DeferredEvidenceWriterR35 OosAfterDrawWriterR35 RealtimeTaskScheduler IssuePredictionLedgerStore NumberEventLedgerStore PositionActionLedgerStore V50BootstrapProvider V50PreDrawLedgerEngine V51IssuePredictionLedgerStore'),
 ('W03','TIMING','AnalysisRequestStoreR36','IssueFreshnessResolverR815 PipelineBudgetGovernor RealtimeContractR33 V51PerformanceSpanLedger DeterministicRuntimeCacheR811 V51IncrementalWindowCache'),
 ('W05','RESTORE','ResearchDirectorR952','BuildCohortMigrationEngine RuntimeReleaseEpochR816 V49ModelArtifact V50DecisionEnvelope V51DecisionEnvelope V51FeatureContractRegistry BundleManifestR952 ModelBundleLoaderR952 CoordinatorTxR30 EraManagerSU1 ReplayCheckpointR31 ResearchStudyCheckpointR31'),
 ('W07','FEATURE','ModernFamilyFactoryCP12','AiEnsembleJudgeEngine BayesianEvidenceFusionEngine BiasEvidenceEngine CandidateEvidenceEngine ContrastiveReasonEngine CounterfactualReasonEngine CrossPositionAssignmentResearchEngine DeepFeatureEngine DynamicWindowClusterEngine EvidenceRankerEngine FeatureAblationAttributionEngine K3RoleComboEngine ModuleEffectScoreEngine NeedSupplyReasonEngine NumberFeatureSnapshotV47 PositionStrengthEngine PreDrawReasonEngine ProfileFallbackEngine ReasonCausalMatrixEngine ResearchAblationR815 ResearchFailureAttributionR815 TeacherMatrixEngine ResearchFeatureSchemaR3611'),
 ('W06','MODEL','DevelopmentProductionCP12','Batch34TrainingCoreR929 DeepCandidateRuntimeR925 DeepLearningBridgeEngine DeepModelFamilyR929 DeepProfileEngine ManualDeepBacktestEngine ResearchDslCandidateRuntimeR811 ResearchModelCandidateRuntimeR811 BackgroundResearchCompletionGateR956 TimeBlockChampionEvaluator'),
 ('W07','GRAPH','CandidateCompilerR952','AtomQualityGraphR930 MoleculeGraphR952 TypedProgram VariableRefSU1'),
 ('W07','COUNTERFACTUAL','MutationGraphCP12','CausalEdgeR952 CausalEvidenceLedgerR952 CausalHypothesisGraphR952 CausalNodeR952 CausalValidationEngineR952 FailureRepairLoopR930 ResearchEvolutionDeltaR922'),
 ('W07','RETIRED','MutationGraphCP12','MutationPolicyR952'),
 ('W07','FAMILY','ModernFamilyFactoryCP12','ResearchIdeaFoundryR906 ResearchModuleContractR952 ResearchStrategyCatalogR820'),
 ('W09','QUAL','DecisionGateEngine','CandidateProbabilityContractR929 CandidateProbabilityTruthR930 CertificateStageProjectionR957 CoverageFrontierEngine CoverageFrontierReplayEngine PredictabilityPolicyR930 ProbabilityAuditEngine ProbeLanePolicyEngine PromotionGateEngine ResearchCertificationEngineR811 ResearchExperimentRegistryR929 ResearchHoldoutRegistryR811 ResearchLifecycleV3R930 ResearchPromotionGovernanceEngine V51ArtifactPromotionEngine V51ConformalSelectiveRiskEngine V51CrossBlockDomainCertificateEngine V51FalseDiscoveryGuard V51RelationGraphVerifier V51WindowCertificateEngine VersionScopedCalibrationEngine ActionRankContractR952 CalibrationContractR952 CertificateEvaluatorR952 ParetoArchiveR952 PredictabilityContractR952 TrialRegistryR952 LegacyAuditSU2 PairedComponentStudyR30R1 PairedEvidence QualityExperimentR341'),
]

def scope(path):
    if path.startswith(PROD):
        return 'APP'
    if path.startswith(GENERATED):
        return 'GEN_APP'
    if path == FIXTURE:
        return 'TEST_COPY'
    for prefix, name in [('app/src/test/java/','TEST_JVM'),('app/src/androidTest/java/','TEST_ANDROID'),
                         ('construction/','ARCHIVE_PLAN'),('tools/','ENG_TOOLS'),('verification/','VERIFICATION')]:
        if path.startswith(prefix):
            return name
    raise ValueError('Unclassified source set: '+path)

def git(repo,*args):
    return subprocess.check_output(['git','-C',str(repo),*args])

def tracked(repo):
    rows = {}
    for record in git(repo,'ls-tree','-rz',BASE).split(b'\0'):
        if not record:
            continue
        meta, raw = record.split(b'\t',1)
        path = raw.decode()
        if path.endswith('.java'):
            rows[path] = meta.decode().split()[2]
    return rows

def read_source(repo,path,sha):
    file = repo/path
    if file.is_file():
        blob = file.read_bytes()
        digest = hashlib.sha1(('blob '+str(len(blob))).encode()+b'\0'+blob).hexdigest()
        if digest == sha:
            return blob.decode('utf-8-sig')
    return git(repo,'cat-file','blob',sha).decode('utf-8-sig')

def routes(roots,edges):
    prev = {key:0 for key in sorted(roots)}
    queue = collections.deque(prev)
    while queue:
        caller = queue.popleft()
        for child in sorted(edges[caller]):
            if child not in prev:
                prev[child] = caller
                queue.append(child)
    return prev

def as_gzip(rows):
    buf = io.StringIO(newline='')
    out = csv.writer(buf,delimiter='\t',lineterminator='\n')
    out.writerows(rows)
    raw = buf.getvalue().encode()
    sink = io.BytesIO()
    with gzip.GzipFile(filename='',fileobj=sink,mode='wb',mtime=0) as fp:
        fp.write(raw)
    return sink.getvalue()

def generate(repo,cards):
    source = tracked(repo)
    paths = sorted(path for path in source if scope(path) in ('APP','GEN_APP'))
    ids = {p:i+1 for i,p in enumerate(paths)}
    names, packages, bodies, imports = {}, {}, {}, {}
    for path in paths:
        key = ids[path]
        code = REMOVE.sub(' ',read_source(repo,path,source[path]))
        pkg = PACKAGE.search(code).group(1)
        name = pkg+'.'+Path(path).stem
        if name in names:
            raise ValueError('Duplicate file type: '+name)
        names[name] = key
        packages[key] = pkg
        imports[key] = IMPORT.findall(code)
        bodies[key] = IMPORT.sub(' ',PACKAGE.sub(' ',code))
    edges = {i:set() for i in ids.values()}
    incoming = {i:set() for i in ids.values()}
    for key,code in bodies.items():
        used = edges[key]
        visible = {packages[key]}
        for is_static,term in imports[key]:
            if is_static:
                # Static import may be unused. Omit this edge unless declaring type also appears in code.
                continue
            if term.endswith('.*'):
                visible.add(term[:-2])
            elif term in names and re.search(r'\b'+re.escape(term.rsplit('.',1)[-1])+r'\b',code):
                used.add(names[term])
        for token in set(TOKENS.findall(code)):
            for pkg in visible:
                value = names.get(pkg+'.'+token)
                if value:
                    used.add(value)
        for full in set(QUAL.findall(code)):
            if full in names:
                used.add(names[full])
        used.discard(key)
        for dep in used:
            incoming[dep].add(key)
    xml = ET.fromstring(git(repo,'show',BASE+':app/src/main/AndroidManifest.xml'))
    gradle = git(repo,'show',BASE+':app/build.gradle').decode()
    namespace = re.search(r"\bnamespace\s*['\"]([^'\"]+)",gradle).group(1)
    declared = {}
    for node in xml.iter():
        if node.tag not in ('activity','service','receiver','provider','application'):
            continue
        component = node.get(NS+'name')
        if component and component.startswith('.'):
            key = names[namespace+component]
            declared[key] = node.tag+'@'+node.get(NS+'process','main')
    via_manifest = routes(declared,edges)
    via_service = routes([names[namespace+'.AutoFetchService']],edges)
    anchor = collections.defaultdict(list)
    for card in cards:
        for position in card['anchors']:
            pair = (card['wave'],card['id'])
            lst = anchor[position['path']]
            if pair not in lst:
                lst.append(pair)
    review = {n:(w,policy,owner) for w,policy,owner,ns in REVIEW for n in ns.split()}
    if sum(len(ns.split()) for w,policy,owner,ns in REVIEW) != len(review):
        raise ValueError('Duplicate exceptional disposition')
    unknown = {Path(path).stem for path,key in ids.items() if key not in via_manifest}
    if set(review) != unknown:
        raise ValueError('Unresolved review routing: '+repr(sorted(unknown ^ set(review))))
    app_stems = {Path(path).stem for path in ids}
    if any(owner not in app_stems for w,policy,owner,ns in REVIEW):
        raise ValueError('Invalid review port')
    info = {k:(w,role) for k,w,role in SCOPES}
    nonprod = [['path','git_blob','scope','wave','purpose_and_evidence']]
    for path in sorted(source):
        group = scope(path)
        if path not in ids:
            nonprod.append((path,source[path],group,*info[group]))
    prod = [['id','path','git_blob','scope','review_waves','routing_basis','role_hint','rev5_cards',
             'manifest_declaration','manifest_prev','service_prev','type_refs_out','type_refs_in','exception_policy','receiving_port_to_test','field_proof']]
    pending = []
    for path,key in ids.items():
        label,role = next(((w,r) for w,r,pat in GROUPS if re.search(pat,Path(path).stem)),('W10','跨域或基础类；由调用者确认实际职责'))
        if scope(path)=='GEN_APP':
            label,role='W01','生成的数值语义身份；核生成、编译、打包和读回'
        entries = anchor[path]
        waves = ','.join(sorted({w for w,c in entries})) if entries else label
        strategy = 'CARD' if entries else ('BUILD_SOURCE' if scope(path)=='GEN_APP' else 'REVIEW_ROUTE')
        role_hint = '/'.join(dict.fromkeys(card['title'] for card in cards if any(c==card['id'] for _,c in entries))) if entries else role
        exception,port='',''
        if key not in via_manifest:
            pending.append(path)
            assigned,exception,port = review[Path(path).stem]
            waves=','.join(sorted(set(waves.split(','))|{assigned})) if entries else assigned
            strategy = 'CARD+EXCEPTION' if entries else 'EXCEPTION'
            role_hint = role_hint if entries else '见 JAVA_CHAIN 对应专项验收及接线口'

        prod.append((key,path,source[path],scope(path),waves,strategy,role_hint,','.join(c for w,c in entries),
                     declared.get(key,''),via_manifest.get(key,''),via_service.get(key,''),
                     ','.join(map(str,sorted(edges[key]))),','.join(map(str,sorted(incoming[key]))),exception,port,'NEEDS_ROLE_EVIDENCE'))
    counts = dict(sorted(collections.Counter(scope(p) for p in source).items()))
    stats = dict(base=BASE,tracked=len(source),groups=counts,primary_types=len(ids),manifest_roots=len(declared),
                 manifest_type_reached=len(via_manifest),service_type_reached=len(via_service),edges=sum(map(len,edges.values())),
                 no_manifest_type_path=len(pending),no_incoming_type_refs=sum(not v for v in incoming.values()),
                 design_card_production_files=sum(1 for p in paths if anchor[p]))
    return {'java_inventory_app.tsv.gz':as_gzip(prod),'java_inventory_other.tsv.gz':as_gzip(nonprod),
            'java_inventory_summary.json':(json.dumps(stats,indent=2,sort_keys=True)+'\n').encode()}

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--source',type=Path,required=True,help='application Git clone containing the fixed baseline commit')
    ap.add_argument('--cards',type=Path,help='optional external Rev5 repair_cards.json; by default read it from pinned Git')
    ap.add_argument('--output',type=Path,default=Path(__file__).resolve().parents[1]/'audit')
    ap.add_argument('--write',action='store_true',help='replace generated inventory in the output directory')
    args = ap.parse_args()
    data = args.cards.read_bytes() if args.cards else git(args.source,'show',PLAN)
    files = generate(args.source,json.loads(data))
    for name,content in files.items():
        dest = args.output/name
        if args.write:
            dest.parent.mkdir(parents=True,exist_ok=True)
            dest.write_bytes(content)
        else:
            original = dest.read_bytes()
            # Decompressed table bytes must match; zlib releases may encode the same table differently.
            ok = gzip.decompress(original) == gzip.decompress(content) if name.endswith('.gz') else original==content
            if not ok:
                raise SystemExit('MISMATCH '+str(dest))
    sys.stdout.write(files['java_inventory_summary.json'].decode())
if __name__=='__main__':
    main()
