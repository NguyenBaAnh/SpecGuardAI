import React,{useEffect,useState} from 'react';
import {api} from './api';

type Row=Record<string,any>;
type Props={name:string;operation:string;ctx:Record<string,string>;value:string;required?:boolean;
  onChange:(value:string,row?:Row)=>void};
const labels:Record<string,string>={
  projectId:'Dự án',repositoryId:'Kho mã',specId:'Đặc tả',specVersionId:'Phiên bản đặc tả',
  specVersionIds:'Phiên bản đặc tả đã duyệt',prId:'Pull Request',snapshotId:'Phiên bản mã',
  jobId:'Tác vụ phân tích',analysisId:'Lần phân tích PR',testId:'Test',userId:'Tài khoản',
  criterionId:'Tiêu chí',criterionIds:'Tiêu chí liên quan',findingId:'Phát hiện'
};
const normalize=(s:string)=>s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replaceAll('đ','d');
const join=(...xs:unknown[])=>xs.filter(Boolean).join(' · ');
function label(name:string,r:Row){
  const repo=r.owner+'/'+r.name;
  const pull=join(repo,'#'+r.number,r.pullTitle);
  const time=r.createdAt||r.capturedAt;
  const date=time?new Date(time).toLocaleString('vi-VN'):'';
  switch(name){
    case 'userId':return join(r.fullName,r.email,r.status);
    case 'projectId':return join(r.name,r.archived?'Đã lưu trữ':'',r.description?.slice(0,65));
    case 'repositoryId':return repo;
    case 'specId':return join(r.code,r.title);
    case 'specVersionId':case 'specVersionIds':return join(r.code,r.title,'v'+r.number,r.status);
    case 'prId':return join(pull,r.title,r.state);
    case 'jobId':return join(pull,r.strategy,r.status,date);
    case 'snapshotId':return join(pull,r.headSha?.slice(0,8),date);
    case 'analysisId':return join(pull,date,r.freshness,r.summary);
    case 'testId':return join(r.title,r.status,pull,date);
    case 'findingId':return join(r.severity,r.path,r.lineNumber,r.message,pull,date);
    default:return join(r.signature,r.specCode,r.specNumber&&'v'+r.specNumber,r.code,r.criterionText);
  }
}
async function options(name:string,operation:string,projectId:string,version:string,analysis:string){
  const list:Record<string,string>={projectId:'listProjects',userId:'listUsers',repositoryId:'listRepositories',specId:'listSpecs',
    itemId:operation.endsWith('Contract')?'listContracts':'listCriterions',criterionIds:'listCriterions'};
  if(name==='criterionIds'&&['reviseTest','createCandidate'].includes(operation))name='testCriteria';
  if(!list[name]){
    const {data}=await api.call('listChoices',{projectId,resource:name});
    return (data as Row[]).filter(r=>!['criterionId','testCriteria'].includes(name)||r.analysisId===analysis);
  }
  const rows:Row[]=[];
  for(let page=0;;page++){
    const {data}=await api.call(list[name],{projectId,specVersionId:version,page:String(page),size:'100'});
    rows.push(...data.items);
    if(page+1>=data.totalPages||!data.items.length)return rows;
  }
}

export default function ResourcePicker({name,operation,ctx,value,onChange,required}:Props){
  const [rows,setRows]=useState<Row[]>([]);
  const [query,setQuery]=useState('');
  const [error,setError]=useState('');
  const [loading,setLoading]=useState(true);
  const [refresh,setRefresh]=useState(0);
  const {projectId,specVersionId,analysisId}=ctx;
  const multi=name==='criterionIds'||name==='specVersionIds';
  const title=labels[name]??(operation.endsWith('Contract')?'Hợp đồng':'Tiêu chí');
  const needAnalysis=name==='criterionId'||(name==='criterionIds'&&['reviseTest','createCandidate'].includes(operation));
  const needVersion=name==='itemId'||(name==='criterionIds'&&!needAnalysis);
  const hint=!['userId','projectId'].includes(name)&&!projectId?'Chọn dự án trước.':
    needAnalysis&&!analysisId?'Chọn lần phân tích trước.':needVersion&&!specVersionId?'Chọn phiên bản đặc tả trước.':'';
  useEffect(()=>{
    let active=true;
    setError('');setRows([]);setQuery('');setLoading(!hint);
    if(!hint)options(name,operation,projectId,specVersionId,analysisId)
      .then(items=>{if(active)setRows(items)})
      .catch(e=>{if(active)setError(e.message)})
      .finally(()=>{if(active)setLoading(false)});
    return ()=>{active=false};
  },[name,operation,projectId,specVersionId,analysisId,hint,refresh]);
  const selected:string[]=multi?JSON.parse(value||'[]'):[value];
  const matches=rows.filter(r=>normalize(label(name,r)).includes(normalize(query.trim())));
  const shown=multi?matches:rows.filter(r=>r.id===value||matches.includes(r));
  const id='field-'+name;
  const info=hint||error||(loading?'Đang tải…':!rows.length?'Chưa có dữ liệu phù hợp.':!matches.length?'Không tìm thấy kết quả.':'');
  return <div className="field picker">
    <label htmlFor={multi?id+'-filter':id}>{title}{required&&<span className="req"> *</span>}</label>
    <input type="search" id={id+'-filter'} aria-label={'Tìm '+title} placeholder={name==='userId'?'Tìm tên hoặc email':'Tìm '+title.toLowerCase()+'…'}
      value={query} onChange={e=>setQuery(e.target.value)} disabled={!!hint||loading} autoComplete="off"/>
    {multi?<div className="choice-list" role="group" aria-label={title}>
      {shown.map(r=><label key={r.id}><input type="checkbox" checked={selected.includes(r.id)}
        onChange={e=>onChange(JSON.stringify(e.target.checked?[...selected,r.id]:selected.filter(x=>x!==r.id)))}/>{label(name,r)}</label>)}
      <small>Đã chọn {selected.length}</small>
    </div>:<select id={id} required={required} value={value} onChange={e=>{
      const v=e.target.value;setQuery('');onChange(v,rows.find(r=>r.id===v));
    }}>
      <option value="">{required?'Chọn '+title.toLowerCase()+'…':'Tất cả'}</option>
      {shown.map((r,i)=><option key={r.id} value={r.id}>{label(name,r)||title+' '+(i+1)}</option>)}
    </select>}
    {info&&<small role="status">{info}</small>}
    {!hint&&!loading&&(!!error||!rows.length)&&<button type="button" className="link" onClick={()=>setRefresh(x=>x+1)}>Tải lại danh sách</button>}
  </div>
}
