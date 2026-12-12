#!/usr/bin/env python3
"""Render a static, offline, searchable report-to-repair catalogue. No outside requests."""
from pathlib import Path as P
import json,html,sys
root=P(__file__).resolve().parents[1]
d=json.loads((root/'audit/registry.json').read_text())
e=lambda v:html.escape(str(v) if v is not None else '未提供')
def text(v):
 if isinstance(v,dict):return ''.join('<b>'+e(k)+'</b> '+text(i)+'<br>' for k,i in v.items())
 if isinstance(v,list):return ' · '.join(text(i) for i in v) or '无'
 return e(v)
groups=['检查','指标','分项','规则','能力需求','来源','库表','施工卡']
names='checks metrics nested rules needs sources tables'.split()
def view(i):
 i=dict(i)
 if 'table' in i:return i['table'],i['scope'],i
 if 'sourceId'in i:return i['sourceId'],i['state'],i
 if 'check'in i:return i['check']+'　'+i['key'],i['state'],i
 if 'health'in i:return i['id']+' '+i['title'],i['health']+' / '+i['execution_state'],dict(i,registry=d['registry'])
 if 'evaluation'in i:return i['id']+'　'+i['name'],i['evaluation'],i
 if 'conclusion'in i:return i['id']+'　'+i['conclusion'],i['status'],i
 return i['key']+'　'+i['title'],i['classification'],i
rows=[]
for k,m in zip(groups,names):
 for obj in d[m]:
  title,stat,body=view(obj)
  owner=obj.get('owner')
  if k=='库表':owner='A25'
  if k=='来源':owner='A02' if stat=='SOURCE_UNAVAILABLE' else 'A03'
  rows.append([k,title,stat,owner,body])
extras=json.loads((root/'audit/work18.json').read_text())
for k,c in d['repairs'].items():
 h=c['title'] if k!='A04' else '诊断快照、重复报告与存储预算'
 rows.append(['施工卡',k+'　'+h,c['wave'],k,{'本轮修改':extras[k]['change'],'本轮反测':extras[k]['acceptance'],'原施工卡':c}])
docs=['','reads','writer','timeline','timeline','../STARCORE_R34_4_FIELD294_REV17/history','research','ability','chart','../STARCORE_R34_4_FIELD294_REV17/stats','gates']
print('''<!doctype html><html lang=zh-CN><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>STARCORE · 294 现场证据与施工索引</title><style>
*{box-sizing:border-box}body{margin:0;background:#f3f6f9;color:#18364b;font:16px/1.65 system-ui,sans-serif}header{background:#102f43;color:#fff;padding:24px 6%}main{width:min(94%,1030px);margin:auto}h1{font-size:1.55rem;margin:.25em 0}header a{color:#8aeee4}a{color:#03676a}p{margin:8px 0}nav{padding:12px 0;display:flex;gap:7px;flex-wrap:wrap;background:#f3f6f9;position:sticky;top:0}input,select{font:inherit;padding:9px;border:1px solid #aabec9;border-radius:6px;min-width:0;max-width:100%}input{flex:auto}summary{cursor:pointer;padding:13px;font-weight:600}details{border:1px solid #dce5ea;background:white;margin:6px 0;border-radius:6px;overflow-wrap:anywhere}small{display:block;font:500 13px/1.5 system-ui;color:#50647a}article{border-top:1px solid #dce5ea;padding:12px 15px}b{color:#286070}strong{color:#ae4014}#count{align-self:center;padding:0 4px}a{margin-right:.6em}details:target{border-color:#097d81}footer{padding:22px}
</style><header>STARCORE　/　R34.4　/　修订 18<h1>294 现场证据与施工索引</h1>
96 项中执行 85 项，读取失败 11 项。44 个指标中 37 个缺少所需来源。未签收整机。<br>
<a href="README.md">复核结论</a><a href="STATUS.md">施工与反测</a><a href="EXECUTE.md">执行指令</a><a href="../STARCORE_R34_4_FIELD294_REV17/INDEX.html">候选补丁索引</a></header><main>
<p>点开一项可查看原状态、证据和责任卡。选择“施工卡”可查原文件及修改要求。原卡保留历史描述，本轮更正看专项说明。表的责任卡指复核入口。缺样本不能判为零，目录行数不能证明业务生效。</p>
<p>line296、line17 是 ReportCheckRegistryCP12 派发位置。declared 是报告声明来源。affected 是现场影响，contract 是潜在影响。legacy 是原报告建议，owner 是当前主责。</p>
<nav><input id=q type=search placeholder="搜索编号、表名、状态或文件"><select id=type><option value="">全部类型</option>''')
for g in groups:print('<option>'+g+'</option>')
print('</select><select id=wave><option value="">全部批次</option>'+''.join('<option>W%02d</option>'%n for n in range(1,11))+'</select><span id=count></span></nav>')
for j,(group,title,stat,owner,obj) in enumerate(rows):
 c=d['repairs'][owner];w=c['wave']
 code=owner if group=='施工卡' else 'r'+str(j)
 warn=stat.startswith(('FAIL','BLOCK','WARN','SOURCE_UN','UNKNOWN')) or 'READ_ERROR'in stat
 print('<details id="%s" data-type="%s" data-wave="%s"><summary><small>%s　%s / %s　%s</small>%s</summary><article>'%(code,group,w,group,w,owner,'<strong>'+e(stat)+'</strong>' if warn else e(stat),e(title)))
 if group!='施工卡':print('<a href="#'+owner+'">查看 '+owner+' 的文件和修改要求</a>')
 print('<a href="'+docs[int(w[1:])]+'/NOTES.md">批次专项</a><a href="STATUS.md">本轮更正</a>')
 if obj.get('read'):print('<a href="#A02">读取恢复 A02</a>')
 print('<p>'+text(obj)+'</p></article></details>')
print(r'''<footer>原件限定为 294。296 与候选只做源码和主机验证，未据此认定现场运行。</footer></main>
<script>
const items=Array.from(document.querySelectorAll('details')),q=document.getElementById('q'),typeBox=document.getElementById('type'),wave=document.getElementById('wave');
const words=items.map(x=>x.textContent.toLowerCase());
function filter(){let k=0;const terms=q.value.trim().toLowerCase().split(/\s+/);items.forEach((x,j)=>{x.hidden=!!((typeBox.value&&x.dataset.type!==typeBox.value)||(wave.value&&x.dataset.wave!==wave.value)||!terms.every(t=>words[j].includes(t)));if(!x.hidden)k++});document.getElementById('count').textContent=k+' / '+items.length}
for(const el of [typeBox,q,wave])el.addEventListener('input',filter);
function openCard(){const d=document.getElementById(location.hash.slice(1));if(d&&d.tagName==='DETAILS'){typeBox.value=q.value=wave.value='';filter();d.open=true;d.scrollIntoView({block:'center'})}}
window.addEventListener('hashchange',openCard);document.addEventListener('click',e=>{if(e.target.tagName==='A'&&e.target.getAttribute('href')===location.hash)setTimeout(openCard,0)});filter();openCard()
</script></html>''')
