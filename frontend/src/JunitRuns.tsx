import React,{useEffect,useState} from 'react';
import {api} from './api';

type Props={kind:'direct'|'pr';id:string;position:number;revision:number;hasSource?:boolean};
type Run={status:string;details:string;createdAt:string;durationMs:number;sourceKind:string};
const labels:Record<string,string>={PASS:'PASS',FAIL:'FAIL',COMPILE_ERROR:'Lỗi biên dịch',TIMEOUT:'Quá thời gian',ERROR:'Lỗi chạy hoặc không tìm thấy test'};

export default function JunitRuns({kind,id,position,revision,hasSource}:Props){
  const [runs,setRuns]=useState<Run[]>([]);
  const [file,setFile]=useState<File>();
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const params={kind,id,position:String(position),revision:String(revision)};
  useEffect(()=>{
    let live=true;
    const reload=()=>api.call('junitHistory',params).then(r=>{if(live)setRuns(r.data)})
      .catch(e=>{if(live)setError(e.message)});
    void reload();window.addEventListener('junit-finished',reload);
    return ()=>{live=false;window.removeEventListener('junit-finished',reload)};
  },[kind,id,position,revision]);
  async function run(){
    const form=new FormData();
    if(file)form.set('file',file);
    else form.set('source','saved');
    setBusy(true);setError('');
    try{setRuns((await api.call('runJunit',params,form)).data)}
    catch(e){setError(e instanceof Error?e.message:'Không chạy được JUnit.')}
    finally{setBusy(false)}
  }
  return <section className="junit">
    <h4>JUnit 5 · Java 21</h4>
    <p>Chỉ chạy mã bạn tin cậy. Kết quả và nhật ký lỗi được lưu trong dự án.</p>
    <label>{hasSource?'Dùng mã đã lưu hoặc chọn mã thay thế':'Chọn mã nguồn cần kiểm thử'} (.java, .zip)
      <input disabled={busy} type="file" accept=".java,.zip" onChange={e=>setFile(e.target.files?.[0])}/>
    </label>
    <button className="primary" disabled={busy||(!file&&!hasSource)} onClick={run}>{busy?'Đang chạy JUnit…':'Chạy JUnit'}</button>
    {error&&<p role="alert" className="notice error">{error}</p>}
    {runs.length>0&&<h4>Lịch sử chạy · {runs.length} lượt gần nhất</h4>}
    {runs.map((r,i)=><details key={r.createdAt} open={!i}>
      <summary><strong className={r.status==='PASS'?'passed':'failed'}>{labels[r.status]??r.status}</strong> · {r.durationMs} ms · {new Date(r.createdAt).toLocaleString('vi-VN')} · {r.sourceKind==='GITHUB'?'GitHub':r.sourceKind==='SAVED'?'Mã đã lưu':'Tải lên'}</summary>
      <pre>{r.details||'Không có thông báo từ JVM.'}</pre>
    </details>)}
  </section>
}
