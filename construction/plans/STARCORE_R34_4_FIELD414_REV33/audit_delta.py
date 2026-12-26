#!/usr/bin/env python3
"""复算 414 补充审查表。输出为快照读数与拟议处理，不能授予任何验收状态。"""
import argparse
import collections
import csv
import hashlib
import io
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SHA = 'a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59'
TASKS = """seed-incumbent 02.1 06.1 按原业务键排队登记在用种子 释放写闸后只提交一次且可读回
incumbent-forecast 03.1 03.2 补齐断档再核对目标与输入 连续输入恢复且晚到不补造
legacy-generation 03.1 06.2 校验旧路径所需连续历史并隔离未足样本 3399与3400行分别测拒绝及后续准入
artifact-retention 02.3 06.1 追查回收根元数据和全部引用 缺根保全原件且恢复后核销实际释放字节
publish-models 02.1 06.1 恢复影子生命周期写入并校验模型版本 注入写拒绝后重试且首个消费者读到正确版本
foundry-su2 06.2 02.4 持久化算力等待与恢复游标 释放容量后旧任务获得预算并产出新训练回执
foundry-su1 02.1 06.1 保留受阻的检查点失效事务 断电重启只失效指定版本且保留父代
archive 02.3 02.1 重试传递引用登记并核对引用闭包 写拒绝时保全文件且回读后才准回收
daily-close 02.1 04.2 按日期恢复待结账事务 重复跨日执行且核对实际已结分母
r27-evolution 02.2 07.1 将触发器间接写入列入同一所有者计划 真实触发与重试成功且越权写仍被拒绝
r27-atoms 05.1 02.2 进化提交后按依赖键唤醒原子任务 失败不冒进且成功后首个原子被评分
r27-atomnet 06.3 03.2 查切分时钟和训练输入世代 未达时钟拒绝且满足后提交真实优化器步
r27-calibration 06.2 08.1 提供校准独立配额并隔离选择样本 释放容量后用未参与拟合样本复算校准误差
r27-chart-cache 09.2 02.4 按可见范围分片刷新只读缓存 释放容量后回读图点且打开界面不触发训练
r27-observatory-r1 05.3 09.2 核对研究来源页与唤醒水位 无新页合法等待且新页只消费一次
r27-study-r1 05.3 07.1 进化完成后投递同一研究动作 追到下一轮子代或有依据的否决
r27-matrices-r1 05.2 09.2 核对矩阵新来源页与消费游标 新页到达后输入摘要与消费回执成对
lifecycle-schema 02.2 10.1 比对生命周期结构清单和迁移代次 无新增对象可等待且新增后恢复校验
cold-rebirth-r34 02.1 06.1 排空占写故障后重试新模型发布 不继承旧资格且同一发布仅生效一次
modern-research-continuity 04.3 06.2 抢占后保存分支游标并恢复空闲配额 多次实时抢占后逐路核对22条分支的完成或等待
schema-base 02.2 10.1 回查初始化条件与职责迁移 空库和旧库均校验结构且重复启动不重建
qualification 08.1 04.1 核对候选冻结和资格队列入口 无合法未来不得授证且合成合格输入可消费
aggregate-evidence 08.1 04.3 恢复同源证据聚合并区分样本角色 同期多动作不重复累计且丢项可定位
legacy-replay 06.2 03.1 恢复历史重放来源与起点 断点重放与整段相同且不进入自然未来
warm-candidates 06.1 02.3 核对旧权重与数值接口版本 兼容时无损续训且不兼容保全旧父代
live-model-training 06.3 04.3 结算后以有效标签驱动实时更新 先预测后学习且重试不重复更新
live-forecast-preparation 04.1 03.2 核对目标时限和冻结任务触发 开奖后拒绝回填且未开目标可冻结
ablation 07.1 06.2 绑定同机会去支对照任务 对照缺席不得计算净提升
campaign-audit 01.2 07.2 核对实验生命周期和审计任务入口 过期与运行中均不自动计作成功
r27-live 04.1 02.4 查实时入口与实际发布回读 有效目标交付且缺输入显示真实拒因
r27-abi 06.1 10.1 检查数值接口版本与恢复路径 兼容及不兼容各验证一次并回读状态
r27-legacy-export 09.1 10.1 检查兼容导出触发器和旧读者 取消后旧成功包仍可打开且同版可重导"""
EXPERT = {
    'R26_EXPERT_AUDIT': ('02.1','06.2','按专家和实验键恢复审计写入','拒写后重试不重复计数且查到实际实验结果'),
    'R31_GC_REGISTER_PREPARED': ('02.3','02.1','修复准备态文件登记与写入退让','写拒绝不误删且重启后同一原件只登记一次'),
    'TASK': ('06.2','02.4','排查算力等待与轮转公平性','释放容量后核对专家独立进度和产物'),
}
ROUTES = """IDENTITY 01.1 比对发布清单、构建回执和安装身份
R27_01_WIN_RATE_TRUTH 08.1 复核冻结后独立样本与完整分母
R27_02_EVOLUTION_TRUTH 07.1 核对父子同机会收益和负结果
R27_03_CONTINUOUS_RUNTIME 02.4 按任务和实际业务进度复测抢占恢复
R27_04_UPGRADE_CONTINUITY 10.1 比对升级前后持久状态和可恢复输入
R29_12_ACCEPTANCE_GAPS 01.2 将44个历史指标与当前指标分版复核
REQUIREMENTS 01.2 核对原需求和文件卡双向绑定
DATA 03.1 检查连续历史和排列合法性
OPPORTUNITY 08.1 对账全部目标、合格期与实际出手机会
FETCH 03.3 记录发起、响应、首次可见与提交时钟
SETTLEMENT 04.2 逐笔核对冻结、结果和唯一结算
FREEZE 04.1 回读截止前锁定的输入与动作
AUTHORITY 08.2 实测证书撤销和唯一授权入口
ATOMS 05.1 核对实际原子输入、评分和去支对照
FAMILIES 05.2 区分家族登记、业务产物与消费
EXPERTS 06.2 核对每位专家实际训练进度与产物
TRAINING 06.1 重启前后比对标签、参数和游标
EVOLUTION 07.1 复算变异、双亲和淘汰谱系
FAILURES 01.3 每类故障绑定修前反例和修后结果
ABLATION 07.1 同一期同候选对照支路复算净贡献
EVIDENCE 08.1 分开历史、保留集和独立未来
CALIBRATION 06.2 复算选位前后概率和校准误差
RANKING 08.1 按冻结排名重建独立比较
ACTION_SURFACE 04.1 逐项复算100面与1200动作
OWNER 08.2 拒绝旁路正式写入并检查唯一结算
PERFORMANCE 03.3 分阶段采集端到端耗时并列超限样本
BACKGROUND 02.4 无界面复核服务与业务心跳
RETENTION 02.3 核对引用保护、热库边界和实际回收
RECOVERY 02.1 故障重放后对账待办与提交结果
UI 09.2 分辨空数据、缺源、超时和分页
SOURCE 01.2 核对调用链与可读源码覆盖范围
DEVICE 10.1 在隔离测试之外另测正常后台生命周期
CONCLUSION 10.1 分栏核对工程、质量、覆盖和正式状态
POLICY_IDENTITY 06.1 核对策略、检查点和版本兼容
AVAILABILITY 03.2 冻结仅允许使用真实可见的输入
EXPERIMENT_LEDGER 07.2 分开尝试、失败、无变化和真实采纳
TEST_BUDGET 08.1 复核搜索预算与跨次观察支出
PUBLICATION_RECOVERY 06.1 提交前后中断并独立读回发布状态
BUILD_IDENTITY 10.2 比对源码树、构建、安装与交付回读
SUPPLY_CHAIN 10.2 对照依赖锁、许可与实际制品
SLO_BUDGET 03.3 按时钟分母分别复核研究CPU和实时耗时
MERGE 01.2 保留双来源变更、冲突和逐键结论
CONTINUOUS_RUNTIME 02.4 核查会话、阻塞状态与下一次唤醒
FAIR_CAPABILITY_SERVICE 06.2 分家族核对服务时长、等待年龄和实际游标
LOSSLESS_IDENTITY 10.1 对照旧协议和升级向量回归"""
NEED = dict(TRAINING_FAMILY_EXECUTION='06.1', TEN_POSITION_TRAINING_SURFACE='06.3',
            RESEARCH_ACTION_CONSUMPTION='05.3', INDEPENDENT_QUALIFICATION='08.1',
            DECISION_SETTLEMENT='04.2', TABLE_SOURCE_AUDIT='09.2',
            PERSISTED_FAULT_TRACE='02.1', CAPABILITY_NEED_DISCOVERY='01.2')
