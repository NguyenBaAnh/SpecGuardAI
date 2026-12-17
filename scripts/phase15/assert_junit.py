"""Fail CI if JUnit reports are missing, have failures, or integration tests skipped."""
import glob,sys,xml.etree.ElementTree as ET
files=glob.glob("backend/target/surefire-reports/TEST-*.xml")
if not files: raise SystemExit("Missing JUnit reports")
totals={k:0 for k in ("tests","failures","errors","skipped")}
integration=False
for path in files:
    root=ET.parse(path).getroot()
    for k in totals: totals[k]+=int(root.attrib.get(k,0))
    if "BackendIntegrationTest" in path:
        integration=int(root.attrib["tests"])>=2 and int(root.attrib.get("skipped",0))==0
print(totals,"integration executed:",integration)
if not integration or totals["tests"]<1 or any(totals[k] for k in ("failures","errors","skipped")):
    sys.exit(1)
