"""Static, private-data-free review page. Reads only the aggregated exhibits."""
import json,html
from pathlib import Path as P
D=P(__file__).resolve().parents[1]
def read(k):return json.loads((D/'audit'/(k+'.json')).read_bytes())
e=html.escape
v=read('replay');c=read('compare');l=read('lab');s=read('slice');a=l['readoutExperiment']
def pct(h,n):return f'{100*h/n:.2f}%'
def ratio(h,n):return f'{h}/{n} · {pct(h,n)}'
def table(headers,rows):
 print('<div class=scroll><table><thead><tr>'+''.join('<th>'+i+'</th>' for i in headers.split('|'))+'</tr></thead><tbody>')
 for r in rows:print('<tr>'+''.join('<td>'+str(k)+'</td>' for k in r)+'</tr>')
 print('</tbody></table></div>')
def card(name,value,caption):print(f'<div class=card>{name}<b>{value}</b><small>{caption}</small></div>')
def bar(h,n):
 return f'<div class=bar><span style="width:{100*h/n:.4f}%"></span></div>'
print("""<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>STARCORE 21 旧算法与代际复核</title>
<style>
*{box-sizing:border-box}body{font:16px/1.65 system-ui,sans-serif;background:#f4f5f3;color:#193441;margin:0}main,header>div{max-width:1080px;margin:auto;padding:20px}header{background:#0d3440;color:white;border-top:6px solid #d4ad61}h1{font-size:clamp(23px,4vw,35px);margin:7px 0}h2{font-size:21px;margin:1.7em 0 .3em}p{margin:.4em 0 1em}a{color:#046357}header a,header small{color:#c9eae3}nav{display:flex;gap:14px;flex-wrap:wrap}section{display:grid;grid-template-columns:repeat(auto-fit,minmax(195px,1fr));gap:10px}small{color:#526871}.card,.scroll,details{border-radius:10px;background:white;border:1px solid #d9e1df;padding:15px;min-width:0}.card b{display:block;font-size:25px;color:#0a6a5e}.scroll{overflow:auto;margin:10px 0 16px}table{border-collapse:collapse;width:100%;font-size:14px;white-space:nowrap;font-variant-numeric:tabular-nums}th,td{text-align:right;padding:7px 9px;border-bottom:1px solid #e3ece9}th{background:#edf4f2}td:first-child,th:first-child{text-align:left}.bar{min-width:110px;height:10px;background:#e3ece9;border-radius:2px}.bar span{height:10px;background:#117b6a;display:block}.tip{border-left:4px solid #c49537;padding:11px 15px;background:#fff3d6}details{margin:7px 0}summary{cursor:pointer;font-weight:600}input{padding:10px;font:inherit;width:100%;border:1px solid #92ada6;border-radius:6px}
</style><header><div><small>STARCORE　/　R34.4　/　修订 21　·　2026-12-12</small><h1>旧算法的高分能否延续</h1><p>七份仓库报告与现场 294 核账　·　旧源码虚拟机历史重放　·　不含正式出手</p>
<nav><a href="#legacy">旧算法</a><a href="#window">历史窗口</a><a href="#evolution">亲子对照</a><a href="#tasks">施工卡</a><a href="../STARCORE_R34_4_FIELD294_REV20/INDEX.html">前版图表</a></nav></div></header><main><section>""")
q=c['shadow']['uniqueSettled'];card('跨报影子',pct(q['hits'],q['n']),f"{q['hits']} 中 / {q['n']} 笔已结")
card('后报 153 条算法',str(v['later']['uniqueTraces'])+' 条轨迹','按同一批 4210 次完整动作去重')
card('五个旧高分对象',pct(v['elite'][0]['hits'],4210),'五条在本次研究中完全同轨')
card('新增有效证书','0','没有可计算的正式胜率')
print('</section><h2 id="legacy">旧档快照与后续重放</h2><p>按旧表行号关联这五条程序。后报是相同身份的另一份累计账，历史复盘用相同日历比较。三个分母不可相加。</p>')
table('旧档行号|原汇总|后报汇总|复盘|同一时点全动作恒分',[(t['row'],ratio(*t['original']),ratio(*v['later']['scorecards'][t['newerRow']-1]['archived']),ratio(t['hits'],4210),str(t['flatScans'])+' / 4210')for t in v['elite']])
print('<p class="tip">同一时点上，五个程序各自给 1200 个备选动作相同的原始分数，公共分差和枚举顺序仍可选出一个动作。关闭学习更新，没有一次改变选择。</p><nav><a href="slice/NOTES.md">寄存器证据</a><a href="replay/NOTES.md">原 VM 复测</a><a href="legacy/NOTES.md">退役与保留</a></nav>')
print('<h2 id="window">历史窗口为何越过 34%</h2><p>最后两报的旧冠军没有新增动作，移出 59 条中有 14 条命中。影子表同期仍有新增，两个口径须分开。</p>')
table('报告|影子已结|跨报新增已结|影子移出|旧冠军命中及样本|冠军移出',[(x['input'],ratio(x['shadow']['hits'],x['shadow']['n']),x['newSettled']['n'],x['left']['n'],ratio(x['R82']['hits'],x['R82']['n']),x['R82left']['n'])for x in c['reports']])
print('<h2 id="evolution">有直接父标识的 105 对</h2><p>只用后报中能关联父标识的记录；另 48 条没有在表内配对。条形宽度为总数的比例。</p>')
z=v['later']['pairedSummary']
table('表现|对数|占比|0–100%',[(label,z[key],pct(z[key],105),bar(z[key],105))for key,label in [('ahead','子代命中较多'),('behind','子代命中较少'),('same','动作完全一样'),('tied','动作不同，同命中数')]])
print('<h2>生成方法对照</h2><p>左侧按原方法分组，命中较多仅比较各自亲本的总命中。原程序摘要、可区分动作和独立优势为不同层次。</p>')
table('方法|总数|轨迹|全程恒分|胜过各亲本|达到 34%',[(k,x['n'],x['behaviours'],x['flatAll'],x['gainEachParent'] if k!='新建种子' else '无亲本',x['atLeast34'])for k,x in [('原变异',l['mutants']),('原交叉',l['groups']['CROSS']),('新建种子',l['groups']['SEED'])]])
print('<section>');card('另做读出试验',str(a['operators'])+' 种公式','15 个输入轴组合，共 30 条候选');card('开启更新后更多命中',str(a['ahead'])+' 条','13 条较少，1 条持平');card('全部五段胜静态对照',str(a['aheadAllFive'])+' 条','两条均未达到 34%');card('试验中最高',pct(a['bestHits'],4210),str(a['bestHits'])+' / 4210 · 探索结果')
print('</section><p><a href="lab/NOTES.md">实验方法与限制</a> · <a href="PROTOCOL.md">质量与替换规则</a></p>')
print('<h2 id="tasks">十批追加清单</h2><input aria-label="搜索施工卡" placeholder="搜索卡号、批号、机制或反例" oninput="choose(this.value)"><p id="count">31 张卡</p>')
for k,x in read('work21').items():
 links=' · '.join('<a href="'+f+'">'+f.split('/')[0]+'</a>'for f in x['sources'])
 print(f"""<details><summary>{x['wave']} · {k}　{e(x['change'])}</summary><p><b>验收　</b>{e(x['proof'])}</p>{links}</details>""")
print("""<p><a href="README.md">总入口</a>　<a href="EXECUTE.md">施工指令</a>　<a href="VERIFICATION.md">复验方法</a></p></main>
<script>function choose(q){let n=0;for(const item of document.querySelectorAll('details')){item.hidden=!item.textContent.toLowerCase().includes(q.trim().toLowerCase());n+=!item.hidden}document.getElementById('count').textContent=n+' 张卡'}</script></html>""")
