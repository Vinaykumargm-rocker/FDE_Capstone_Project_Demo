import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { useStore } from '../store.jsx';

function EyeIcon({ off }) {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7S1 12 1 12z" />
      <circle cx="12" cy="12" r="3" />
      {off && <path d="M3 3l18 18" />}
    </svg>
  );
}

/** Login page (reached from the user icon in the navbar). Login first; "Register here" reveals the sign-up fields. */
export default function Login() {
  const { user, startSession, notify } = useStore();
  const navigate = useNavigate();
  const location = useLocation();
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // Someone who is already logged in has no use for this page (this also covers the moment right after a successful login).
  if (user) return <Navigate to={location.state?.from || '/'} replace />;

  const isLogin = mode === 'login';
  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });
  const switchMode = (next) => {
    setMode(next);
    setError('');
  };

  async function submit(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = isLogin ? { email: form.email, password: form.password } : form;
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
      <h2>{isLogin ? 'Login' : 'Create your account'}</h2>
      <form onSubmit={submit} className="form">
        {!isLogin && (
          <label>Name<input value={form.name} onChange={set('name')} maxLength={100} required autoFocus /></label>
        )}
        <label>
          Email
          <input type="email" value={form.email} onChange={set('email')} maxLength={254} required autoFocus={isLogin} />
        </label>
        <label>
          Password
          <span className="pw-field">
            <input
              type={showPassword ? 'text' : 'password'} value={form.password} onChange={set('password')}
              minLength={8} maxLength={72} required
              {...(!isLogin && {
                pattern: '(?=.*[A-Za-z])(?=.*\\d).{8,72}',
                title: '8-72 characters with at least one letter and one digit',
              })}
            />
            <button
              type="button" className="eye" onClick={() => setShowPassword(!showPassword)}
              aria-label={showPassword ? 'Hide password' : 'Show password'} aria-pressed={showPassword}
            >
              <EyeIcon off={showPassword} />
            </button>
          </span>
        </label>
        {!isLogin && <p className="muted small">8-72 characters, at least one letter and one digit.</p>}
        {error && <p className="error">{error}</p>}
        <button className="btn" disabled={busy}>{isLogin ? 'Login' : 'Create account'}</button>
      </form>
      <p className="switch-mode muted">
        {isLogin ? (
          <>New user? <button type="button" className="link-btn" onClick={() => switchMode('register')}>Register here</button></>
        ) : (
          <>Already registered? <button type="button" className="link-btn" onClick={() => switchMode('login')}>Login</button></>
        )}
      </p>
    </div>
  );
}
