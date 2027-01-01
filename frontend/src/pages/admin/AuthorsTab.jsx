import { useEffect, useState } from 'react';
import { api } from '../../api.js';
import { useStore } from '../../store.jsx';

const EMPTY = { name: '', bio: '', photoUrl: '' };

/** Add and edit authors (the writers shown on product pages and "My Writers"). */
export default function AuthorsTab() {
  const { notify } = useStore();
  const [authors, setAuthors] = useState(null);
  const [editing, setEditing] = useState(null); // null = closed, 'new' or an author id
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => api('/api/authors').then(setAuthors).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  function open(author) {
    setError('');
    setForm(author ? { name: author.name, bio: author.bio || '', photoUrl: author.photoUrl || '' } : EMPTY);
    setEditing(author ? author.id : 'new');
  }

  async function save(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = { name: form.name, bio: form.bio || null, photoUrl: form.photoUrl || null };
      if (editing === 'new') await api('/api/admin/authors', { method: 'POST', body });
      else await api(`/api/admin/authors/${editing}`, { method: 'PUT', body });
      notify(editing === 'new' ? 'Author added' : 'Author updated');
      setEditing(null);
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <div className="row"><button className="btn" onClick={() => open(null)}>Add author</button></div>

      {editing !== null && (
        <form className="panel form" onSubmit={save}>
          <h3>{editing === 'new' ? 'Add an author' : 'Edit author'}</h3>
          <label>Name<input value={form.name} onChange={set('name')} maxLength={100} /></label>
          <label>Photo URL<input value={form.photoUrl} onChange={set('photoUrl')} maxLength={255} /></label>
          <label>Bio<textarea rows={3} value={form.bio} onChange={set('bio')} maxLength={1000} /></label>
          {error && <p className="error">{error}</p>}
          <div className="row">
            <button className="btn" disabled={busy}>{busy ? 'Saving…' : 'Save'}</button>
            <button type="button" className="btn secondary" onClick={() => setEditing(null)}>Cancel</button>
          </div>
        </form>
      )}
      {editing === null && error && <p className="error">{error}</p>}

      {!authors ? <p className="loading">Loading…</p> : (
        <table className="admin-table">
          <thead><tr><th>Name</th><th>Bio</th><th /></tr></thead>
          <tbody>
            {authors.map((a) => (
              <tr key={a.id}>
                <td>{a.name}</td>
                <td className="muted">{a.bio}</td>
                <td><button className="link-btn" onClick={() => open(a)}>Edit</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
