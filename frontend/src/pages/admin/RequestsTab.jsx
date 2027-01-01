import { useEffect, useState } from 'react';
import { api } from '../../api.js';
import { useStore } from '../../store.jsx';

const STATUSES = ['SUBMITTED', 'APPROVED', 'REJECTED', 'ADDED'];

function RequestRow({ request, onSaved }) {
  const { notify } = useStore();
  const [status, setStatus] = useState(request.status);
  const [note, setNote] = useState(request.adminNote || '');
  const [busy, setBusy] = useState(false);
  const changed = status !== request.status || note.trim() !== (request.adminNote || '');

  async function save() {
    setBusy(true);
    try {
      onSaved(await api(`/api/admin/book-requests/${request.id}`, { method: 'PUT', body: { status, adminNote: note } }));
      notify('Request updated');
    } catch (e) {
      notify(e.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="panel">
      <div className="row-between">
        <strong>{request.title}</strong>
        <span className={`status ${request.status.toLowerCase()}`}>{request.status}</span>
      </div>
      <div className="muted">by {request.author}{request.isbn && <> · ISBN {request.isbn}</>}</div>
      <div className="muted">{request.verified ? '✔ ' : '⚠ '}{request.verificationNote}</div>
      <div className="muted">Requested by {request.requesterName} ({request.requesterEmail})</div>
      <div className="row">
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
        <input value={note} onChange={(e) => setNote(e.target.value)} maxLength={500}
               placeholder="Note for the customer (optional)" style={{ flex: 1 }} />
        <button className="btn" onClick={save} disabled={busy || !changed}>Save</button>
      </div>
    </div>
  );
}

/** Customers' requests for books the store does not carry. */
export default function RequestsTab() {
  const [filter, setFilter] = useState('');
  const [requests, setRequests] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setRequests(null);
    api(`/api/admin/book-requests${filter ? `?status=${filter}` : ''}`)
      .then(setRequests).catch((e) => setError(e.message));
  }, [filter]);

  const replace = (updated) => setRequests(
    requests.map((r) => (r.id === updated.id ? updated : r)).filter((r) => !filter || r.status === filter),
  );

  return (
    <div>
      <div className="row">
        <label>Status{' '}
          <select value={filter} onChange={(e) => setFilter(e.target.value)}>
            <option value="">All</option>
            {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
        </label>
      </div>
      {error && <p className="error">{error}</p>}
      {!requests ? <p className="loading">Loading…</p> : requests.length === 0 ? (
        <p className="muted">No requests.</p>
      ) : requests.map((r) => <RequestRow key={`${r.id}-${r.updatedAt}`} request={r} onSaved={replace} />)}
    </div>
  );
}
