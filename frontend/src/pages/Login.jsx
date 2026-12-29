import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { useStore } from '../store.jsx';

export default function Login() {
  const { startSession, notify } = useStore();
  const navigate = useNavigate();
  const location = useLocation();
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = mode === 'login' ? { email: form.email, password: form.password } : form;
      const auth = await api(`/api/auth/${mode}`, { method: 'POST', body });
      await startSession(auth);
      notify(`Welcome, ${auth.user.name}`);
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="panel narrow">
      <div className="tabs">
        <button className={mode === 'login' ? 'active' : ''} onClick={() => setMode('login')}>Login</button>
        <button className={mode === 'register' ? 'active' : ''} onClick={() => setMode('register')}>Register</button>
      </div>
      <form onSubmit={submit} className="form">
        {mode === 'register' && (
          <label>Name<input value={form.name} onChange={set('name')} maxLength={100} required /></label>
        )}
        <label>Email<input type="email" value={form.email} onChange={set('email')} maxLength={254} required /></label>
        <label>
          Password
          <input
            type="password" value={form.password} onChange={set('password')} minLength={8} maxLength={72} required
            {...(mode === 'register' && {
              pattern: '(?=.*[A-Za-z])(?=.*\\d).{8,72}',
              title: '8-72 characters with at least one letter and one digit',
            })}
          />
        </label>
        {mode === 'register' && <p className="muted small">8-72 characters, at least one letter and one digit.</p>}
        {error && <p className="error">{error}</p>}
        <button className="btn" disabled={busy}>{mode === 'login' ? 'Login' : 'Create account'}</button>
      </form>
    </div>
  );
}
