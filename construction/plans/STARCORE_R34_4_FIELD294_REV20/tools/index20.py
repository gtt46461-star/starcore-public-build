"""Generate the offline review dashboard from aggregate files only."""
from pathlib import Path as P
import json,html
D=P(__file__).resolve().parents[1]
def j(key):return json.loads((D/'audit'/(key+'.json')).read_bytes())
def pct(x):return f'{x*100:.2f}%'
def e(s):return html.escape(str(s))
d=j('experiments');sig=j('signal');q=j('queue');assets=j('screen')['development']
names=dict(product='概率组合',hidden='单隐层',linear='线性',local_count='局部计数',waiting_time='等待间隔',value_transition='条件转移',prior_best='上段择优',source_position='来源位置')
print("""<!doctype html><html lang=zh-CN><meta charset=utf-8><meta name=viewport content="width=device-width, initial-scale=1"><title>STARCORE · 修订20复核</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f4f5f3;color:#172d36;font:16px/1.65 system-ui,sans-serif}main,header>div{max-width:1080px;margin:auto;padding:22px}header{background:#092f38;color:#f6fbfa;border-top:6px solid #c6a055}header small{letter-spacing:.1em;color:#a8d6ca}h1{font-size:clamp(23px,5vw,36px);margin:9px 0}h2{font-size:21px;margin:1.6em 0 .4em}p{margin:.5em 0 1em}a{color:#03685b}header a{color:#c1eee0}section,details,.card{background:white;padding:17px;border:1px solid #dbe4e3;border-radius:12px}section{overflow:auto}section h2{margin:0 0 6px}.group{display:grid;grid-template-columns:repeat(auto-fit,minmax(202px,1fr));gap:10px}.card b{display:block;font-size:26px;color:#065d58}small{font-size:13px;color:#4a6265}.warn{background:#fff5db;border-left:4px solid #c49238;padding:10px 15px}table{border-collapse:collapse;width:100%;font-size:14px;font-variant-numeric:tabular-nums;white-space:nowrap}th,td{padding:8px 10px;text-align:right;border-bottom:1px solid #e4ebeb}th{color:#385458;background:#f1f6f4}th:first-child,td:first-child{text-align:left}.bar{display:inline-block;width:130px;background:#e1eeeb;height:9px;margin-right:10px;vertical-align:middle}.bar i{display:block;height:100%;background:#148077}details{margin:8px 0}summary{cursor:pointer;font-weight:600}input{font:inherit;padding:10px;width:100%;border-radius:8px;border:1px solid #8fa5a3}nav{display:flex;flex-wrap:wrap;gap:12px}button{margin:0 6px 8px 0;padding:7px 13px;border:1px solid #467b76;border-radius:5px;background:white;color:#175750;cursor:pointer}button[aria-pressed=true]{background:#135a54;color:white}
</style><header><div><small>STARCORE　/　R34.4　/　修订 20　·　2026-12-12</small><h1>胜率、稳定性和资产数量复核</h1><p>现场导出 294　·　源码基线 296　·　主机研究与隔离候选</p><nav><a href="#walk">历史复盘</a><a href="#quantity">产量</a><a href="#work">31 张施工卡</a><a href="../STARCORE_R34_4_FIELD294_REV19/INDEX.html">上一轮报告检索</a><a href="EXECUTE.md">施工指令</a></nav></div></header><main><div class=group>""")
sh=sig['shadow']['settled']
for name,val,sub in [('旧版已结影子',pct(sh['rate']),f"{sh['hits']} / {sh['n']}，混合 17 版"),('旧分数区分力',f"{sig['score_diagnostic']['all']['descriptive_auc']:.4f}",'AUC 为 0.5 时没有排序优势'),('历史达到 34%',str(assets['independentChecks']['rate34'])+' / 24','五段全部胜过对照也为零'),('正式已结胜率','暂无分母','没有可核验的正式已结出手')]:
 print(f'<div class=card>{name}<b>{val}</b><small>{sub}</small></div>')