OTHER = dict(GENERATION='07.1 代际', OPERATORS='07.1 算子', FAMILIES='05.2 家族',
             ATOMS='05.1 原子', REPAIR='07.2 修复尝试', STRUCTURE='05.2 结构',
             LEDGER='01.2 诊断账本', STORAGE='02.3 存储', ABLATION='07.1 消融')
STATES = ('INSUFFICIENT','OBSERVED','PARTIAL','NOT_DEPLOYED')


def require(ok, label):
    if not ok:
        raise ValueError(label)


def encode(rows):
    buf = io.StringIO(newline='')
    csv.writer(buf, lineterminator='\n').writerows(rows)
    return buf.getvalue().encode('utf-8')


def count(items):
    return dict(collections.Counter(items))


def select(obj, names):
    return {k:obj[k] for k in names.split()}


def task_rows(runtime, fair, slo):
    todo = {k:fields for k,*fields in (line.split() for line in TASKS.splitlines())}
    stuck = {k:(state,trace) for k,state,trace in
             (raw.split(':',2) for raw in runtime['stuckTasks'])}
    never = set(runtime['neverRunTasks'])
    keys = sorted(set(stuck) | never)
    require((len(stuck),len(never),len(keys)) == (35,16,47), '任务分母')
    cpu = {r['task_id']:r for r in fair['metricResults']['cpuMs']['value']}
    slices = {r['task_id']:r['slices'] for r in slo['metrics']}
    rows = ['任务 受阻标记 未运行标记 受阻类型 原因码 操作 提交结果 调度状态 调度进度非零 最近CPU毫秒 保留切片数 主责 联验 处置 复测'.split()]
    for k in keys:
        state, trace = stuck.get(k, ('',''))
        op = re.search(r';operation=([A-Z0-9_]+)', trace)
        op = op[1] if op else ''
        tx = re.search(r';commit=([A-Z_]+)', trace)
        if 'cause=' in trace:
            reason = trace.split('cause=',1)[1].split(';')[0].split('|')[0]
            reason = re.sub(':[0-9a-f]{20,}$','',reason)
        elif k == 'modern-research-continuity':
            reason = 'PERIOD_PENDING / REVIEW_ONLY / YIELD_P0_PRESSURE_AFTER_OWNER / 0/22'
        else:
            reason = trace or '仅有未运行标记，须查首次有效进度'
        route = EXPERT[op] if k.startswith('expert-') else todo[k]
        rec = cpu[k]
        rows.append([k,int(k in stuck),int(k in never),state,reason,op,tx[1] if tx else '',
                     rec['status'],int(rec['last_progress']>0),rec['last_cpu_ms'],slices.get(k),*route])
    stats = dict(stuck=len(stuck), never=len(never), both=sorted(set(stuck)&never), union=len(keys),
                 stuckKinds=count(row[3] for row in rows[1:] if row[1]),
                 waitKindDistribution=runtime['waitKindDistribution'],
                 neverWithRetainedSlices=sum(slices.get(k,0)>0 for k in never),
                 scope='标记来自R27任务清单。调度状态来自FAIR的cpuMs，保留切片来自SLO，可能跨版本。未运行标记不能推断从未被调度，空白不计为零。')
    return rows, stats


