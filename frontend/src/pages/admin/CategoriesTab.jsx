import { useEffect, useState } from 'react';
import { api } from '../../api.js';
import { useStore } from '../../store.jsx';

const EMPTY = { name: '', membersOnly: false };

/** Add and rename categories; "members only" hides a category (and books only in it) from guests. */
export default function CategoriesTab() {
  const { notify } = useStore();
  const [categories, setCategories] = useState(null);
  const [editing, setEditing] = useState(null); // null = closed, 'new' or a category id
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => api('/api/categories').then(setCategories).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);

  function open(category) {
    setError('');
    setForm(category ? { name: category.name, membersOnly: category.membersOnly } : EMPTY);
    setEditing(category ? category.id : 'new');
  }

  async function save(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      if (editing === 'new') await api('/api/admin/categories', { method: 'POST', body: form });
      else await api(`/api/admin/categories/${editing}`, { method: 'PUT', body: form });
      notify(editing === 'new' ? 'Category added' : 'Category updated');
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
      <div className="row"><button className="btn" onClick={() => open(null)}>Add category</button></div>

      {editing !== null && (
        <form className="panel form" onSubmit={save}>
          <h3>{editing === 'new' ? 'Add a category' : 'Edit category'}</h3>
          <label>Name<input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} maxLength={100} /></label>
          <label className="inline">
            <input type="checkbox" checked={form.membersOnly}
                   onChange={(e) => setForm({ ...form, membersOnly: e.target.checked })} />
            Members only (hidden from guests)
          </label>
          {error && <p className="error">{error}</p>}
          <div className="row">
            <button className="btn" disabled={busy}>{busy ? 'Saving…' : 'Save'}</button>
            <button type="button" className="btn secondary" onClick={() => setEditing(null)}>Cancel</button>
          </div>
        </form>
      )}
      {editing === null && error && <p className="error">{error}</p>}

      {!categories ? <p className="loading">Loading…</p> : (
        <table className="admin-table">
          <thead><tr><th>Name</th><th>Visibility</th><th /></tr></thead>
          <tbody>
            {categories.map((c) => (
              <tr key={c.id}>
                <td>{c.name}</td>
                <td className="muted">{c.membersOnly ? 'Members only' : 'Everyone'}</td>
                <td><button className="link-btn" onClick={() => open(c)}>Edit</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