print('<p class=warn style="grid-column:1/-1">各部分数据有重叠。受控试验、历史回放和独立未来须分账。这里没有新增已认证资产。</p></div>')
print('<section><h2>旧影子按时间四等分</h2><table><tr><th>每段 1020 条</th><th>命中</th><th>命中率 · 图宽 0–50%</th><th>分数 AUC</th><th>段内最长未中</th></tr>')
def bar(p):return f'<span class=bar><i style="width:{p*200:.2f}%"></i></span>{pct(p)}'
for i,(a,b) in enumerate(zip(sig['shadow']['time_quarters'],sig['score_diagnostic']['quarters']),1):
 print(f"<tr><td>第 {i} 段</td><td>{a['hits']}</td><td>{bar(a['rate'])}</td><td>{b['descriptive_auc']:.4f}</td><td>{b['longest_miss_run']}</td></tr>")
print('</table><p>命中率先升后降。旧冠军的 1192 条已结动作与同期影子重合，不能另计。</p><a href="signal/NOTES.md">逐笔复核方法</a>　<a href="causes/NOTES.md">报告归因与误差</a></section>')
print('<h2 id=walk>五段向前复盘</h2><p>后 2500 期中，1294 期可用。每行用相同机会上的哈希对照。各档以先前校准段定切点，实际覆盖可因并列分数偏离目标。</p>')
for k,n in [('all','全部'),('100','全覆盖'),('30','30% 切点'),('15','15% 切点')]:print(f'<button aria-pressed="{str(k=="all").lower()}" onclick="choose(this,\'{k}\')">{n}</button>')
print('<section><table><thead><tr><th>政策 / 切点</th><th>命中 / 动作</th><th>命中率 · 图宽 0–50%</th><th>对照命中</th><th>日历覆盖</th><th>胜出段</th><th>最长未中</th></tr></thead><tbody>')
for t in ('100','30','15'):
 for key,label in names.items():
  z=d['scorecards'][key+'@'+t]
  print(f"""<tr data-t="{t}"><td>{label} · {t}%</td><td>{z['hits']} / {z['n']}</td><td>{bar(z['rate'])}</td><td>{z['control']}</td><td>{pct(z['calendarFraction'])}</td><td>{z['beatsControlBlocks']} / 5</td><td>{z['longestLoss']}</td></tr>""")
print('</tbody></table></section><p><a href="experiments/NOTES.md">算法和切片</a>　<a href="audit/experiments.json">逐段审计数</a>　<a href="screen/NOTES.md">误报与试验预算</a></p>')
print('<h2 id=quantity>开放队列的受控试验</h2><div class=group>')
for k,title in [('SAME_STRUCTURE','结构相同'),('FLAT_OR_INVALID','恒定或无效'),('SAME_PROBE','探针相同'),('QUEUED','进入研究队列')]:
 print(f'<div class=card>{title}<b>{q["outcomes"][k]}</b><small>共 {q["attempts"]} 次组合尝试</small></div>')
print('</div><p>该原型未连接手机训练。这里的研究队列与上面的 24 种配置为两项独立实验。<a href="queue/NOTES.md">队列验收</a></p>')
print('<h2 id=work>10 批施工与验收</h2><input aria-label="搜索施工卡" oninput="findCard(this.value)" placeholder="输入批号、卡号、矩阵、资格、图表等"><p id=count>31 张卡</p>')
for k,x in j('work20').items():
 links=' · '.join('<a href="'+f+'">'+f.split('/')[0]+'</a>'for f in x['sources'])
 print(f"""<details><summary>{x['wave']} · {k}　{e(x['change'])}</summary><p><b>通过条件　</b>{e(x['proof'])}</p>{links}</details>""")
print("""<p><a href="README.md">总入口</a>　<a href="VERIFICATION.md">复算方法</a>　<a href="STATUS.md">完整清单</a></p></main>
<script>function findCard(q){let n=0;for(const x of document.querySelectorAll('details')){x.hidden=!x.textContent.toLowerCase().includes(q.trim().toLowerCase());n+=!x.hidden}document.getElementById('count').textContent=n+' 张卡'}
function choose(b,v){for(const x of document.querySelectorAll('tr[data-t]'))x.hidden=v!='all'&&x.dataset.t!=v;for(const x of document.querySelectorAll('button'))x.setAttribute('aria-pressed',x===b?'true':'false')}</script></html>""")
