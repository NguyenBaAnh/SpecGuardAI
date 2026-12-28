import React,{useEffect,useState} from 'react';
import {api} from './api';

type Status={model:string;alternatives?:string[];quota:number;remaining:number;unavailable:number;warning?:string};
export default function GeminiChoice({projectId,value,onChange}:{projectId:string;value:string;onChange:(model:string)=>void}){
  const [status,setStatus]=useState<Status>();
  const [error,setError]=useState('');
  useEffect(()=>{
    if(!projectId)return;
    let live=true;
    api.call('geminiStatus',{projectId}).then(r=>{if(live)setStatus(r.data)})
      .catch(e=>{if(live)setError(e.message)});
    return ()=>{live=false};
  },[projectId]);
  return <div className="field">
    <label htmlFor="gemini-model">Mô hình Gemini cho lần phân tích này</label>
    <select id="gemini-model" value={value} onChange={e=>onChange(e.target.value)}>
      <option value="">Mặc định {status?.model}</option>
      {status?.alternatives?.map(model=><option key={model} value={model}>{model}</option>)}
    </select>
    {status?<><strong>Còn {status.remaining}/{status.quota} lượt nội bộ hôm nay</strong>
      <small>Đặt lại lúc 07:00 giờ Việt Nam. Google áp dụng hạn mức riêng. Nếu gặp lỗi 503, có thể chọn Flash-Lite nếu có trong danh sách.</small>
      {status.warning&&<small>{status.warning}</small>}</>:<small>{error||'Đang kiểm tra cấu hình…'}</small>}
  </div>
}
