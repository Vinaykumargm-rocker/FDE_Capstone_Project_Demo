import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { deliveryDate, money } from '../format.js';

export default function Confirmation() {
  const { orderId } = useParams();
  const location = useLocation();
  const [order, setOrder] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api(`/api/orders/${orderId}`).then(setOrder).catch((e) => setError(e.message));
  }, [orderId]);

  if (!order) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
  const paid = order.status === 'CONFIRMED';

  return (
    <div className="panel confirmation center">
      <div className={`tick ${paid ? '' : 'warn'}`}>{paid ? '✔' : '!'}</div>
      <h2>
        {paid
          ? location.state?.message ?? 'Your purchase of the following reads is successful'
          : `This order is ${order.status.replace('_', ' ').toLowerCase()}`}
      </h2>
      <p className="muted">Order #{order.id} · Total paid {money(order.pricing.total)}</p>
      <div className="confirm-items">
        {order.items.map((i) => (
          <div key={i.bookId} className="confirm-item">
            <Link to={`/books/${i.bookId}`}><strong>{i.title}</strong></Link>
            <span className="muted small">Qty {i.quantity} · {money(i.unitPrice)} each</span>
            <span className="muted small">Delivery by {deliveryDate(i.estimatedDelivery)}</span>
          </div>
        ))}
      </div>
      {order.pointsEarned > 0 && paid && <p>You earned <strong>{order.pointsEarned}</strong> gift points ⭐</p>}
      <Link className="btn" to="/">Continue your Shopping</Link>
    </div>
  );
}
