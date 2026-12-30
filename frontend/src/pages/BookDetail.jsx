import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api.js';
import Avatar from '../components/Avatar.jsx';
import BookCard from '../components/BookCard.jsx';
import Cover from '../components/Cover.jsx';
import { deliveryDate, dateTime, money } from '../format.js';
import { useStore } from '../store.jsx';

export default function BookDetail() {
  const { id } = useParams();
  const { user, addToCart, addToWishlist, notify } = useStore();
  const [detail, setDetail] = useState(null);
  const [related, setRelated] = useState([]);
  const [crossSell, setCrossSell] = useState([]);
  const [upSell, setUpSell] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [quantity, setQuantity] = useState(1);
  const [review, setReview] = useState({ rating: 5, text: '' });
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const [d, r, rv] = await Promise.all([
        api(`/api/books/${id}`),
        api(`/api/books/${id}/related`),
        api(`/api/books/${id}/reviews`),
      ]);
      setDetail(d);
      setRelated(r);
      setReviews(rv);
      setError('');
    } catch (e) {
      setError(e.message);
    }
  }, [id]);

  useEffect(() => {
    load();
    window.scrollTo(0, 0);
  }, [load]);

  async function submitReview(e) {
    e.preventDefault();
    try {
      await api(`/api/books/${id}/reviews`, { method: 'POST', body: { rating: Number(review.rating), text: review.text } });
      setReview({ rating: 5, text: '' });
      notify('Thanks for your review');
      load();
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  if (error) return <p className="error">{error}</p>;
  if (!detail) return <p className="loading">Loading…</p>;
  const { book, author } = detail;

  return (
    <div className="detail">
      <nav className="breadcrumbs" aria-label="Breadcrumb">
        <Link to="/">Home</Link>
        {book.categories[0] && (
          <>
            <span>›</span>
            <Link to={`/?category=${encodeURIComponent(book.categories[0])}`}>{book.categories[0]}</Link>
          </>
        )}
        <span>›</span>
        {book.title}
      </nav>
      <div className="detail-top panel">
        <Cover book={book} size="lg" />
        <div className="detail-info">
          <h1>{book.title}</h1>
          <p className="muted">by {book.authorName}</p>
          <p>{book.description}</p>
          <p className="chips">{book.categories.map((c) => <span key={c} className="chip">{c}</span>)}</p>
          <ul className="facts">
            <li>Publisher: <strong>{detail.publisher || '—'}</strong></li>
            <li>Format: <strong>{book.format.charAt(0) + book.format.slice(1).toLowerCase()}</strong></li>
            <li>Language: <strong>{book.language}</strong></li>
            <li>Rating: <strong>{book.rating ? `${book.rating} ★` : 'No ratings yet'}</strong></li>
            <li>Copies sold: <strong>{detail.copiesSold}</strong></li>
          </ul>
          <p className="price big">{money(book.price)}</p>
          <p className="muted">Delivery by <strong>{deliveryDate(book.estimatedDelivery)}</strong></p>
          {detail.inStock ? (
            <div className="row">
              <select value={quantity} onChange={(e) => setQuantity(Number(e.target.value))}>
                {[1, 2, 3, 4, 5].map((n) => <option key={n}>{n}</option>)}
              </select>
              <button className="btn" onClick={() => addToCart(book.id, quantity)}>Add to Cart</button>
              <button className="btn secondary" onClick={() => addToWishlist(book.id)}>♡ Add to Wishlist</button>
            </div>
          ) : (
            <p className="error">Out of stock</p>
          )}
        </div>
      </div>

      <div className="panel">
        <h2>About the writer</h2>
        <div className="writer">
          <Avatar author={author} />
          <div className="grow">
            <h3>{author.name}</h3>
            <p className="muted">{author.bio || 'No biography available.'}</p>
          </div>
        </div>
      </div>

      <div className="panel">
        <h2>Reviews</h2>
        {user ? (
          <form className="review-form" onSubmit={submitReview}>
            <input
              placeholder="Leave a review (max 100 characters)" maxLength={100} required
              value={review.text} onChange={(e) => setReview({ ...review, text: e.target.value })}
            />
            <select value={review.rating} onChange={(e) => setReview({ ...review, rating: e.target.value })}>
              {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} ★</option>)}
            </select>
            <button className="btn">Submit</button>
          </form>
        ) : (
          <p className="muted">Log in to leave a review.</p>
        )}
        {reviews.length === 0 && <p className="muted">No reviews yet.</p>}
        <ul className="reviews">
          {reviews.map((r) => (
            <li key={r.id}>
              <strong>{r.userName}</strong> · {'★'.repeat(r.rating)}
              <span className="muted small"> · {dateTime(r.createdAt)}</span>
              <p>{r.text}</p>
            </li>
          ))}
        </ul>
      </div>

      {related.length > 0 && (
        <div className="section">
          <h2>Related Reads</h2>
          <div className="scroller">
            {related.map((b) => <BookCard key={b.id} book={b} />)}
          </div>
        </div>
      )}

      {crossSell.length > 0 && (
        <div className="section">
          <h2>Customers also bought</h2>
          <div className="scroller">
            {crossSell.map((b) => <BookCard key={b.id} book={b} />)}
          </div>
        </div>
      )}

      {upSell.length > 0 && (
        <div className="section">
          <h2>Upgrade your pick</h2>
          <div className="scroller">
            {upSell.map((b) => <BookCard key={b.id} book={b} />)}
          </div>
        </div>
      )}
    </div>
  );
}
