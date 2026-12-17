import json, difflib, uuid
from pathlib import Path
ROOT=Path(__file__).parent
# family, count, correct expression, faulty expression, input, expected, risk, specification
families=[('logic',50,'x * 2 + K','x * 2 - K',3,'6+K','HIGH','Return twice x plus K.'),('boundary',50,'x <= K ? 1 : 0','x < K ? 1 : 0','K',1,'MEDIUM','Accept values up to and including K.'),('exception',40,'x == 0 ? 0 : K / x','K / x',0,0,'HIGH','Return zero when divisor is zero.'),('contract',40,'Math.max(x, K)','Math.min(x, K)','K+1','K+1','HIGH','Result must be at least K and at least x.'),('security',30,'x == K ? 1 : 0','x >= K ? 1 : 0','K+1',0,'CRITICAL','Authorize only the exact role identifier K; illustrative authorization model.'),('integrity',30,'Math.max(0, x - K)','x - K','K-1',0,'HIGH','Remaining quantity must never be negative.'),('regression',30,'x + K','x + K + 1',2,'K+2','MEDIUM','Preserve the existing offset K.'),('clean',30,'x + K','K + x',2,'K+2','LOW','Return x plus K; equivalent refactoring.')]
def val(v,k):
 if isinstance(v,int):return v
 return {'K':k,'K+1':k+1,'K-1':k-1,'6+K':6+k,'K+2':k+2}[v]
rows=[]
for family,n,good,bad,inp,exp,risk,spec in families:
 for k in range(1,n+1):
  cid=f'{family}-{k:03d}'; name='Case'+str(len(rows)+1); path=('src/main/java/security/' if family=='security' else 'src/main/java/')+name+'.java'
  def code(expr):return f'public class {name} {{\n    public static int evaluate(int x) {{\n        return {expr.replace("K",str(k))};\n    }}\n}}\n'
  base,head=code(good),code(bad); patch=''.join(difflib.unified_diff(base.splitlines(True),head.splitlines(True),fromfile='a/'+path,tofile='b/'+path)); criterion=str(uuid.uuid5(uuid.NAMESPACE_URL,cid)); x,y=val(inp,k),val(exp,k)
  rows.append(dict(id=cid,family=family,origin='synthetic',split='test' if k>n//5 else 'development',path=path,class_name=name,base=base,head=head,patch=patch,criterion_id=criterion,specification=spec.replace('K',str(k)),input=x,expected=y,risk_label=risk,has_fault=family!='clean',compliance='SATISFIED' if family=='clean' else 'NOT_SATISFIED',fault_line=None if family=='clean' else 3,additions=1,deletions=1,complete=True,changed_test=False))
(ROOT/'dataset/cases.jsonl').write_text(''.join(json.dumps(r)+'\n' for r in rows),encoding='utf-8')
print(len(rows),'cases generated')
