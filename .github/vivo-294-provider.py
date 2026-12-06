"""Read the public provider status without exporting any request URL or response body."""
import hashlib
import http.client
import json
import os
from pathlib import Path
from urllib.parse import urlencode

facts=[]
credential=os.environ.get("DUOQU_API_KEY")
for host in ("api.duoqu.online","api1.duoqu.online"):
    fact={"host":host}
    facts.append(fact)
    if not credential:
        fact["result"]="BUILD_CREDENTIAL_UNAVAILABLE"
        continue
    conn=http.client.HTTPSConnection(host,timeout=10)
    try:
        query=urlencode({"code":"Binance1-PK10","limit":20,"key":credential})
        conn.request("GET","/data?"+query)
        response=conn.getresponse()
        data=response.read(524289)
        fact["http"]=response.status
        if len(data)>524288:
            fact["result"]="RESPONSE_SIZE_LIMIT"
            continue
        fact["bodySha256"]=hashlib.sha256(data).hexdigest()
        body=json.loads(data)
        if not isinstance(body,dict):
            fact["result"]="NON_OBJECT"
            continue
        parsed=body.get("data")
        fact["dataCount"]=len(parsed) if isinstance(parsed,list) else int(isinstance(parsed,dict))
        msg=" ".join(str(body.get(k,"")).lower()[:512] for k in ("info","msg","message","error","detail","reason"))
        fact["messageClass"]=[code for code,words in {
            "EXPIRED":("过期","到期","expire"), "INVALID_CREDENTIAL":("key错误","key无效","key不正确","无效的key","invalid key","密钥错误","密钥无效"),
            "UNAUTHORIZED":("未授权","权限","授权码","unauthoriz","forbidden"),"ACCOUNT_BALANCE":("余额","欠费","充值"),
            "REQUEST_LIMIT":("频繁","限流","次数","配额","rate limit","quota"),"IP_RESTRICTION":("ip限制","白名单","ip地址"),
            "PARAMETERS":("参数","parameter"),"GAME_UNAVAILABLE":("彩种","不存在","已关闭","维护","停售"),
            "NO_DATA":("无数据","暂无","没有数据","no data"),"SUCCESS":("success",),
        }.items() if any(w in msg for w in words)]
        for name in ("code","status","errno"):
            if type(body.get(name)) is int:
                fact[name]=body[name]
        fact["result"]="JSON_READBACK"
    except Exception as error:
        fact["result"]=type(error).__name__
    finally:
        conn.close()
out=Path(os.environ["RUNNER_TEMP"])/"engineering"/"provider-control.json"
out.write_text(json.dumps(facts,indent=2))
print(out.read_text())
