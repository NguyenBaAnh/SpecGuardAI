import React,{useEffect,useRef,useState} from 'react';
import {api} from './api';

type Header={id:string;headSha?:string;status:string;total:number;createdAt:string};
type Counts={pass:number;fail:number;errors:number;skipped:number;aborted:number};
type Row={testTitle:string;revision:number;status:string;details:string;durationMs:number;sourceKind:string;
  summary:Counts&{methods:{name:string;status:'PASS'|'FAIL'}[]}};
type Reports={batches:Header[];report?:Header&Counts&{candidateTotal:number;successPercent:number|null};runs?:Row[]};
const labels:Record<string,string>={PASS:'PASS',FAIL:'FAIL',ERROR:'Lỗi chạy',COMPILE_ERROR:'Lỗi biên dịch',TIMEOUT:'Quá thời gian'};
const date=(s:string)=>new Date(s).toLocaleString('vi-VN');
function runLog(row:Row,onlyErrors:boolean){
  const log=row.details||'Không có nhật ký.';
  if(!onlyErrors||!row.summary.fail)return log;
  const start=log.search(/^Failures? \(\d+\):/m);
  const end=log.lastIndexOf('Test run finished after ');
  return start>=0?log.slice(start,end>start?end:undefined).trim():log;
}

export default function JunitBatch({kind,id,hasSource,approved,canDecide=true}:{kind:'direct'|'pr';id:string;hasSource?:boolean;approved?:number;canDecide?:boolean}){
  const [file,setFile]=useState<File>();
  const [paths,setPaths]=useState<string[]>([]);
  const [reading,setReading]=useState(false);
  const [fileError,setFileError]=useState('');
  const selection=useRef(0);
  const input=useRef<HTMLInputElement>(null);
  async function readFile(next?:File){
    const token=++selection.current;
    setFile(next);setPaths([]);setFileError('');setReading(false);
    if(!next)return;
    if(!/\.(java|zip)$/i.test(next.name)||!next.size||next.size>5242880){
      setFileError('Chọn tệp .java hoặc .zip có nội dung, tối đa 5 MiB.');return;
    }
    const body=new FormData();body.set('file',next);setReading(true);
    try{
      const response=await api.call('previewJunit',{kind,id},body);
      if(token===selection.current)setPaths(response.data.paths);
    }catch(e){
      if(token===selection.current)setFileError(e instanceof Error?e.message:'Không đọc được tệp.');
    }finally{if(token===selection.current)setReading(false)}
  }
  const [selected,setSelected]=useState('');
  const [data,setData]=useState<Reports>({batches:[]});
  const [error,setError]=useState('');
  const [starting,setStarting]=useState(false);
  const [refresh,setRefresh]=useState(0);
  const [onlyErrors,setOnlyErrors]=useState(false);
  useEffect(()=>{
    let live=true,timer:number|undefined;
    async function load(){
      try{
        const {data:next}=await api.call('junitReports',{kind,id,batchId:selected});
        if(!live)return;
        setData(next);setError('');
        if(next.report?.status==='RUNNING')timer=window.setTimeout(load,1500);
        else if(next.report)window.dispatchEvent(new Event('junit-finished'));
      }catch(e){if(live)setError(e instanceof Error?e.message:'Không tải được báo cáo.')}
    }
    void load();
    return ()=>{live=false;window.clearTimeout(timer)};
  },[id,kind,selected,refresh]);
  const report=data.report,rows=data.runs??[];
  const running=starting||report?.status==='RUNNING'||data.batches[0]?.status==='RUNNING';
  const needsApproval=approved===0;
  const github=kind==='pr'&&!file;
  const needsFile=!github&&!file&&!hasSource;
  async function start(){
    if(needsApproval)return;
    if(needsFile){input.current?.click();return}
    if(file&&!paths.length){void readFile(file);return}
    setStarting(true);setError('');
    const form=new FormData();
    if(file)form.set('file',file);else form.set('source',github?'github':'saved');
    try{
      const response=await api.call('runJunitBatch',{kind,id},form);
      setSelected(response.data.batchId);setOnlyErrors(false);
      setData({batches:[]});setRefresh(x=>x+1);
    }catch(e){setError(e instanceof Error?e.message:'Không thể bắt đầu lượt chạy.')}
    finally{setStarting(false)}
  }
  const {pass,fail,errors,skipped,aborted,successPercent:rate}=report??{};
  function download(){
    const url=URL.createObjectURL(new Blob([JSON.stringify({kind,id,report,total:report?.total,pass,fail,errors,skipped,aborted,successPercent:rate,rows},null,2)],{type:'application/json'}));
    const a=document.createElement('a');a.href=url;a.download='junit-'+report?.id+'.json';a.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
  }
  return <section className="junit batch">
    <h3>Chạy theo đợt</h3>
    <p>{approved===undefined?'Bao gồm mọi trang của lần phân tích PR này.':approved+' test đã duyệt trong lần phân tích này.'} Chỉ chạy mã bạn tin cậy.</p>
    {github&&<p className="notice">GitHub · Tự động lấy mã tại commit đã phân tích khi chạy. Không cần tải tệp lên.</p>}
    <label>{kind==='pr'?'Tùy chọn · Dùng tệp thay mã GitHub':hasSource?'Dùng mã đã lưu hoặc chọn tệp thay thế':'Chọn mã nguồn dùng chung'} (.java, .zip)
      <input ref={input} type="file" accept=".java,.zip" disabled={running} onChange={e=>void readFile(e.target.files?.[0])}/>
    </label>
    {reading&&<p role="status">Đang đọc tệp…</p>}
    {fileError&&<p className="notice error" role="alert">{fileError}</p>}
    {paths.length>0&&<details open><summary>Đã đọc {paths.length} tệp Java từ {file?.name}</summary>
      <pre>{paths.join('\n')}</pre></details>}
    {file&&<button disabled={running} onClick={()=>{if(input.current)input.current.value='';void readFile()}}>Bỏ tệp</button>}
    {needsFile&&<p>Chọn tệp .java hoặc .zip chứa mã nguồn cần kiểm thử, tối đa 5 MiB.</p>}
    {needsApproval&&<p className="notice">{!canDecide?'Cần ít nhất một test được LEAD hoặc REVIEWER duyệt.':'Chưa có test được duyệt. Test bị từ chối cần được sửa và gửi duyệt lại.'}</p>}
    <button className="primary" disabled={running||reading||needsApproval} onClick={start}>
      {starting&&github?'Đang lấy mã GitHub…':running?'Đang chạy…':reading?'Đang kiểm tra tệp…':fileError?'Đọc lại tệp':'Chạy tất cả test đã duyệt'}</button>
    {error&&<div role="alert" className="notice error">{error} <button onClick={()=>setRefresh(x=>x+1)}>Tải lại</button></div>}
    {report&&<>
      <h3>Báo cáo JUnit</h3>
      <select aria-label="Đợt chạy" disabled={running} value={report.id} onChange={e=>{setSelected(e.target.value);setOnlyErrors(false)}}>
        {data.batches.map(b=><option key={b.id} value={b.id}>{date(b.createdAt)} · {b.total} bản test</option>)}
      </select>
      <p role="status">{report.status==='INTERRUPTED'?'Đợt chạy bị gián đoạn':running?'Đang xử lý':'Hoàn tất'} · {rows.length}/{report.candidateTotal} bản test · {rows.reduce((sum,r)=>sum+r.durationMs,0)} ms {rows.length>0&&(rows[0].sourceKind==='GITHUB'?'· GitHub · '+report.headSha?.slice(0,12):rows[0].sourceKind==='SAVED'?'· Mã đã lưu':'· Tệp tải lên')}</p>
      <progress value={rows.length} max={report.candidateTotal}/>
      <div className="batch-counts">
        <div>Phương thức JUnit<b>{report.total}</b></div><div>PASS<b className="passed">{pass}</b></div>
        <div>FAIL<b className="failed">{fail}</b></div><div>Lỗi khác<b>{errors}</b></div>
        <div>Thành công<b>{rate==null?'—':rate.toLocaleString('vi-VN')+'%'}</b></div>
      </div>
      <small>Tỷ lệ thành công = PASS / (PASS + FAIL). Mỗi lần gọi test tham số hóa được tính riêng. Bỏ qua {skipped} · Dừng giữa chừng {aborted}.</small>
      {!!errors&&<p className="notice">Có {errors} bản test gặp lỗi chạy hoặc thiếu thống kê JUnit. Xem nhật ký bên dưới.</p>}
      <div className="actions">
        <button onClick={()=>setOnlyErrors(!onlyErrors)}>{onlyErrors?'Hiện tất cả':'Chỉ hiện lỗi và FAIL'}</button>
        <button disabled={running} onClick={download}>Tải báo cáo JSON</button>
      </div>
      {onlyErrors&&!fail&&!errors&&<p>Chưa có lỗi.</p>}
      {rows.map((r,i)=>onlyErrors&&!r.summary.fail&&!r.summary.errors?null:<details key={report.id+i} open={r.status!=='PASS'||!!r.summary.errors}>
        <summary>{r.testTitle} · v{r.revision} · {r.durationMs} ms · {r.summary.errors?labels[r.status]:'PASS '+r.summary.pass+' · FAIL '+r.summary.fail}</summary>
        {r.summary.methods.filter(m=>!onlyErrors||m.status==='FAIL').map((m,j)=><div key={j}><strong className={m.status==='PASS'?'passed':'failed'}>{m.status}</strong> · {m.name}</div>)}
        <pre>{runLog(r,onlyErrors)}</pre>
      </details>)}
    </>}
  </section>
}
