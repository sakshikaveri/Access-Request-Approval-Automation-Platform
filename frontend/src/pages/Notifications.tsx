import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
export function Notifications(){
 const [rows,setRows]=useState<any[]>([]);const [error,setError]=useState('');const navigate=useNavigate()
 const load=()=>api.notifications().then(setRows).catch(e=>setError(e.message));useEffect(()=>{load()},[])
 const open=async(r:any)=>{if(!r.read)await api.readNotification(r.id);if(r.requestId)navigate(`/requests/${r.requestId}`);else load()}
 return <div><div className="page-head"><div><span className="eyebrow">Inbox</span><h1>Notifications</h1></div></div>{error&&<div className="alert error">{error}</div>}
 <div className="card notification-list">{rows.length?rows.map(r=><button className={r.read?'notification read':'notification'} key={r.id} onClick={()=>open(r)}><span className="dot"/><div><strong>{r.title}</strong><p>{r.message}</p></div><time>{new Date(r.createdAt).toLocaleString()}</time></button>):<div className="empty">You are all caught up</div>}</div></div>
}
