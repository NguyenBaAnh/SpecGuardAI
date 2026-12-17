"""Validate required deploy settings without echoing secrets; no deployment."""
from pathlib import Path
from urllib.parse import urlsplit
import base64
values={}
for line in Path(".env.deploy").read_text(encoding="utf-8-sig").splitlines():
    if not line.strip() or line.lstrip().startswith("#"):continue
    if "=" not in line: raise SystemExit("Invalid env line")
    k,v=line.split("=",1);values[k.strip()]=v.strip()
def require(condition, name):
    if not condition:raise SystemExit("Invalid or missing "+name)
origin=urlsplit(values.get("DEPLOY_ORIGIN",""))
require(origin.scheme=="https" and bool(origin.hostname) and not origin.path and not origin.query and not origin.fragment and not origin.username,"DEPLOY_ORIGIN")
for k in ("DATABASE_PASSWORD","RABBIT_PASSWORD","BOOTSTRAP_ADMIN_PASSWORD"):
    require(len(values.get(k,""))>=12,k)
for k in ("JWT_SECRET","SECRET_ENCRYPTION_KEY"):
    try:b=base64.b64decode(values.get(k,""),validate=True)
    except Exception:b=b""
    require(len(b)==32 and len(set(b))>1,k)
for k in ("BACKEND_IMAGE","FRONTEND_IMAGE"):
    require(values.get(k,"").startswith("ghcr.io/") and "your-org/" not in values[k] and not values[k].endswith(":latest"),k)
print("Deployment env passes required-field checks. HTTPS gateway still needs verification.")
