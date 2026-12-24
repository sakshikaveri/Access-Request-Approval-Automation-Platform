import { useEffect, useState } from 'react'
import { api } from '../api'
export function Audit(){
 const [rows,setRows]=useState<any[]>([]);const [error,setError]=useState('')
 useEffect(()=>{api.audit().then(setRows).catch(e=>setError(e.message))},[])
 return <div><div className="page-head"><div><span className="eyebrow">Security</span><h1>Audit logs</h1></div></div>{error&&<div className="alert error">{error}</div>}
 <div className="card">{rows.length?<table><thead><tr><th>Timestamp</th><th>Action</th><th>Actor</th><th>Request</th><th>Details</th></tr></thead><tbody>{rows.map(r=><tr key={r.id}><td>{new Date(r.timestamp).toLocaleString()}</td><td><code>{r.action}</code></td><td>{r.actor}</td><td>{r.requestId?`#${r.requestId}`:'-'}</td><td>{r.details}</td></tr>)}</tbody></table>:<div className="empty">No audit events</div>}</div></div>
}
