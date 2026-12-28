import React, {useState} from 'react';
import {api} from './api';
import GeminiChoice from './GeminiChoice';

type Result = {
  reviewId:string; summary:string; risk:number;
  findings:{path:string;line:number;severity:string;message:string}[];
  tests:{title:string;input:unknown;expected:unknown;code:string}[];
};
const json=(value:unknown)=>JSON.stringify(value,null,2);

export default function DirectReview({projectId,openHistory}:{projectId:string;openHistory:(id:string)=>void}) {
  const [retain,setRetain]=useState(false);
  const [model,setModel]=useState('');
  const [attempt,setAttempt]=useState(0);
  const [paste,setPaste]=useState(false);
  const [file,setFile]=useState<File>();
  const [code,setCode]=useState('');
  const [spec,setSpec]=useState('');
  const [paths,setPaths]=useState<string[]>([]);
  const [result,setResult]=useState<Result>();
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(false);
  function reset(){setPaths([]);setResult(undefined);setError('')}
  async function run(preview:boolean){
    const typeName=code.match(/^\s*public\s+(?:(?:final|abstract|sealed|strictfp)\s+)*(?:class|record|interface|enum)\s+([\w$]+)/m)?.[1];
    const source=paste?new File([code],(typeName||'Source')+'.java'):file;
    if(!source || !source.size || (paste&&!code.trim()))return setError('Hãy chọn tệp hoặc dán mã Java.');
    if(source.size>5242880)return setError('Tệp vượt quá 5 MiB.');
    const form=new FormData();
    form.set('file',source);
    form.set('spec',spec);form.set('retainSource',String(retain));
    form.set('preview',String(preview));
    if(!preview&&model)form.set('model',model);
    setBusy(true);setError('');
    try{
      const {data}=await api.call('directReview',{projectId},form);
      if(preview)setPaths(data.paths);
      else setResult(data);
    }catch(e){setError(e instanceof Error?e.message:'Không phân tích được mã.')}
    finally{setBusy(false);if(!preview)setAttempt(n=>n+1)}
  }
  function download(){
    const url=URL.createObjectURL(new Blob([json(result)],{type:'application/json'}));
    const a=document.createElement('a');
    a.href=url;a.download='specguard-review.json';a.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
  }
  if(!projectId)return <p className="notice">Hãy chọn dự án trong Danh sách dự án trước.</p>;
  return <section className="panel operation direct">
    <h2>Phân tích mã Java</h2>
    <fieldset disabled={busy}>
      <div className="actions">
        <button aria-pressed={!paste} onClick={()=>{setPaste(false);reset()}}>Tải tệp</button>
        <button aria-pressed={paste} onClick={()=>{setPaste(true);setFile(undefined);reset()}}>Dán mã</button>
      </div>
      {paste?<label>Mã Java<textarea rows={10} spellCheck={false} value={code}
        placeholder="public class WalletDemo { ... }" onChange={e=>{setCode(e.target.value);reset()}}/></label>:
        <label>Tệp Java hoặc ZIP<input type="file" accept=".java,.zip" onChange={e=>{setFile(e.target.files?.[0]);reset()}}/></label>}
      <small>UTF-8 · Tệp tối đa 5 MiB · ZIP tối đa 500 mục, 8 MiB sau giải nén · Tối đa 50 tệp Java, 120.000 byte mã.</small>
      <label>Đặc tả nghiệp vụ (tùy chọn)
        <textarea rows={3} value={spec} maxLength={5000} placeholder="Ví dụ: Cho phép rút toàn bộ số dư. Từ chối số tiền không dương."
          onChange={e=>{setSpec(e.target.value);reset()}}/></label>
      <label className="verify"><input type="checkbox" checked={retain} onChange={e=>setRetain(e.target.checked)}/> Lưu mã Java trong dự án để chạy JUnit sau khi duyệt test</label>
      {!paths.length?<button className="primary" onClick={()=>run(true)}>Xem trước</button>:
        <><strong>{paths.length} tệp Java sẽ gửi cùng đặc tả đến Gemini</strong>
        <pre>{paths.join('\n')}</pre>
        {!result&&<GeminiChoice key={attempt} projectId={projectId} value={model} onChange={setModel}/>}
        <p>Loại bỏ mật khẩu, khóa API và dữ liệu riêng tư trước khi gửi. Kết quả và đặc tả sẽ được lưu cho thành viên dự án. Mỗi lần phân tích dùng một lượt AI.</p>
        {!result&&<button className="primary" onClick={()=>run(false)}>Phân tích và sinh test</button>}</>}
    </fieldset>
    {busy&&<p role="status">{paths.length?'Đang chờ Gemini trả kết quả…':'Đang kiểm tra mã…'}</p>}
    {error&&<p role="alert" className="notice error">{error}</p>}
    {result&&<article>
      <button className="primary" onClick={()=>openHistory(result.reviewId)}>Mở trong Test Laboratory</button> <button onClick={download}>Tải kết quả JSON</button>
      <h3>Rủi ro {result.risk}/100</h3><p>{result.summary}</p>
      <h3>Phát hiện ({result.findings.length})</h3>
      {result.findings.map((f,i)=><p key={i}><b>{String(f.severity)} · {String(f.path)}:{String(f.line)}</b> {String(f.message)}</p>)}
      <h3>Dữ liệu kiểm thử ({result.tests.length})</h3>
      <p>Đề xuất của AI chưa được chạy. Kiểm tra trước khi sử dụng. Đã lưu vào Test Laboratory.</p>
      {result.tests.map((t,i)=><details key={i} open={i===0}><summary>{String(t.title)}</summary>
        Đầu vào<pre>{json(t.input)}</pre>Kết quả mong đợi<pre>{json(t.expected)}</pre>
        JUnit 5<pre>{String(t.code)}</pre></details>)}
    </article>}
  </section>
}
