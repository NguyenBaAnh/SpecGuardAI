import json,tempfile,subprocess
from pathlib import Path
R=Path(__file__).parent; rows=[json.loads(l) for l in (R/'dataset/cases.jsonl').read_text().splitlines()]
with tempfile.TemporaryDirectory() as d:
 p=Path(d); report={}
 for side in ['base','head']:
  for r in rows:(p/(r['class_name']+'.java')).write_text(r[side])
  lines=['public class Verify { public static void main(String[] args) {']
  for r in rows:lines.append('try { System.out.println("'+r['id']+'="+('+r['class_name']+'.evaluate('+str(r['input'])+')=='+str(r['expected'])+')); } catch(Exception e){System.out.println("'+r['id']+'=false");}')
  (p/'Verify.java').write_text('\n'.join(lines+['}}']));subprocess.run(['javac','-d',d,*map(str,p.glob('*.java'))],check=True);out=subprocess.check_output(['java','-cp',d,'Verify'],text=True);report[side]=dict(l.split('=') for l in out.splitlines())
 result={'cases':len(rows),'base_pass':sum(report['base'][r['id']]=='true' for r in rows),'head_expected_behavior':sum((report['head'][r['id']]=='false')==r['has_fault'] for r in rows)}
 (R/'results/oracle_validation.json').write_text(json.dumps(result,indent=2));print(result);assert result['base_pass']==result['head_expected_behavior']==len(rows)
