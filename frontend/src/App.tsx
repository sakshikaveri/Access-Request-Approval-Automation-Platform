import { useEffect, useState } from 'react'
import { Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import { Bell, LayoutDashboard, FilePlus2, FileClock, ClipboardCheck, Settings2, ScrollText, UserRound, LogOut, Menu, ShieldCheck } from 'lucide-react'
import { api } from './api'
import { AuthPage } from './pages/Auth'
import { Dashboard } from './pages/Dashboard'
import { Requests } from './pages/Requests'
import { RequestDetail } from './pages/RequestDetail'
import { SubmitRequest } from './pages/SubmitRequest'
import { ApproverQueue } from './pages/ApproverQueue'
import { Workflows } from './pages/Workflows'
import { Audit } from './pages/Audit'
import { Notifications } from './pages/Notifications'
import { Profile } from './pages/Profile'

export default function App() {
  const [profile, setProfile] = useState<any>(null)
  const [loading, setLoading] = useState(true)
  const [mobile, setMobile] = useState(false)
  const navigate = useNavigate()
  const token = localStorage.getItem('accessflow.token')

  useEffect(() => {
    if (!token) { setLoading(false); return }
    api.profile().then(setProfile).catch(() => localStorage.removeItem('accessflow.token')).finally(() => setLoading(false))
  }, [token])

  if (loading) return <div className="loading">Loading AccessFlow…</div>
  if (!token) return <Routes><Route path="/login" element={<AuthPage />} /><Route path="/register" element={<AuthPage register />} /><Route path="*" element={<Navigate to="/login" />} /></Routes>

  const admin = profile?.role === 'ROLE_ADMIN'
  const items = [
    { to: '/', label: 'Dashboard', icon: LayoutDashboard },
    { to: '/submit', label: 'Submit request', icon: FilePlus2 },
    { to: '/requests', label: 'My requests', icon: FileClock },
  ]
  if (admin || profile?.role === 'ROLE_APPROVER') items.push({ to: '/queue', label: 'Approver queue', icon: ClipboardCheck })
  if (admin) items.push(
    { to: '/admin', label: 'Admin dashboard', icon: ShieldCheck },
    { to: '/workflows', label: 'Workflows', icon: Settings2 },
    { to: '/audit', label: 'Audit logs', icon: ScrollText }
  )
  items.push({ to: '/notifications', label: 'Notifications', icon: Bell }, { to: '/profile', label: 'Profile', icon: UserRound })

  const logout = () => { localStorage.removeItem('accessflow.token'); setProfile(null); navigate('/login') }

  return <div className="app-shell">
    <aside className={mobile ? 'sidebar open' : 'sidebar'}>
      <button className="brand" onClick={() => navigate('/')}><span className="brand-mark">A</span><span>AccessFlow</span></button>
      <nav>{items.map(({ to, label, icon: Icon }) => <a key={to} href={to} onClick={(e) => { e.preventDefault(); navigate(to); setMobile(false) }}><Icon size={18}/><span>{label}</span></a>)}</nav>
      <button className="logout" onClick={logout}><LogOut size={18}/>Logout</button>
    </aside>
    <main><header className="topbar"><button className="menu" onClick={() => setMobile(!mobile)}><Menu/></button><div><strong>{profile?.name || 'AccessFlow'}</strong><span>{profile?.role?.replace('ROLE_', '')}</span></div></header>
      <div className="content">
        <Routes>
          <Route path="/" element={<Dashboard admin={admin}/>} />
          <Route path="/submit" element={<SubmitRequest/>}/>
          <Route path="/requests" element={<Requests/>}/>
          <Route path="/requests/:id" element={<RequestDetail/>}/>
          <Route path="/queue" element={<ApproverQueue/>}/>
          <Route path="/admin" element={<Dashboard admin/>}/>
          <Route path="/workflows" element={admin ? <Workflows/> : <Navigate to="/"/>}/>
          <Route path="/audit" element={admin ? <Audit/> : <Navigate to="/"/>}/>
          <Route path="/notifications" element={<Notifications/>}/>
          <Route path="/profile" element={<Profile profile={profile}/>}/>
          <Route path="*" element={<Navigate to="/"/>}/>
        </Routes>
      </div>
    </main>
  </div>
}
