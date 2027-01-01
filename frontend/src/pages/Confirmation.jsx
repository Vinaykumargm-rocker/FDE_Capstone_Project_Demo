import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../api.js';
import BookCard from '../components/BookCard.jsx';
import { BookIcon, CheckIcon } from '../components/Icons.jsx';
import { deliveryDate, money } from '../format.js';

export default function Confirmation() {
  const { orderId } = useParams();
  const location = useLocation();
  const [order, setOrder] = useState(null);
  const [books, setBooks] = useState({});
  const [error, setError] = useState('');

  useEffect(() => {
    api(`/api/orders/${orderId}`).then(setOrder).catch((e) => setError(e.message));
  }, [orderId]);

  // The order lines carry no cover or author, so load each book to show the same card as the catalogue.
  useEffect(() => {
    if (!order) return;
    Promise.allSettled(order.items.map((i) => api(`/api/books/${i.bookId}`))).then((results) => {
      const found = {};
      results.forEach((r, n) => {
        if (r.status === 'fulfilled') found[order.items[n].bookId] = r.value.book;
      });
      setBooks(found);
    });
  }, [order]);

  if (!order) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
  const paid = order.status === 'CONFIRMED';

  return (
    <div className="panel confirmation center">
      <div className={`tick ${paid ? '' : 'warn'}`}>{paid ? <CheckIcon /> : '!'}</div>
      <h2>
        {paid
          ? location.state?.message ?? 'Your purchase of the following reads is successful'
          : `This order is ${order.status.replace('_', ' ').toLowerCase()}`}
      </h2>
      <p className="muted">Order #{order.id} · Total paid {money(order.pricing.total)}</p>
      <div className="confirm-items">
        {order.items.map((i) =>
          books[i.bookId] ? (
            <BookCard
              key={i.bookId}
              book={{ ...books[i.bookId], price: i.unitPrice, estimatedDelivery: i.estimatedDelivery }}
              actions={<span className="muted small">Qty {i.quantity}</span>}
            />
          ) : (
            <div key={i.bookId} className="confirm-item">
              <Link to={`/books/${i.bookId}`}><strong>{i.title}</strong></Link>
              <span className="muted small">Qty {i.quantity} · {money(i.unitPrice)} each</span>
              <span className="muted small">Delivery by {deliveryDate(i.estimatedDelivery)}</span>
            </div>
          ),
        )}
      </div>
      {order.pointsEarned > 0 && paid && <p>You earned <strong>{order.pointsEarned}</strong> gift points ⭐</p>}
      <Link className="btn icon centered" to="/">Continue your Shopping <BookIcon /></Link>
    </div>
  );
}