def need_rows(needs):
    rows=['需求键 名称 原责任批 分类 主责 邻近对象 所需输入 声明入口 生产用途 消费用途 处置 正测 反测 可授权正式'.split()]
    for n in needs:
        methods = [o['class'].split('.')[-1]+'.'+o['method'] for o in n['requiredOwnerInspections']]
        rows.append([n['needKey'],n['title'],n['ownerBatch'],n['classification'],NEED[n['needKey']],
                     '、'.join(n['closestExistingObjects']),'、'.join(n['requiredInputs']),'、'.join(methods),
                     n['producerPurpose'], n['consumerPurpose'], n['nextAction'],
                     n['positiveVerification'],n['negativeVerification'],int(n['mayAuthorizeReal'])])
    require(len(rows)==9 and {i[0] for i in rows[1:]}==set(NEED),'需求键')
    return rows


def section_rows(sections, more):
    routes = {k: (owner,action) for k,owner,action in (line.split() for line in ROUTES.splitlines())}
    require(set(routes)==set(sections) and len(sections)==45,'R26章节')
    require({s['section'] for s in more}==set(OTHER) and len(more)==9,'升级章节')
    rows=[['来源','章节键','名称','状态','主责','导出或记录行数','子项数',*STATES,'子项键及状态','采集或复测建议']]
    total=collections.Counter()
    for k, section in sections.items():
        owner, action = routes[k]
        raw = section.get('metricResults')
        items = [(r['metricId'],r['status']) for r in raw] if isinstance(raw,list) else [
            (i,m['status']) for i,m in (raw or {}).items()]
        counts = collections.Counter(v for i,v in items)
        require(set(counts)<=set(STATES) and len(dict(items))==len(items), '子项状态或重复键')
        total.update(counts)
        rows.append(['R26_REPORT',k,section['title'],section['status'],owner,section.get('exportedRows'),
                     len(items) if raw is not None else None,
                     *[counts[state] if raw is not None else None for state in STATES],
                     '、'.join(i+'='+st for i,st in items),action])
    for r in more:
        owner, title=OTHER[r['section']].split()
        rows.append(['UPGRADE_DIAGNOSIS.r30Sections',r['section'],title,r['status'],owner,
                     r['records'],None,None,None,None,None,'',r['reason']+'。'+r['collectionAction']])
    require(sum(total.values())==291,'指标分母')
    return rows, dict(R26=count(s['status'] for s in sections.values()),
                      R26_metricResults=total, r30Sections=count(s['status'] for s in more),
                      scope='R26子项按章节内的metricResults计，含R29旧口径44项。缺子项字段留空，不能叠加R30当前指标。')


