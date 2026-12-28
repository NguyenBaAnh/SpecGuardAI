import JunitBatch from './JunitBatch';
import JunitRuns from './JunitRuns';
import React,{useEffect,useState} from 'react';
import {api} from './api';

type Run={id:string;createdAt:string;paths:string[];author:string;risk:number;testCount:number};
type Candidate={title:string;input:unknown;expected:unknown;code:string};
type Version={position:number;version:number;candidate:Candidate;status:'ACCEPTED'|'PENDING'|'REJECTED';actor:string;createdAt:string;reason:string};
type Detail=Run & {hasSource:boolean;summary:string;model:string;specification:string;findings:unknown[];versions:Version[]};
const labels={PENDING:'Chờ duyệt',ACCEPTED:'Đã duyệt',REJECTED:'Đã từ chối'};
const time=(s:string)=>new Date(s).toLocaleString('vi-VN');
const pretty=(v:unknown)=>JSON.stringify(v,null,2);

function TestCard({versions,busy,save,review,canDecide}:{canDecide:boolean;review:Detail;versions:Version[];busy:boolean;save:(v:Version,body:object)=>void}){
  const v=versions[0], t=v.candidate;
  const [edit,setEdit]=useState(false);
  const [verified,setVerified]=useState(false);
  const [reason,setReason]=useState('');
  const [invalid,setInvalid]=useState('');
  function revise(e:React.FormEvent<HTMLFormElement>){
    e.preventDefault();
    const data=new FormData(e.currentTarget);
    try{
      const candidate={title:data.get('title'),code:data.get('code'),
        input:JSON.parse(String(data.get('input'))),expected:JSON.parse(String(data.get('expected')))};
      save(v,{candidate,status:'PENDING'});
    }catch{setInvalid('Đầu vào và kết quả mong đợi phải là JSON hợp lệ.')}
  }
  return <article className="lab-test">
    <h3>{v.position+1}. {String(t.title)} · {labels[v.status]}</h3>
    <small>Phiên bản {v.version} · {v.actor} · {time(v.createdAt)}</small>
    {v.reason&&<p>Lý do từ chối · {v.reason}</p>}
    {v.status==='PENDING'&&versions[1]?.status==='REJECTED'&&
      <p className="notice">Bản sửa đang chờ duyệt lại. Lý do từ chối trước đó · {versions[1].reason}</p>}
    {edit?<form onSubmit={revise}><fieldset disabled={busy}>
      <label>Tên test<input required name="title" defaultValue={String(t.title)}/></label>
      <label>Đầu vào (JSON)<textarea required name="input" defaultValue={pretty(t.input)}/></label>
      <label>Kết quả mong đợi (JSON)<textarea required name="expected" defaultValue={pretty(t.expected)}/></label>
      <label>JUnit 5<textarea required name="code" rows={9} defaultValue={String(t.code)}/></label>
      {invalid&&<p role="alert">{invalid}</p>}
      <div><button className="primary">{v.status==='REJECTED'?'Lưu và gửi duyệt lại':'Lưu phiên bản mới'}</button> <button type="button" onClick={()=>setEdit(false)}>Hủy</button></div>
    </fieldset></form>:<>
      <p>Đầu vào</p><pre>{pretty(t.input)}</pre>Kết quả mong đợi<pre>{pretty(t.expected)}</pre>
      {v.status==='ACCEPTED'&&<JunitRuns kind="direct" id={review.id} position={v.position} revision={v.version} hasSource={review.hasSource}/>}
      <details><summary>Xem JUnit 5</summary><pre>{String(t.code)}</pre></details>
      <fieldset disabled={busy}>
        <button onClick={()=>setEdit(true)}>Sửa test</button>
        {v.status==='PENDING'&&!canDecide&&<p>Chờ LEAD hoặc REVIEWER duyệt test.</p>}
        {v.status==='PENDING'&&canDecide&&<>
          <label className="verify"><input type="checkbox" checked={verified} onChange={e=>setVerified(e.target.checked)}/> Tôi đã kiểm tra mã và kết quả mong đợi</label>
          <button className="primary" disabled={!verified} onClick={()=>save(v,{status:'ACCEPTED',verified})}>Duyệt test</button>
          <label>Lý do từ chối<input value={reason} maxLength={2000} onChange={e=>setReason(e.target.value)}/></label>
          <button disabled={!reason.trim()} onClick={()=>save(v,{status:'REJECTED',reason})}>Từ chối</button>
        </>}
      </fieldset>
    </>}
    {versions.length>1&&<details><summary>Phiên bản trước ({versions.length-1})</summary>
      {versions.slice(1).map(x=><div key={x.version}>#{x.version} · {labels[x.status]} · {x.actor} · {time(x.createdAt)} {x.reason}
        <pre>{pretty(x.candidate)}</pre></div>)}</details>}
  </article>
}

