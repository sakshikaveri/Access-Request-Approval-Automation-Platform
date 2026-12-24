import { useEffect, useState } from 'react'
import { api } from '../api'

export function Workflows(){
 const [rows,setRows]=useState<any[]>([]);const [resourceType,setType]=useState('DATABASE');const [department,setDepartment]=useState('GENERAL')
 const [stages,setStages]=useState([{name:'Team Lead',approver:'lead.approver@accessflow.local',backupApprover:'backup.approver@accessflow.local',slaHours:24},{name:'Database Owner',approver:'db.owner@accessflow.local',backupApprover:'backup.approver@accessflow.local',slaHours:24}])
 const [error,setError]=useState('');const [success,setSuccess]=useState('')
 const load=()=>api.workflows().then(setRows).catch(e=>setError(e.message));useEffect(()=>{load()},[])
 const save=async()=>{setError('');try{await api.saveWorkflow({resourceType,department,stages});setSuccess('Workflow saved');load()}catch(e:any){setError(e.message)}}
 const edit=(i:number,key:string,value:any)=>setStages(s=>s.map((x,j)=>j===i?{...x,[key]:value}:x))
 return <div><div className="page-head"><div><span className="eyebrow">Configuration</span><h1>Workflow rules</h1></div></div>
 {error&&<div className="alert error">{error}</div>} {success&&<div className="alert success">{success}</div>}
 <div className="workflow-layout"><div className="card rule-editor"><h3>Routing rule</h3><label>Resource type<select value={resourceType} onChange={e=>setType(e.target.value)}><option>VPN</option><option>DATABASE</option><option>TOOL</option></select></label><label>Department<input value={department} onChange={e=>setDepartment(e.target.value)}/></label>
 <h3>Ordered stages</h3>{stages.map((s,i)=><div className="stage-editor" key={i}><b>{i+1}</b><input value={s.name} onChange={e=>edit(i,'name',e.target.value)} placeholder="Stage name"/><input value={s.approver} onChange={e=>edit(i,'approver',e.target.value)} placeholder="Approver email"/><input value={s.backupApprover} onChange={e=>edit(i,'backupApprover',e.target.value)} placeholder="Backup email"/><input type="number" min="1" value={s.slaHours} onChange={e=>edit(i,'slaHours',Number(e.target.value))} placeholder="SLA hours"/></div>)}
 <div className="actions"><button className="secondary" onClick={()=>setStages(s=>[...s,{name:'New stage',approver:'',backupApprover:'',slaHours:24}])}>Add stage</button><button className="primary" onClick={save}>Save workflow</button></div></div>
 <div className="card"><h3>Active rules</h3>{rows.length?<div className="rule-list">{rows.map(r=><div className="rule-row" key={r.id}><div><b>{r.resourceType}</b><span>{r.department}</span></div><div>{r.stages.map((s:any)=><small key={s.id}>{s.order}. {s.name} · {s.slaHours}h</small>)}</div></div>)}</div>:<div className="empty">No workflow rules</div>}</div></div></div>
}