def lifecycle_summary(lifecycle):
    m,h,r,g,c=[lifecycle[key]['value'] for key in ('matrixChainR24','hypothesisCreditR31',
        'checkpointRecoveryR335','checkpointGcR31','researchConsumptionR343')]
    windows={}
    for key,group in c['budgetExecutionWindows'].items():
        w=group['windows']
        totals={f:sum(row[f] for row in w) for f in
                'read stored grantedMs observedCpuNs positiveCpuExecutions parked wait progress workUnits products born trained accepted failed pending'.split()}
        windows[key]=dict(status=group['status'],hasEarlier=group['hasEarlier'],windows=len(w),
            closed=sum(row['closed'] for row in w),statusCounts=count(row['status'] for row in w),
            formalAuthority=sum(row['formalAuthority'] for row in w),totals=totals)
    require(set(windows)=={'R16','MATRIX:RESOURCE_EFFICIENCY'},'预算窗口来源')
    return {
        '说明':'生命周期数据另行读取。预算按各来源最近窗口逐列相加，含未关闭窗口，不合并两来源，不代表独立样本或历史总量。回收使用保留的最近一条记录，不能推断当前版本全部故障。',
        'matrixChainR24':select(m,'scope complete scanned distinctCandidates distinctSnapshots linkedPredrawRows linkedDeliveries completedDeliveries settledFeedback pending unproven independentFutureQuality formalSettlement'),
        'hypothesisCreditR31':select(h,'role naturalQuality registeredHypotheses supportedHypotheses pendingBindings formalEvidenceInherited newFailureResearchAdmission logicalBytes') | {'familyDevelopmentCreditRows':len(h['familyDevelopmentCredit'])},
        'checkpointRecoveryR335':select(r,'schemaReady observedTransitions states'),
        'checkpointGcR31':select(g,'LIVEBytes LIVECount receipts unlinkRetries verifiedHistoricalReleasedBytes') | {
            'lastActualCollection':select(g['lastActualCollection'],'state failureClass verifiedFilesThisSlice hashVerifiedBytesThisSlice actualReleasedBytesThisSlice localFileFailuresThisSlice')},
        'researchConsumptionR343':{'budgetExecutionWindows':windows}}


