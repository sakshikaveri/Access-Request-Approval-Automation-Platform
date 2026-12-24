import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { CheckCircle2, Clock3, TriangleAlert, UserRound } from 'lucide-react'
import { api } from '../api'
import { Status } from './Dashboard'

export function RequestDetail(){
 const {id}=useParams();const [data,setData]=useState<any>(null);const [error,setError]=useState('')
 useEffect(()=>{if(id)api.details(id).then(setData).catch(e=>setError(e.message))},[id])
 if(error)return <div className="alert error">{error}</div>;if(!data)return <div className="loading">Loading request…</div>
 const deadline=data.currentStage?.deadline?new Date(data.currentStage.deadline):null
 return <div><div className="page-head"><div><span className="eyebrow">Request #{data.id}</span><h1>{data.resourceName}</h1></div><Status status={data.status}/></div>
 <div className="detail-grid"><div className="card">
  <h3>Request information</h3><dl className="details"><dt>Type</dt><dd>{data.resourceType}</dd><dt>Requester</dt><dd>{data.requester.name}</dd><dt>Submitted</dt><dd>{new Date(data.requestedAt).toLocaleString()}</dd><dt>Justification</dt><dd>{data.justification}</dd></dl>
 </div><div className="card"><h3>Approval workflow</h3>{data.stages?.length?<div className="stage-list">{data.stages.map((s:any)=><div className="stage-row" key={s.id}> <div className={`stage-icon ${String(s.status).toLowerCase()} ${s.escalated?'escalated':''}`}>{s.status==='APPROVED'?<CheckCircle2/>:<Clock3/>}</div><div><strong>{s.name}</strong><span>{s.assignedApprover} · {s.status}</span>{deadline&&s.status==='PENDING'&&<small>{deadline.toLocaleString()}</small>}</div>{s.escalated&&<TriangleAlert className="warning" size={18}/>}</div>)}</div>:<div className="empty">No staged workflow</div>}</div></div>
 <div className="card timeline-card"><h3>Activity timeline</h3>{data.timeline?.length?<div className="timeline">{data.timeline.map((e:any,i:number)=><div className="timeline-row" key={i}><span className="dot"/><div><strong>{e.type}</strong><p>{e.actor}{e.stage?' · '+e.stage:''}</p>{e.remarks&&<small>{e.remarks}</small>}</div><time>{new Date(e.timestamp).toLocaleString()}</time></div>)}</div>:<div className="empty">No activity recorded</div>}</div></div>
}
