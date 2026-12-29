import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { dateTime, deliveryDate, money } from '../format.js';
import { useStore } from '../store.jsx';

const LABELS = { PENDING_PAYMENT: 'Awaiting payment', CONFIRMED: 'Confirmed', CANCELLED: 'Cancelled' };

export default function Orders() {
  const navigate = useNavigate();
  const { notify, refreshCart, refreshUser } = useStore();
  const [orders, setOrders] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api('/api/orders').then(setOrders).catch((e) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  async function buyAgain(id) {
    try {
      await api(`/api/orders/${id}/buy-again`, { method: 'POST' });
      await refreshCart();
      notify('Items added to your cart');
      navigate('/cart');
    } catch (e) {
      notify(e.message, 'error');
    }
  }

  async function cancel(id) {
    if (!window.confirm('Cancel this order?')) return;
    try {
      await api(`/api/orders/${id}/cancel`, { method: 'POST' });
      notify('Order cancelled');
      await refreshUser();
      load();
    } catch (e) {
      notify(e.message, 'error');
    }
  }

  if (!orders) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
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
      {orders.map((o) => (
        <div className="panel" key={o.id}>
          <div className="row-between">
            <strong>Order #{o.id}</strong>
            <span className={`status ${o.status.toLowerCase()}`}>{LABELS[o.status]}</span>
          </div>
          <p className="muted small">Placed {dateTime(o.createdAt)} · Total {money(o.pricing.total)}</p>
          <ul className="order-items">
            {o.items.map((i) => (
              <li key={i.bookId}>
                <Link to={`/books/${i.bookId}`}>{i.title}</Link> × {i.quantity} — {money(i.unitPrice)}
                {o.status === 'CONFIRMED' && (
                  <span className="muted small"> · Delivery by {deliveryDate(i.estimatedDelivery)}</span>
                )}
              </li>
            ))}
          </ul>
          <div className="row">
            {o.status === 'PENDING_PAYMENT' && (
              <Link className="btn" to={`/pay/${o.id}`}>Complete payment</Link>
            )}
            {o.status !== 'PENDING_PAYMENT' && (
              <button className="btn secondary" onClick={() => buyAgain(o.id)}>Buy it Again</button>
            )}
            {o.cancellable && (
              <button className="btn danger" onClick={() => cancel(o.id)}>Cancel order</button>
            )}
            {o.status === 'CONFIRMED' && o.cancellable && (
              <span className="muted small">Cancel until {dateTime(o.cancellableUntil)}</span>
            )}
          </div>
        </div>
      ))}
    </div>
  );
}