def review(path):
    with path.open('rb') as stream:
        require(hashlib.file_digest(stream,'sha256').hexdigest()==SHA, '仅支持原414检测包')
        with zipfile.ZipFile(stream) as z:
            data,report,diag=[json.loads(z.read(f+'.json')) for f in
                              ('R26_REPORT','R30_REPORT','UPGRADE_DIAGNOSIS')]
    s={row['sectionId']:row for row in data['sections']}
    require(len(data['sections'])==len(s),'章节重复')
    fair=s['FAIR_CAPABILITY_SERVICE']
    experiment=s['EXPERIMENT_LEDGER']
    runtime=s['R27_03_CONTINUOUS_RUNTIME']
    tasks,task_info=task_rows(runtime,fair,s['SLO_BUDGET'])
    needs=need_rows(diag['capabilityRepairR32']['capabilityNeedDiagnosticsR335']['needResults'])
    sections,section_info=section_rows(s,diag['r30Sections'])
    valid={f'{n:02d}.{k}' for n,limit in enumerate((3,4,3,3,3,3,2,2,2,2),1)
           for k in range(1,limit+1)}
    for table, i in [(tasks,-4),(tasks,-3),(needs,4),(sections,4)]:
        require(all(row[i] in valid for row in table[1:]),'分派编号')
    batches=ROOT/'batches.md'
    if batches.is_file():
        require(set(re.findall(r'^\|(\d\d\.\d)\|',batches.read_text('utf-8'),re.M))==valid,'工单编号变动')
    fair_rows=fair['metrics']
    stats={'范围':'414原包脱敏复算。主责、联验、修复和复测为计划。非零进度表示保留进度标记，不证明本版完成训练、有效消费或取得优势。',
           'tasks':task_info, 'needs':count(row[3] for row in needs[1:]), 'sections':section_info,
           'FAIR_CAPABILITY_SERVICE':{
               'status':fair['status'], 'mechanisms':len(fair_rows),
               'composition':count(x['kind'] for x in fair_rows),
               'states':count(x['state'] for x in fair_rows),
               'blocked':[x['mechanism'] for x in fair_rows if x['state']=='BLOCKED'],
               'lastProgressNonzero':[x['mechanism'] for x in fair_rows if x['last_progress']>0],
               'lastProgressZeroByKind':count(x['kind'] for x in fair_rows if x['last_progress']==0),
               'enabledButNeverRunRows':len(fair['metricResults']['enabledButNeverRun']['value']),
               'taskStates':count(t['status'] for t in fair['metricResults']['cpuMs']['value']),
               'metricStatus':{k:x['status'] for k,x in fair['metricResults'].items()},
               '说明':'40个机制、64项调度、47个任务并集为不同统计范围。调度切片有进展不代表对应机制已有可验收产物。'},
           'EXPERIMENT_LEDGER':{'status':experiment['status'],
               'campaignStates':count(x['status'] for x in experiment['metrics']),
               'metricStatus':{k:m['status'] for k,m in experiment['metricResults'].items()}},
           'lifecycleEvidenceR31':lifecycle_summary(report['lifecycleEvidenceR31'])}
    artifacts={'tasks.csv':encode(tasks),'needs.csv':encode(needs),'sections.csv':encode(sections),
               'delta.json':(json.dumps(stats,ensure_ascii=False,indent=2,sort_keys=True)+'\n').encode()}
    for name, content in artifacts.items():
        require(not re.search(rb'[a-fA-F0-9]{24,}|[0-9]{11,}|/workspace/|/storage/|/data/|watermark=|\r',content), '非公开字段或换行符 '+name)
    return artifacts


def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('report',type=Path,help='本次414检测ZIP')
    ap.add_argument('--out',type=Path,help='在新目录生成四份文件。缺省为与脚本旁四份文件逐字节比对')
    args=ap.parse_args()
    result=review(args.report)
    if args.out:
        args.out.mkdir(parents=True,exist_ok=False)
        for name, data in result.items():
            with (args.out/name).open('xb') as f:
                f.write(data)
    else:
        for name, data in result.items():
            require((ROOT/name).read_bytes()==data,'复算不一致 '+name)
    print('已生成' if args.out else '比对一致','任务47，需求8，章节45+9，R26子指标291。仅复算基线。')


if __name__=='__main__':
    try:
        main()
    except (OSError,KeyError,ValueError,zipfile.BadZipFile) as exc:
        sys.exit('核对失败 '+str(exc))
