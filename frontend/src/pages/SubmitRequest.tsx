import { FormEvent, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'

export function SubmitRequest(){
 const [resourceType,setType]=useState('VPN');const [resourceName,setName]=useState('');const [justification,setJustification]=useState('')
 const [error,setError]=useState('');const [success,setSuccess]=useState('');const navigate=useNavigate()
 const submit=async(e:FormEvent)=>{e.preventDefault();setError('');try{const r=await api.submit({resourceType,resourceName,justification});setSuccess(`Request #${r.id} submitted`);setTimeout(()=>navigate(`/requests/${r.id}`),500)}catch(e:any){setError(e.message)}}
 return <div><div className="page-head"><div><span className="eyebrow">Access request</span><h1>Submit a request</h1></div></div>
 <div className="card form-card">{error&&<div className="alert error">{error}</div>}{success&&<div className="alert success">{success}</div>}
 <form onSubmit={submit}><label>Resource type<select value={resourceType} onChange={e=>setType(e.target.value)}><option>VPN</option><option>DATABASE</option><option>TOOL</option></select></label>
 <label>Resource name<input value={resourceName} onChange={e=>setName(e.target.value)} required placeholder="e.g. Production Reporting DB"/></label>
 <label>Business justification<textarea value={justification} onChange={e=>setJustification(e.target.value)} required minLength={10} placeholder="Explain the business need and duration"/></label>
 <button className="primary">Submit request</button></form></div></div>
}
