import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'

export function ApproverQueue(){
 const [rows,setRows]=useState<any[]>([]);const [error,setError]=useState('');const [busy,setBusy]=useState<number|null>(null);const navigate=useNavigate()
 const load=()=>api.queue().then(setRows).catch(e=>setError(e.message));useEffect(()=>{load()},[])
 const decide=async(e:React.MouseEvent,id:number,action:'approve'|'reject')=>{e.stopPropagation();const note=window.prompt(action==='approve'?'Approval remarks':'Decision remarks');if(note===null)return;setBusy(id);try{await api.decide(id,action,note||'');await load()}catch(e:any){setError(e.message)}finally{setBusy(null)}}
 return <div><div className="page-head"><div><span className="eyebrow">Approvals</span><h1>Approver queue</h1></div></div>
 {error&&<div className="alert error">{error}</div>}<div className="card">{rows.length?<table><thead><tr><th>Request</th><th>Requester</th><th>Stage</th><th>SLA deadline</th><th>Status</th><th></th></tr></thead><tbody>{rows.map(r=><tr className="clickable" key={r.id} onClick={()=>navigate(`/requests/${r.id}`)}><td>#{r.id}<small>{r.resourceName}</small></td><td>{r.requester}</td><td>{r.stage}</td><td>{r.deadline?new Date(r.deadline).toLocaleString():'-'}</td><td>{r.escalated?<span className="badge rejected">Escalated</span>:<span className="badge pending">Due</span>}</td><td className="actions"><button className="approve" disabled={busy===r.id} onClick={e=>decide(e,r.id,'approve')}>Approve</button><button className="reject" disabled={busy===r.id} onClick={e=>decide(e,r.id,'reject')}>Reject</button></td></tr>)}</tbody></table>:<div className="empty">No requests awaiting your decision</div>}</div></div>
}
