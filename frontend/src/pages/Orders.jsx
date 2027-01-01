import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { dateTime, deliveryDate, money } from '../format.js';
import { useStore } from '../store.jsx';

const LABELS = { PENDING_PAYMENT: 'Awaiting payment', CONFIRMED: 'Confirmed', CANCELLED: 'Cancelled' };
const REASONS = {
  DAMAGED: 'Damaged', WRONG_ITEM: 'Wrong item', NOT_AS_DESCRIBED: 'Not as described', CHANGED_MIND: 'Changed my mind',
};

const pretty = (s) => s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ');

export default function Orders() {
  const [orders, setOrders] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api('/api/orders').then(setOrders).catch((e) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  if (!orders) return error ? <p className="error">{error}</p> : <p className="loading">Loading...</p>;
  if (orders.length === 0) {
    return (
      <div className="panel narrow center">
        <h2>No orders yet</h2>
        <Link className="btn" to="/">Start shopping</Link>
      </div>
    );
  }

  return (
    <div className="orders">
      <h1>My Orders</h1>
      {orders.map((o) => <OrderCard key={o.id} order={o} reload={load} />)}
    </div>
  );
}

function OrderCard({ order: o, reload }) {
  const navigate = useNavigate();
  const { notify, refreshCart, refreshUser } = useStore();
  const [shipments, setShipments] = useState([]);
  const [returns, setReturns] = useState([]);
  const [panel, setPanel] = useState(null); // 'modify' | 'return' | null

  const loadExtras = useCallback(() => {
    if (o.status !== 'CONFIRMED') return;
    api(`/api/orders/${o.id}/shipments`).then(setShipments).catch(() => {});
    api(`/api/orders/${o.id}/returns`).then(setReturns).catch(() => {});
  }, [o.id, o.status]);
  useEffect(loadExtras, [loadExtras, o.shipmentStatus]);

  async function run(action, success) {
    try {
      await action();
      if (success) notify(success);
      return true;
    } catch (e) {
      notify(e.message, 'error');
      return false;
    }
  }

  const buyAgain = () => run(async () => {
    await api(`/api/orders/${o.id}/buy-again`, { method: 'POST' });
    await refreshCart();
    navigate('/cart');
  }, 'Items added to your cart');

  async function cancel() {
    if (!window.confirm('Cancel this order?')) return;
    if (await run(() => api(`/api/orders/${o.id}/cancel`, { method: 'POST' }), 'Order cancelled')) {
      await refreshUser();
      reload();
    }
  }

  async function retryRefund(returnId) {
    if (await run(() => api(`/api/orders/${o.id}/returns/${returnId}/retry-refund`, { method: 'POST' }),
      'Refund retried')) {
      loadExtras();
    }
  }

  const forward = shipments.find((s) => s.type === 'FORWARD');
  const returnable = o.status === 'CONFIRMED' && o.shipmentStatus === 'DELIVERED'
    && o.returnableUntil && new Date(o.returnableUntil) > new Date();

  return (
    <div className="panel">
      <div className="row-between">
        <strong>Order #{o.id}</strong>
        <span className={`status ${o.status.toLowerCase()}`}>{LABELS[o.status]}</span>
      </div>
      <p className="muted small">Placed {dateTime(o.createdAt)} &middot; Total {money(o.pricing.total)}</p>
      <ul className="order-items">
        {o.items.map((i) => (
          <li key={i.bookId}>
            <Link to={`/books/${i.bookId}`}>{i.title}</Link> x {i.quantity} - {money(i.unitPrice)}
            {o.status === 'CONFIRMED' && (
              <span className="muted small"> &middot; Delivery by {deliveryDate(i.estimatedDelivery)}</span>
            )}
          </li>
        ))}
      </ul>

      {o.status === 'CONFIRMED' && (
        <p className="small">
          {forward ? (
            <>Shipment: <span className="status">{pretty(forward.status)}</span>
              <span className="muted"> &middot; {forward.carrier} {forward.trackingNumber}</span></>
          ) : (
            <span className="muted">No shipment needed (ebooks are delivered digitally).</span>
          )}
          {returnable && <span className="muted"> &middot; Returnable until {dateTime(o.returnableUntil)}</span>}
        </p>
      )}

      {returns.length > 0 && (
        <div className="returns">
          <strong className="small">Returns</strong>
          <ul className="order-items">
            {returns.map((r) => (
              <li key={r.id}>
                {r.items.map((i) => `${i.title} x ${i.quantity}`).join(', ')} - {REASONS[r.reason]}
                {' '}<span className="status">{pretty(r.status)}</span>
                {r.status === 'REFUNDED' && <span className="muted small"> &middot; Refunded {money(r.refundAmount)}</span>}
                {r.status === 'REFUND_FAILED' && (
                  <>
                    <span className="error small"> &middot; {r.lastRefundError}</span>{' '}
                    <button className="btn secondary" onClick={() => retryRefund(r.id)}>Retry refund</button>
                  </>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="row">
        {o.status === 'PENDING_PAYMENT' && (
          <>
            <Link className="btn" to={`/pay/${o.id}`}>Complete payment</Link>
            {o.modifiable && (
              <button className="btn secondary" onClick={() => setPanel(panel === 'modify' ? null : 'modify')}>
                Modify order
              </button>
            )}
          </>
        )}
        {o.status !== 'PENDING_PAYMENT' && <button className="btn secondary" onClick={buyAgain}>Buy it Again</button>}
        {returnable && forward && (
          <button className="btn secondary" onClick={() => setPanel(panel === 'return' ? null : 'return')}>
            Return items
          </button>
        )}
        {o.cancellable && <button className="btn danger" onClick={cancel}>Cancel order</button>}
        {o.status === 'CONFIRMED' && o.cancellable && (
          <span className="muted small">Cancel until {dateTime(o.cancellableUntil)}</span>
        )}
      </div>

      {panel === 'modify' && (
        <ModifyPanel order={o} run={run} onDone={() => { setPanel(null); reload(); }} />
      )}
      {panel === 'return' && forward && (
        <ReturnPanel
          order={o} lines={forward.items} returns={returns} run={run}
          onDone={() => { setPanel(null); loadExtras(); reload(); }}
        />
      )}
    </div>
  );
}

function ModifyPanel({ order: o, run, onDone }) {
  const [addresses, setAddresses] = useState([]);
  const [addressId, setAddressId] = useState('');
  const [quantities, setQuantities] = useState(
    Object.fromEntries(o.items.map((i) => [i.bookId, i.quantity])),
  );
  const [couponCode, setCouponCode] = useState(o.pricing.couponCode || '');
  const [redeem, setRedeem] = useState(o.pricing.pointsRedeemed > 0);

  useEffect(() => {
    api('/api/addresses').then((list) => {
      setAddresses(list);
      if (list.length) setAddressId(String(list[0].id));
    }).catch(() => {});
  }, []);

  const items = o.items
    .filter((i) => Number(quantities[i.bookId]) > 0)
    .map((i) => ({ bookId: i.bookId, quantity: Number(quantities[i.bookId]) }));

  function save(e) {
    e.preventDefault();
    run(() => api(`/api/orders/${o.id}`, {
      method: 'PUT',
      body: { addressId: Number(addressId), items, couponCode: couponCode.trim() || null, redeemGiftPoints: redeem },
    }), 'Order updated').then((ok) => ok && onDone());
  }

  return (
    <form className="subpanel" onSubmit={save}>
      <h3>Modify order #{o.id}</h3>
      <label>Delivery address
        <select value={addressId} onChange={(e) => setAddressId(e.target.value)} required>
          {addresses.map((a) => (
            <option key={a.id} value={a.id}>{a.firstName} {a.lastName}, {a.addressLine}, {a.city} - {a.pinCode}</option>
          ))}
        </select>
      </label>
      {o.items.map((i) => (
        <label key={i.bookId}>{i.title} (set 0 to remove)
          <input
            type="number" min="0" max="10" value={quantities[i.bookId]}
            onChange={(e) => setQuantities({ ...quantities, [i.bookId]: e.target.value })}
          />
        </label>
      ))}
      <label>Coupon code
        <input value={couponCode} maxLength={50} onChange={(e) => setCouponCode(e.target.value)} />
      </label>
      <label className="inline">
        <input type="checkbox" checked={redeem} onChange={(e) => setRedeem(e.target.checked)} /> Redeem gift points
      </label>
      <div className="row">
        <button className="btn" disabled={!addressId || items.length === 0}>Save changes</button>
      </div>
    </form>
  );
}

function ReturnPanel({ order: o, lines, returns, run, onDone }) {
  const alreadyReturned = {};
  returns.forEach((r) => r.items.forEach((i) => {
    alreadyReturned[i.bookId] = (alreadyReturned[i.bookId] || 0) + i.quantity;
  }));
  const available = lines.map((l) => ({ ...l, max: l.quantity - (alreadyReturned[l.bookId] || 0) }))
    .filter((l) => l.max > 0);

  const [quantities, setQuantities] = useState({});
  const [reason, setReason] = useState('DAMAGED');
  const [comment, setComment] = useState('');

  const items = available
    .filter((l) => Number(quantities[l.bookId]) > 0)
    .map((l) => ({ bookId: l.bookId, quantity: Number(quantities[l.bookId]) }));

  function submit(e) {
    e.preventDefault();
    run(() => api(`/api/orders/${o.id}/returns`, {
      method: 'POST', body: { items, reason, comment: comment.trim() || undefined },
    }), 'Return requested').then((ok) => ok && onDone());
  }

  if (available.length === 0) return <p className="muted small">Everything in this order has already been returned.</p>;

  return (
    <form className="subpanel" onSubmit={submit}>
      <h3>Return items from order #{o.id}</h3>
      {available.map((l) => (
        <label key={l.bookId}>{l.title} (up to {l.max})
          <input
            type="number" min="0" max={l.max} value={quantities[l.bookId] ?? 0}
            onChange={(e) => setQuantities({ ...quantities, [l.bookId]: e.target.value })}
          />
        </label>
      ))}
      <label>Reason
        <select value={reason} onChange={(e) => setReason(e.target.value)}>
          {Object.entries(REASONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
      </label>
      <label>Comment (optional)
        <input value={comment} maxLength={200} onChange={(e) => setComment(e.target.value)} />
      </label>
      <p className="muted small">Ebooks cannot be returned. The delivery charge is not refunded.</p>
      <div className="row"><button className="btn" disabled={items.length === 0}>Request return</button></div>
    </form>
  );
}
