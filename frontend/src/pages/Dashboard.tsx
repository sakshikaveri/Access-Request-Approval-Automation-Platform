import { useEffect, useState } from 'react'
import { PieChart, Pie, Cell, ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip } from 'recharts'
import { api } from '../api'

export function Dashboard({admin}:{admin:boolean}) {
 const [data,setData]=useState<any>(null);const [error,setError]=useState('')
 useEffect(()=>{(admin?api.adminDashboard():api.dashboard()).then(setData).catch(e=>setError(e.message))},[admin])
 if(error)return <div className="alert error">{error}</div>;if(!data)return <div className="loading">Loading dashboard…</div>
 const cards=[['Total',data.total],['Pending',data.pending],['Approved',data.approved],['Rejected',data.rejected]]
 return <div><div className="page-head"><div><span className="eyebrow">{admin?'Operations':'Overview'}</span><h1>{admin?'Admin dashboard':'My dashboard'}</h1></div></div>
 <div className="stats-grid">{cards.map(([label,value])=><div className="stat-card" key={label as string}><span>{label}</span><strong>{value}</strong></div>)}</div>
 {admin?<div className="chart-grid">
  <div className="card"><h3>Resource distribution</h3><div className="chart">{data.distribution?.length?<ResponsiveContainer><PieChart><Pie data={data.distribution} dataKey="value" nameKey="name" innerRadius={55} outerRadius={82}>{data.distribution.map((_:any,i:number)=><Cell key={i} fill={['#2563eb','#0ea5e9','#7c3aed'][i%3]}/>)}</Pie><Tooltip/></PieChart></ResponsiveContainer>:<div className="empty">No request data</div>}</div></div>
  <div className="card"><h3>Bottleneck stages</h3><div className="chart">{data.bottlenecks?.length?<ResponsiveContainer><BarChart data={data.bottlenecks}><XAxis dataKey="name"/><YAxis/><Tooltip/><Bar dataKey="value" fill="#2563eb" radius={[4,4,0,0]}/></BarChart></ResponsiveContainer>:<div className="empty">No pending stages</div>}</div></div>
  <div className="card metrics"><h3>Service levels</h3><p><span>Average decision</span><strong>{data.averageDecisionHours} h</strong></p><p><span>SLA compliance</span><strong>{data.slaCompliance}%</strong></p><p><span>Overdue stages</span><strong>{data.overdue}</strong></p></div>
 </div>:<div className="card"><h3>Recent requests</h3>{data.recent?.length?<table><thead><tr><th>Request</th><th>Resource</th><th>Status</th></tr></thead><tbody>{data.recent.map((r:any)=><tr key={r.id}><td>#{r.id}</td><td>{r.resourceName}</td><td><Status status={r.status}/></td></tr>)}</tbody></table>:<div className="empty">No requests yet</div>}</div>}
 </div>
}
export function Status({status}:{status:string}){return <span className={`badge ${String(status).toLowerCase()}`}>{status}</span>}
