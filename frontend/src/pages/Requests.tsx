import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Search } from 'lucide-react'
import { api } from '../api'
import { Status } from './Dashboard'

export function Requests(){
 const [rows,setRows]=useState<any[]>([]);const [q,setQ]=useState('');const [status,setStatus]=useState('ALL');const [error,setError]=useState('')
 const navigate=useNavigate()
 useEffect(()=>{api.mine().then(setRows).catch(e=>setError(e.message))},[])
 const filtered=rows.filter(r=>(status==='ALL'||r.status===status)&&(`${r.resourceName} ${r.resourceType}`.toLowerCase().includes(q.toLowerCase())))
 return <div><div className="page-head"><div><span className="eyebrow">History</span><h1>My requests</h1></div></div>
 {error&&<div className="alert error">{error}</div>}
 <div className="toolbar"><div className="search"><Search size={17}/><input value={q} onChange={e=>setQ(e.target.value)} placeholder="Search requests"/></div><select value={status} onChange={e=>setStatus(e.target.value)}><option>ALL</option><option>PENDING</option><option>APPROVED</option><option>REJECTED</option></select></div>
 <div className="card">{filtered.length?<table><thead><tr><th>ID</th><th>Resource</th><th>Type</th><th>Status</th><th>Submitted</th></tr></thead><tbody>{filtered.map(r=><tr className="clickable" key={r.id} onClick={()=>navigate(`/requests/${r.id}`)}><td>#{r.id}</td><td>{r.resourceName}</td><td>{r.resourceType}</td><td><Status status={r.status}/></td><td>{new Date(r.requestedAt).toLocaleDateString()}</td></tr>)}</tbody></table>:<div className="empty">No matching requests</div>}</div></div>
}