export default function DirectHistory({projectId,initial,canDecide}:{projectId:string;initial:string;canDecide:boolean}){
  const [page,setPage]=useState(0),[pages,setPages]=useState(0);
  const [runs,setRuns]=useState<Run[]>([]);
  const [detail,setDetail]=useState<Detail>();
  const [busy,setBusy]=useState(false),[error,setError]=useState('');
  async function request(id='',n=0,change?:{v:Version;body:object}){
    setBusy(true);setError('');
    try{
      if(change){
        const {v,body}=change;
        setDetail((await api.call('directUpdate',{projectId,reviewId:id,position:String(v.position)},{version:v.version,...body})).data);
      }else if(id)setDetail((await api.call('directDetail',{projectId,reviewId:id})).data);
      else{
        const {data}=await api.call('directHistory',{projectId,page:String(n)});
        setRuns(data.items);setPages(data.totalPages);setPage(n);setDetail(undefined);
      }
    }catch(e){setError(e instanceof Error?e.message:'Không tải được lịch sử.')}
    finally{setBusy(false)}
  }
  useEffect(()=>{if(projectId)void request(initial)},[projectId,initial]);
  if(!projectId)return <p className="notice">Hãy chọn dự án để xem lịch sử.</p>;
  const groups=new Map<number,Version[]>();
  for(const v of detail?.versions??[]){
    if(!groups.has(v.position))groups.set(v.position,[]);
    groups.get(v.position)!.push(v);
  }
  const latest=Array.from(groups.values()).map(g=>g[0]);
  const accepted=latest.filter(v=>v.status==='ACCEPTED');
  function download(){
    const url=URL.createObjectURL(new Blob([pretty(accepted.map(v=>v.candidate))],{type:'application/json'}));
    const link=document.createElement('a');link.href=url;link.download='approved-tests.json';link.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
  }
  return <section className="panel operation direct lab">
    <h2>Lịch sử mã trực tiếp</h2>
    {busy&&<p role="status">Đang tải…</p>}
    {error&&<p role="alert" className="notice error">{error}</p>}
    {detail?<><div><button disabled={busy} onClick={()=>request('',page)}>← Danh sách phân tích</button> <button disabled={busy} onClick={()=>request(detail.id)}>Tải lại</button></div>
      <h3>{detail.paths[0]} · Rủi ro {detail.risk}/100</h3>
      <small>{time(detail.createdAt)} · {detail.author} · {detail.model}</small>
      <p>{detail.summary}</p>
      <details><summary>Tệp, đặc tả và phát hiện ({detail.findings.length})</summary>
        <pre>{detail.paths.join('\n')}</pre><p>{detail.specification||'Không có đặc tả'}</p><pre>{pretty(detail.findings)}</pre></details>
      <p>{accepted.length}/{latest.length} test đã duyệt. Test chưa được chạy tự động.</p>
      <button disabled={!accepted.length||busy} onClick={download}>Tải test đã duyệt (JSON)</button>
      <JunitBatch key={detail.id} kind="direct" id={detail.id} approved={accepted.length} hasSource={detail.hasSource} canDecide={canDecide}/>
      {Array.from(groups.values()).map(g=><TestCard key={detail.id+'-'+g[0].position+'-'+g[0].version}
        review={detail} versions={g} busy={busy} canDecide={canDecide} save={(v,body)=>request(detail.id,0,{v,body})}/>)}
    </>:<>
      <button disabled={busy} onClick={()=>request()}>Làm mới</button>
      {!busy&&!error&&!runs.length&&<p>Chưa có kết quả. Vào Kho mã → Nhập mã trực tiếp để phân tích.</p>}
      {runs.map(r=><article key={r.id} className="lab-test">
        <h3>{r.paths[0]} {r.paths.length>1&&' + '+(r.paths.length-1)+' tệp'}</h3>
        <p>{time(r.createdAt)} · {r.author} · Rủi ro {r.risk}/100 · {r.testCount} test</p>
        <button disabled={busy} onClick={()=>request(r.id)}>Xem kết quả</button>
      </article>)}
      {pages>1&&<div><button disabled={busy||!page} onClick={()=>request('',page-1)}>Trước</button> {page+1}/{pages} <button disabled={busy||page+1>=pages} onClick={()=>request('',page+1)}>Sau</button></div>}
    </>}
  </section>
}
