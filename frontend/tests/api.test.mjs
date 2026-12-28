import {test} from 'node:test';
import assert from 'node:assert/strict';
import {mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {spawnSync} from 'node:child_process';
import {createRequire} from 'node:module';
const temp=mkdtempSync(join(tmpdir(),'specguard-ui-'));
const compile=spawnSync(process.execPath,[createRequire(import.meta.url).resolve('typescript/bin/tsc'),'--strict','--target','ES2022','--module','CommonJS','--moduleResolution','Node','--resolveJsonModule','--esModuleInterop','--lib','ES2022,DOM,DOM.Iterable','--outDir',temp,'src/api.ts'],{encoding:'utf8'});
if(compile.status!==0)throw new Error(compile.stdout+compile.stderr);
const require=createRequire(import.meta.url);const {operations,screens,schemas,urlFor,resolve,decodeValue,csrfCookie,canAccess,parseDiff,ApiClient,ApiError}=require(join(temp,'api.js'));
process.on('exit',()=>rmSync(temp,{recursive:true,force:true}));
test('only lead and reviewer decide tests, developers retain editing and execution',()=>{
  for(const role of ['LEAD','REVIEWER','DEVELOPER']){
    assert.equal(canAccess(operations.decideTest,true,'USER',role),role!=='DEVELOPER');
    for(const op of ['createCandidate','reviseTest','directUpdate','runJunit','runJunitBatch'])
      assert(canAccess(operations[op],true,'USER',role));
  }
});
const json=(data,status=200,headers={})=>new Response(JSON.stringify(data),{status,headers:{'Content-Type':'application/json',...headers}});
const problem=(status,code)=>json({status,code,detail:'failure',traceId:'test-trace'},status);
const mock=(t,fn)=>{const old=globalThis.fetch;const doc=globalThis.document;globalThis.document={cookie:'sg_csrf=csrf-test'};globalThis.fetch=fn;t.after(()=>{globalThis.fetch=old;if(doc)globalThis.document=doc;else delete globalThis.document;});};
const id='12345678-1234-4234-8234-123456789abc';
test('95 operations, 22 screens and 91 schemas',()=>{assert.equal(Object.keys(operations).length,95);assert.equal(screens.length,22);assert.equal(Object.keys(schemas).length,91);assert.equal(new Set(screens.flatMap(s=>s.ops)).size,95);assert.deepEqual(new Set(screens.flatMap(s=>s.ops)),new Set(Object.keys(operations)));});
test('all references resolve and API ids unique',()=>{const ids=new Set();for(const o of Object.values(operations)){assert(!ids.has(o.id));ids.add(o.id);for(const s of [o.body,o.response])if(s?.$ref)assert(resolve(s));}});
test('path substitution',()=>assert.equal(urlFor(operations.getPull,{prId:id}),'/api/v1/pulls/'+id));
test('URL encodes path',()=>assert.equal(urlFor(operations.getPull,{prId:'a/b?c'}),'/api/v1/pulls/a%2Fb%3Fc'));
test('missing path rejected',()=>assert.throws(()=>urlFor(operations.getPull,{}),/Thiếu/));
test('pagination query ignores unrelated context',()=>assert.equal(urlFor(operations.listProjects,{page:'0',size:'20',projectId:id}),'/api/v1/projects?page=0&size=20'));
test('dashboard missing time range rejected',()=>assert.throws(()=>urlFor(operations.dashboard,{projectId:id}),/Thiếu from/));
test('CSRF cookie correctly decoded',()=>assert.equal(csrfCookie('x=1; sg_csrf=a%2Fb; sg_refresh=secret'),'a/b'));
test('missing CSRF is empty',()=>assert.equal(csrfCookie('other=2'),''));
test('RBAC unauthenticated restricted',()=>assert(!canAccess(operations.listProjects,false,'','')));
test('RBAC developer cannot approve spec',()=>assert(!canAccess(operations.approveSpec,true,'USER','DEVELOPER')));
test('RBAC Lead can approve',()=>assert(canAccess(operations.approveSpec,true,'USER','LEAD')));
test('RBAC Admin not automatically project member',()=>assert(!canAccess(operations.listPulls,true,'ADMIN','')));
test('public login allowed',()=>assert(canAccess(operations.login,false,'','')));
test('enum validates',()=>assert.throws(()=>decodeValue('GITLAB',{type:'string',enum:['GITHUB']})));
test('integer and range validate',()=>{assert.equal(decodeValue('0',{type:'integer',minimum:0}),0);assert.throws(()=>decodeValue('1.5',{type:'integer'}));assert.throws(()=>decodeValue('101',{type:'number',maximum:100}));});
test('JSON array and object validate',()=>{assert.deepEqual(decodeValue('[1,2]',{type:'array'}),[1,2]);assert.throws(()=>decodeValue('{}',{type:'array'}));assert.throws(()=>decodeValue('null',{type:'object'}));});
test('boolean false preserved',()=>assert.equal(decodeValue('false',{type:'boolean'}),false));
test('diff BASE and HEAD line positions',()=>{const d=parseDiff('@@ -4,3 +8,3 @@\n a\n-b\n+c\n d\n\\ No newline at end of file\n');assert.deepEqual(d.map(x=>[x.kind,x.base,x.head]),[['hunk',null,null],['',4,8],['del',5,null],['add',null,9],['',6,10],['',null,null]]);});
test('authenticated GET uses bearer and same-origin cookies',async t=>{mock(t,async(url,init)=>{assert.equal(url,'/api/v1/auth/me');assert.equal(init.headers.Authorization,'Bearer example');assert.equal(init.credentials,'same-origin');return json({id});});const a=new ApiClient();a.setToken('example');assert.equal((await a.call('getProfile')).data.id,id);});
test('login does not send previous access token',async t=>{mock(t,async(url,init)=>{assert.equal(init.headers.Authorization,undefined);assert.equal(init.method,'POST');assert.equal(JSON.parse(init.body).email,'dev@example.test');return json({accessToken:'new'});});const a=new ApiClient();a.setToken('old');await a.call('login',{},{email:'dev@example.test',password:'example'});});
test('refresh uses CSRF but not bearer',async t=>{mock(t,async(url,init)=>{assert.equal(url,'/api/v1/auth/refresh');assert.equal(init.headers['X-CSRF-Token'],'csrf-test');assert.equal(init.headers.Authorization,undefined);return json({accessToken:'new'});});const a=new ApiClient();await a.refresh();assert(a.authenticated);});
test('ETag header preserved and returned',async t=>{mock(t,async(url,init)=>{assert.equal(init.headers['If-Match'],'"7"');return json({version:8},200,{ETag:'"8"'});});const a=new ApiClient();a.setToken('old');const r=await a.call('updateProject',{projectId:id,'If-Match':'"7"'},{name:'Example'});assert.equal(r.etag,'"8"');});
test('missing ETag blocked locally',async t=>{mock(t,()=>{throw Error('should not fetch');});const a=new ApiClient();await assert.rejects(a.call('updateProject',{projectId:id},{name:'Example'}),/Thiếu If-Match/);});
test('problem response retains status and trace',async t=>{mock(t,async()=>problem(412,'VERSION_MISMATCH'));const a=new ApiClient();await assert.rejects(a.call('updateProject',{projectId:id,'If-Match':'"2"'},{name:'A'}),e=>e instanceof ApiError&&e.status===412&&e.traceId==='test-trace');});
test('expired access refreshes once and retries GET',async t=>{let count=0;mock(t,async(url,init)=>{count++;if(url.endsWith('/refresh'))return json({accessToken:'new'});if(init.headers.Authorization==='Bearer old')return problem(401,'UNAUTHENTICATED');return json({id});});const a=new ApiClient();a.setToken('old');assert.equal((await a.call('getProfile')).data.id,id);assert.equal(count,3);});
test('expired mutation is not replayed automatically',async t=>{let mutations=0,refreshes=0;mock(t,async(url)=>{if(url.endsWith('/refresh')){refreshes++;return json({accessToken:'new'});}mutations++;return problem(401,'UNAUTHENTICATED');});const a=new ApiClient();a.setToken('old');await assert.rejects(a.call('createProject',{},{name:'A'}),e=>e.code==='SESSION_REFRESHED');assert.equal(mutations,1);assert.equal(refreshes,1);});
test('parallel refresh deduplicated',async t=>{let count=0;mock(t,async()=>{count++;await new Promise(r=>setTimeout(r,10));return json({accessToken:'new'});});const a=new ApiClient();await Promise.all([a.refresh(),a.refresh(),a.refresh()]);assert.equal(count,1);});
test('invalid refresh clears expired session',async t=>{mock(t,async()=>problem(401,'UNAUTHENTICATED'));const a=new ApiClient();a.setToken('old');await assert.rejects(a.call('getProfile'),e=>e.code==='SESSION_EXPIRED');assert(!a.authenticated);});
test('logout has no JSON body',async t=>{mock(t,async(url,init)=>{assert.equal(init.body,undefined);assert.equal(init.headers['X-CSRF-Token'],'csrf-test');return new Response(null,{status:204});});const a=new ApiClient();assert.equal((await a.call('logout')).data,null);});
test('JaCoCo multipart does not override browser boundary',async t=>{mock(t,async(url,init)=>{assert(init.body instanceof FormData);assert.equal(init.headers['Content-Type'],undefined);return json({id});});const a=new ApiClient();a.setToken('old');const f=new FormData();f.append('file',new Blob(['<report/>']),'jacoco.xml');f.append('commitSha','a'.repeat(40));await a.call('importCoverage',{repositoryId:id},f);});
test('JUnit ZIP response is blob',async t=>{mock(t,async(url,init)=>{assert.equal(init.headers.Accept,'application/zip');return new Response(new Uint8Array([80,75]),{headers:{'Content-Type':'application/zip'}});});const a=new ApiClient();a.setToken('old');assert((await a.call('exportTests',{analysisId:id})).data instanceof Blob);});
test('failed fetch exposes friendly error',async t=>{mock(t,async()=>{throw new Error('ECONNREFUSED');});const a=new ApiClient();await assert.rejects(a.call('listProjects'),/Không kết nối/);});
test('late protected response after logout is discarded',async t=>{let resolveFetch;mock(t,()=>new Promise(r=>{resolveFetch=r}));const a=new ApiClient();a.setToken('old');const pending=a.call('getProfile');a.clear();resolveFetch(json({id}));await assert.rejects(pending,e=>e.code==='SESSION_CHANGED');assert(!a.authenticated);});
test('old 401 cannot refresh a new session',async t=>{let resolveFetch;let count=0;mock(t,()=>{count++;return new Promise(r=>{resolveFetch=r})});const a=new ApiClient();a.setToken('old');const pending=a.call('getProfile');a.setToken('new');resolveFetch(problem(401,'UNAUTHENTICATED'));await assert.rejects(pending,e=>e.code==='SESSION_CHANGED');assert.equal(count,1);assert(a.authenticated);});

test('malformed CSRF cookie fails closed',()=>assert.equal(csrfCookie('sg_csrf=%ZZ'),''));
test('invalid boolean is rejected rather than converted silently',()=>assert.throws(()=>decodeValue('garbage',{type:'boolean'})));
test('429 propagates without refreshing or replaying credentials',async t=>{let calls=0;mock(t,async()=>{calls++;return problem(429,'RATE_LIMITED');});const a=new ApiClient();await assert.rejects(a.call('login',{},{email:'dev@example.test',password:'not-real'}),e=>e.status===429&&e.code==='RATE_LIMITED');assert.equal(calls,1);});
test('cross-project path input cannot inject query or slash',()=>assert.equal(urlFor(operations.getPull,{prId:'../x?y=1#z'}),'/api/v1/pulls/..%2Fx%3Fy%3D1%23z'));

test('direct review preserves source, specification and preview flag without replacing GitHub',async t=>{
  const api=new ApiClient();
  api.setToken('demo');
  const form=new FormData();
  form.set('file',new Blob(['class Demo {}']),'Demo.java');
  form.set('spec','Demo');
  form.set('preview','true');
  mock(t,async(url,init)=>{
    assert.equal(url,'/api/v1/projects/'+id+'/direct-review');
    assert.equal(init.method,'POST');
    assert.equal(init.headers.Authorization,'Bearer demo');
    assert.equal(init.headers['Content-Type'],undefined);
    assert.equal(await init.body.get('file').text(),'class Demo {}');
    assert.equal(init.body.get('spec'),'Demo');
    assert.equal(init.body.get('preview'),'true');
    return json({paths:['Demo.java']});
  });
  assert.deepEqual((await api.call('directReview',{projectId:id},form)).data.paths,['Demo.java']);
  const ops=screens.find(s=>s.id==='SCR-08').ops;
  for(const name of ['connectRepository','syncPulls','directReview'])assert(ops.includes(name));
});

test('direct test history uses project-scoped URLs and sends the reviewed version',async t=>{
  const api=new ApiClient();
  const reviewId='22222222-2222-4222-8222-222222222222';
  const base='/api/v1/projects/'+id+'/direct-reviews';
  const payload={version:3,status:'ACCEPTED',verified:true};
  const calls=[];
  mock(t,async(url,init)=>{calls.push([init.method,url,init.body]);return json({})});
  await api.call('directHistory',{projectId:id,page:'0'});
  await api.call('directDetail',{projectId:id,reviewId});
  await api.call('directUpdate',{projectId:id,reviewId,position:'0'},payload);
  assert.deepEqual(calls,[['GET',base+'?page=0',undefined],['GET',base+'/'+reviewId,undefined],
    ['POST',base+'/'+reviewId+'/tests/0',JSON.stringify(payload)]]);
});

test('JUnit runner uses exact approved revision and never submits test code',async t=>{
 const api=new ApiClient(), params={kind:'direct',id,position:'0',revision:'2'};
 const form=new FormData();form.set('source','saved');
 const methods=[];
 mock(t,async(url,init)=>{
   assert.equal(url,'/api/v1/junit/direct/'+id+'/0/2');
   methods.push(init.method);
   if(init.method==='POST')assert.deepEqual([...init.body.keys()],['source']);
   return json([]);
 });
 await api.call('junitHistory',params);
 await api.call('runJunit',params,form);
 assert.deepEqual(methods,['GET','POST']);
});

test('batch requests use analysis scope and fetch saved report by batch id',async t=>{
  const api=new ApiClient();
  for(const kind of ['direct','pr']){
    const path='/api/v1/junit/'+kind+'/'+id+'/batch';
    const form=new FormData();form.set('source','saved');
    mock(t,async(url,init)=>{
      if(init.method==='POST'){
        assert.equal(url,path);
        assert.equal(init.body,form);
        return json({batchId:id},202);
      }
      assert.equal(url,path+'?batchId='+id);
      return json({report:{total:2,status:'DONE'},runs:[{status:'PASS'},{status:'FAIL'}]});
    });
    const {data}=await api.call('runJunitBatch',{kind,id},form);
    const result=await api.call('junitReports',{kind,id,batchId:data.batchId});
    assert.equal(result.data.report.total,2);
  }
});

test('member forms send an email in the JSON body for add, change and remove',async t=>{
 const api=new ApiClient(), email='member+demo@example.com';
 const calls=[];
 mock(t,async(url,init)=>{
   assert.equal(url,'/api/v1/projects/'+id+'/members/by-email');
   calls.push([init.method,JSON.parse(init.body)]);
   return init.method==='DELETE'?new Response(null,{status:204}):json({});
 });
 for(const name of ['addMember','changeRole','removeMember']){
   const op=operations[name],schema=resolve(op.body);
   assert.deepEqual(op.parameters.map(p=>p.name),['projectId']);
   assert.equal(schema.properties.email.format,'email');
   assert.ok(schema.required.includes('email'));
   assert.equal(schema.properties.userId,undefined);
   await api.call(name,{projectId:id},name==='removeMember'?{email}:{email,role:'REVIEWER'});
 }
 assert.deepEqual(calls,[['POST',{email,role:'REVIEWER'}],['PATCH',{email,role:'REVIEWER'}],['DELETE',{email}]]);
});

test('all UUID inputs in operational forms have a named selection source',()=>{
 const sources=new Set(['projectId','repositoryId','specId','specVersionId','specVersionIds','itemId','prId','snapshotId','jobId','analysisId','findingId','criterionId','criterionIds','testId','userId']);
 const internal=new Set(['directHistory','directDetail','directUpdate','junitHistory','runJunit','junitReports','runJunitBatch','previewJunit','listChoices','directReview']);
 for(const [name,op] of Object.entries(operations)){
   if(internal.has(name))continue;
   const fields=[...op.parameters.map(p=>[p.name,p.schema]),...Object.entries(op.body?resolve(op.body).properties??{}:{})];
   for(const [key,field] of fields){
     const s=resolve(field);
     if(s.format==='uuid'||(s.items&&resolve(s.items).format==='uuid'))assert.ok(sources.has(key),name+' '+key);
   }
 }
});
test('resource choices and JUnit preview preserve scope and use multipart',async t=>{
 const api=new ApiClient();
 const form=new FormData();form.set('file',new Blob(['class Test {}']),'Test.java');
 mock(t,async(url,init)=>{
   if(init.method==='GET'){
     assert.equal(url,'/api/v1/projects/'+id+'/choices/specVersionIds');
     return json([{id,title:'Wallet'}]);
   }
   assert.equal(url,'/api/v1/junit/direct/'+id+'/batch/preview');
   assert.equal(init.body,form);
   assert.equal(init.headers['Content-Type'],undefined);
   return json({paths:['Test.java']});
 });
 assert.equal((await api.call('listChoices',{projectId:id,resource:'specVersionIds'})).data[0].title,'Wallet');
 assert.deepEqual((await api.call('previewJunit',{kind:'direct',id},form)).data.paths,['Test.java']);
});

test('manual PR test targets its analysis and requires a subsequent decision',async t=>{
  const api=new ApiClient();
  const payload={title:'Full balance',code:'@Test void full(){}',criterionIds:[id],data:[{input:{balance:100,amount:100},expected:0,needsConfirmation:true}]};
  mock(t,async(url,init)=>{
    assert.equal(url,'/api/v1/analyses/'+id+'/tests');
    assert.equal(init.method,'POST');
    assert.deepEqual(JSON.parse(init.body),payload);
    return json({status:'PENDING'},201);
  });
  assert.equal((await api.call('createCandidate',{analysisId:id},payload)).data.status,'PENDING');
});
