"""Black-box smoke test for a running local stack. No external API calls.
Default is read-only. --write creates a uniquely named synthetic user account.
Only run --write against your own test instance; it leaves the test account.
"""
import argparse, json, http.cookiejar, secrets, urllib.request, urllib.error, urllib.parse, sys
from datetime import datetime, timezone
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument("--base",default="http://localhost:5173")
p.add_argument("--write",action="store_true")
p.add_argument("--report",default="test-results/http-smoke.json")
args=p.parse_args()
origin=args.base.rstrip("/")
parsed=urllib.parse.urlparse(origin)
if parsed.scheme not in ("http","https") or parsed.hostname not in ("localhost","127.0.0.1","::1"):
    p.error("Only local test instances are supported")
jar=http.cookiejar.CookieJar()
client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
rows=[]
def request(method,path,body=None,headers=None):
    h={"Accept":"application/json, text/html", **(headers or {})}
    payload=None
    if body is not None:
        h["Content-Type"]="application/json"; payload=json.dumps(body).encode()
    req=urllib.request.Request(origin+path, data=payload, headers=h, method=method)
    try:
        with client.open(req,timeout=15) as r: return r.status,r.headers,r.read(1024*1024)
    except urllib.error.HTTPError as r:
        return r.code,r.headers,r.read(1024*1024)
def check(name, fn):
    try:
        fn()
        rows.append({"id":name,"status":"PASS"})
        print("PASS",name)
    except Exception as e:
        # Do not print request body, cookie or response contents.
        rows.append({"id":name,"status":"FAIL","reason":str(e) if isinstance(e,AssertionError) else type(e).__name__})
        print("FAIL",name)
def expect(method,path,code,body=None,headers=None):
    result=request(method,path,body,headers)
    assert result[0]==code, f"Expected HTTP {code}; got {result[0]}"
    return result
def health():
    _,_,b=expect("GET","/health",200)
    data=json.loads(b)
    assert data["status"]=="UP","Health status not UP"
    assert data.get("version")=="0.15.0","Unexpected backend version; rebuild Phase15"
def security_headers():
    _,h,_=expect("GET","/",200)
    for k in ["Content-Security-Policy","X-Frame-Options","X-Content-Type-Options","Referrer-Policy"]:
        assert h.get(k),f"Missing {k}"
    assert "frame-ancestors 'none'" in h["Content-Security-Policy"],"Frame policy missing"
check("HTTP-01-health",health)
check("HTTP-02-proxy-security-headers",security_headers)
check("HTTP-03-anonymous",lambda:expect("GET","/api/v1/projects",401))
check("HTTP-04-invalid-jwt",lambda:expect("GET","/api/v1/projects",401,headers={"Authorization":"Bearer malformed"}))
def cors():
    status,h,_=request("OPTIONS","/api/v1/projects",headers={"Origin":"https://untrusted.example","Access-Control-Request-Method":"GET"})
    assert status==403 or (status<400 and h.get("Access-Control-Allow-Origin") not in ("*","https://untrusted.example")),"Untrusted CORS allowed"
check("HTTP-05-cross-origin-denied",cors)
def validation():
    expect("POST","/api/v1/auth/register",422,{"email":"invalid","fullName":"Bad","password":"short"})
if args.write:
    email="qa-"+secrets.token_hex(8)+"@example.test"; password=secrets.token_hex(24)
    creds={"email":email,"password":password}
    check("HTTP-06-invalid-registration",validation)
    check("HTTP-07-register",lambda:expect("POST","/api/v1/auth/register",201,{**creds,"fullName":"Phase 15 QA"}))
    check("HTTP-08-wrong-password",lambda:expect("POST","/api/v1/auth/login",401,{"email":email,"password":"WrongPasswordFixture!"}))
    state={}
    def login():
        _,h,b=expect("POST","/api/v1/auth/login",200,creds)
        state["auth"]={"Authorization":"Bearer "+json.loads(b)["accessToken"]}
        cookies=h.get_all("Set-Cookie") or []
        assert any(c.startswith("sg_refresh=") and "HttpOnly" in c and "SameSite=Strict" in c for c in cookies),"Refresh cookie flags missing"
        assert any(c.startswith("sg_csrf=") and "HttpOnly" not in c for c in cookies),"CSRF cookie missing"
        assert "no-store" in h.get("Cache-Control",""),"Login response cacheable"
    check("HTTP-09-login-and-cookies",login)
    check("HTTP-10-admin-denied",lambda:expect("GET","/api/v1/admin/users",403,headers=state["auth"]))
    check("HTTP-11-project-create-denied",lambda:expect("POST","/api/v1/projects",403,{"name":"Forbidden"},state["auth"]))
    def profile():
        _,_,b=expect("GET","/api/v1/auth/me",200,headers=state["auth"])
        assert not any(k in json.loads(b) for k in ["passwordHash","password_hash","secretRef"]),"Sensitive field returned"
    check("HTTP-12-profile-no-secret",profile)
    check("HTTP-13-csrf-missing",lambda:expect("POST","/api/v1/auth/refresh",403))
    check("HTTP-14-csrf-forged",lambda:expect("POST","/api/v1/auth/refresh",403,headers={"X-CSRF-Token":"forged"}))
    def logout():
        proof=next(c.value for c in jar if c.name=="sg_csrf")
        expect("POST","/api/v1/auth/logout",204,headers={"X-CSRF-Token":proof})
        expect("GET","/api/v1/auth/me",401,headers=state["auth"])
    check("HTTP-15-logout-revokes-token",logout)
report={"date_utc":datetime.now(timezone.utc).isoformat(),"mode":"write" if args.write else "read-only","results":rows,
        "passed":sum(x["status"]=="PASS" for x in rows),"failed":sum(x["status"]=="FAIL" for x in rows)}
dest=Path(args.report);dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(json.dumps(report,indent=2),encoding="utf-8")
print(f"PASS={report['passed']} FAIL={report['failed']}")
sys.exit(1 if report["failed"] else 0)
