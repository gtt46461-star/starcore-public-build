"""Compare date and latest responses from the two original, authenticated providers."""
import datetime as dt
import hashlib
import http.client
import json
import os
from pathlib import Path
from urllib.parse import urlencode
import re
import time

utc=dt.timezone.utc
now=dt.datetime.now(utc)
day=now.astimezone(dt.timezone(dt.timedelta(hours=8))).date().isoformat()
evidence=[]
for host in ("api.duoqu.online","api1.duoqu.online"):
    for mode,params in (("latest5",{"limit":5}),("revalidate5",{"limit":5}),("latest20",{"limit":20}),("today",{"date":day})):
        fact={"host":host,"mode":mode,"observedAt":dt.datetime.now(utc).isoformat()}
        evidence.append(fact)
        connection=http.client.HTTPSConnection(host,timeout=12)
        try:
            q=urlencode({"code":"Binance1-PK10",**params,"key":os.environ["DUOQU_API_KEY"]})
            headers={"Cache-Control":"no-cache","Pragma":"no-cache"} if mode=="revalidate5" else {}
            connection.request("GET","/data?"+q,headers=headers)
            response=connection.getresponse()
            fact.update(http=response.status,serverDate=response.getheader("Date"))
            data=response.read(4200001)
            if len(data)>4200000:
                raise ValueError("bounded response size")
            fact["sha256"]=hashlib.sha256(data).hexdigest()
            raw=json.loads(data)
            rows=raw.get("data",[])
            if isinstance(rows,dict):
                rows=[rows]
            safe=[]
            for row in rows if isinstance(rows,list) else []:
                if not isinstance(row,dict):continue
                stamp=str(row.get("openTime",""))
                issue=str(row.get("betNo",row.get("issue","")))
                if re.fullmatch(r"[0-9TZ+.: /-]{6,40}",stamp) and re.fullmatch(r"[0-9]{5,24}",issue):
                    safe.append((issue,stamp))
            fact.update(rowCount=len(rows),clockCount=len(safe),newest=max(safe,default=None),oldest=min(safe,default=None))
        except Exception as error:
            fact["error"]=type(error).__name__
        finally:
            connection.close()
        time.sleep(1)
f=Path(os.environ["RUNNER_TEMP"])/"provider-clocks.json"
f.write_text(json.dumps(evidence,indent=2))
print(f.read_text())
