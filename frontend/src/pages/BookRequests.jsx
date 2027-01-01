import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useStore } from '../store.jsx';

const EMPTY = { title: '', author: '', isbn: '' };

/** Customer page: ask for a book the store does not carry, and track the requests. */
export default function BookRequests() {
  const { notify } = useStore();
  const [requests, setRequests] = useState(null);
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api('/api/book-requests').then(setRequests).catch((e) => setError(e.message));
  }, []);

  const setField = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError('');
    if (!form.title.trim() || !form.author.trim() || !form.isbn.trim()) {
      setError('Title, author and ISBN are required');
      return;
    }
    setBusy(true);
    try {
      const created = await api('/api/book-requests', { method: 'POST', body: form });
      setRequests([created, ...(requests || [])]);
      setForm(EMPTY);
      notify('Request submitted');
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <h1>Request a Book</h1>
      <form className="panel form" onSubmit={submit}>
        <p className="muted">Can&apos;t find a book? Tell us and we will review the request. We check the ISBN you give.</p>
        <label>Title<input value={form.title} onChange={setField('title')} maxLength={200} /></label>
        <label>Author<input value={form.author} onChange={setField('author')} maxLength={200} /></label>
        <label>ISBN<input value={form.isbn} onChange={setField('isbn')} maxLength={20} required placeholder="978-0-14-032872-1" /></label>
        <small className="muted">
          How to find a real ISBN: look on the back cover or the copyright page of the book (a 10 or 13 digit
          number, usually printed above the barcode), or search the title on openlibrary.org or a bookseller&apos;s site.
        </small>
        {error && <p className="error">{error}</p>}
        <div><button className="btn" disabled={busy}>{busy ? 'Submitting…' : 'Submit request'}</button></div>
      </form>

      <h2>My requests</h2>
      {!requests ? <p className="loading">Loading…</p> : requests.length === 0 ? (
        <p className="muted">You have not requested any books yet.</p>
      ) : requests.map((r) => (
        <div className="panel" key={r.id}>
          <div className="row-between">
            <strong>{r.title}</strong>
            <span className={`status ${r.status.toLowerCase()}`}>{r.status}</span>
          </div>
          <div className="muted">by {r.author}{r.isbn && <> · ISBN {r.isbn}</>}</div>
          <div className="muted">{r.verified ? '✔ ' : ''}{r.verificationNote}</div>
          {r.adminNote && <div>Note from the store: {r.adminNote}</div>}
        </div>
      ))}
    </div>
  );
}
