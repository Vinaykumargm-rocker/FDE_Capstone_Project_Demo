import { useEffect, useMemo, useState } from 'react';
import { api } from '../../api.js';
import { useStore } from '../../store.jsx';
import { money } from '../../format.js';

const FORMATS = ['PAPERBACK', 'HARDCOVER', 'EBOOK'];
const EMPTY = {
  title: '', description: '', format: 'PAPERBACK', language: 'English', price: '', publisher: '', coverUrl: '',
  stock: 0, deliveryDays: 5, authorId: '', categoryIds: [],
};

/** Add and edit books. Deleting is not offered: past orders keep a snapshot, and the API has no delete. */
export default function BooksTab() {
  const { notify } = useStore();
  const [books, setBooks] = useState(null);
  const [authors, setAuthors] = useState([]);
  const [categories, setCategories] = useState([]);
  const [query, setQuery] = useState('');
  const [editing, setEditing] = useState(null); // null = closed, 'new' or a book id
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => api('/api/admin/books').then(setBooks).catch((e) => setError(e.message));
  useEffect(() => {
    load();
    api('/api/authors').then(setAuthors).catch((e) => setError(e.message));
    api('/api/categories').then(setCategories).catch((e) => setError(e.message));
  }, []);

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return (books || []).filter((b) => !q || `${b.title} ${b.authorName}`.toLowerCase().includes(q));
  }, [books, query]);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const toggleCategory = (id) => setForm({
    ...form,
    categoryIds: form.categoryIds.includes(id) ? form.categoryIds.filter((c) => c !== id) : [...form.categoryIds, id],
  });

  function open(book) {
    setError('');
    if (!book) {
      setForm(EMPTY);
      setEditing('new');
      return;
    }
    setForm({
      title: book.title, description: book.description || '', format: book.format, language: book.language,
      price: book.price, publisher: book.publisher || '', coverUrl: book.coverUrl || '', stock: book.stock,
      deliveryDays: book.deliveryDays, authorId: book.authorId, categoryIds: book.categoryIds,
    });
    setEditing(book.id);
  }

  async function save(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = {
        ...form,
        price: Number(form.price),
        stock: Number(form.stock),
        deliveryDays: Number(form.deliveryDays),
        authorId: Number(form.authorId) || null,
        publisher: form.publisher || null,
        coverUrl: form.coverUrl || null,
        description: form.description || null,
      };
      if (editing === 'new') await api('/api/admin/books', { method: 'POST', body });
      else await api(`/api/admin/books/${editing}`, { method: 'PUT', body });
      notify(editing === 'new' ? 'Book added' : 'Book updated');
      setEditing(null);
      await load();
    } catch (err) {
      setError(err.status === 409 ? 'This book was just changed by a purchase or another admin. Reload and try again.' : err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <div className="row">
        <input placeholder="Search title or author" value={query} onChange={(e) => setQuery(e.target.value)} />
        <button className="btn" onClick={() => open(null)}>Add book</button>
      </div>

      {editing !== null && (
        <form className="panel form two-col" onSubmit={save}>
          <h3 className="span2">{editing === 'new' ? 'Add a book' : 'Edit book'}</h3>
          <label className="span2">Title<input value={form.title} onChange={set('title')} maxLength={255} /></label>
          <label>Author
            <select value={form.authorId} onChange={set('authorId')}>
              <option value="">Select author</option>
              {authors.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </select>
          </label>
          <label>Format
            <select value={form.format} onChange={set('format')}>
              {FORMATS.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
          </label>
          <label>Language<input value={form.language} onChange={set('language')} maxLength={50} /></label>
          <label>Price<input type="number" min="0.01" step="0.01" value={form.price} onChange={set('price')} /></label>
          <label>Stock<input type="number" min="0" value={form.stock} onChange={set('stock')} /></label>
          <label>Delivery days<input type="number" min="1" max="60" value={form.deliveryDays} onChange={set('deliveryDays')} /></label>
          <label>Publisher<input value={form.publisher} onChange={set('publisher')} maxLength={100} /></label>
          <label>Cover URL<input value={form.coverUrl} onChange={set('coverUrl')} maxLength={255} /></label>
          <label className="span2">Description
            <textarea rows={3} value={form.description} onChange={set('description')} maxLength={1000} />
          </label>
          <fieldset className="span2 checks">
            <legend>Categories (at least one)</legend>
            {categories.map((c) => (
              <label key={c.id} className="inline">
                <input type="checkbox" checked={form.categoryIds.includes(c.id)} onChange={() => toggleCategory(c.id)} />
                {c.name}{c.membersOnly ? ' (members)' : ''}
              </label>
            ))}
          </fieldset>
          {error && <p className="error span2">{error}</p>}
          <div className="row span2">
            <button className="btn" disabled={busy}>{busy ? 'Saving…' : 'Save'}</button>
            <button type="button" className="btn secondary" onClick={() => setEditing(null)}>Cancel</button>
          </div>
        </form>
      )}
      {editing === null && error && <p className="error">{error}</p>}

      {!books ? <p className="loading">Loading…</p> : (
        <table className="admin-table">
          <thead><tr><th>Title</th><th>Author</th><th>Format</th><th>Price</th><th>Stock</th><th>Sold</th><th>Categories</th><th /></tr></thead>
          <tbody>
            {shown.map((b) => (
              <tr key={b.id}>
                <td>{b.title}</td><td>{b.authorName}</td><td>{b.format}</td><td>{money(b.price)}</td>
                <td className={b.stock === 0 ? 'error' : ''}>{b.stock}</td><td>{b.copiesSold}</td>
                <td className="muted">{b.categories.join(', ')}</td>
                <td><button className="link-btn" onClick={() => open(b)}>Edit</button></td>
              </tr>
            ))}
            {shown.length === 0 && <tr><td colSpan={8} className="muted">No books.</td></tr>}
          </tbody>
        </table>
      )}
    </div>
  );
}
