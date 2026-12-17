"""Release gate: fail closed on malformed reports and fixable HIGH/CRITICAL CVEs."""
import json,sys
if len(sys.argv)<2:raise SystemExit("Provide scan JSON files")
blocked=0
for path in sys.argv[1:]:
    doc=json.load(open(path,encoding="utf-8"))
    if not isinstance(doc.get("Results"),list) or not doc["Results"]:raise SystemExit("Missing scan Results: "+path)
    found=unfixed=0
    for result in doc["Results"]:
        for v in result.get("Vulnerabilities") or []:
            if v.get("Severity") not in ("HIGH","CRITICAL"):continue
            if v.get("FixedVersion"):found+=1
            else:unfixed+=1
    print(path, "fixable HIGH/CRITICAL:",found,"unfixed HIGH/CRITICAL:",unfixed)
    blocked+=found
if blocked:raise SystemExit("Release blocked: address fixable high/critical findings.")
