import { FormEvent, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ShieldCheck } from 'lucide-react'
import { api } from '../api'

export function AuthPage({ register = false }: { register?: boolean }) {
  const [name,setName]=useState(''); const [email,setEmail]=useState(''); const [password,setPassword]=useState('')
  const [error,setError]=useState(''); const [busy,setBusy]=useState(false); const navigate=useNavigate()
  const submit=async(e:FormEvent)=>{e.preventDefault();setBusy(true);setError('');try{
    if(register){await api.signup(name,email,password);navigate('/login')}
    else{const data=await api.login(email,password);localStorage.setItem('accessflow.token',data.token);window.location.href='/'}
  }catch(e:any){setError(e.message)}finally{setBusy(false)}}
  return <div className="auth-page"><div className="auth-card"><div className="auth-brand"><ShieldCheck/><b>AccessFlow</b></div>
    <h1>{register?'Create your account':'Welcome back'}</h1><p>{register?'Request and manage access securely':'Sign in to your workspace'}</p>
    {error&&<div className="alert error">{error}</div>}
    <form onSubmit={submit}>
      {register&&<label>Full name<input value={name} onChange={e=>setName(e.target.value)} required/></label>}
      <label>Email<input type="email" value={email} onChange={e=>setEmail(e.target.value)} required/></label>
      <label>Password<input type="password" value={password} onChange={e=>setPassword(e.target.value)} required minLength={6}/></label>
      <button className="primary" disabled={busy}>{busy?'Please wait…':register?'Create account':'Sign in'}</button>
    </form>
    <button className="link" onClick={()=>navigate(register?'/login':'/register')}>{register?'Already have an account? Sign in':'New to AccessFlow? Create account'}</button>
  </div></div>
}
