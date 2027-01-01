import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api.js';
import Avatar from '../components/Avatar.jsx';
import BookCard, { CategoryLinks } from '../components/BookCard.jsx';
import Breadcrumbs, { categoryCrumbs } from '../components/Breadcrumbs.jsx';
import Cover, { coverGradient } from '../components/Cover.jsx';
import { BookmarkIcon, CartIcon, ArrowIcon } from '../components/Icons.jsx';
import { deliveryDate, dateTime, formatLabel, money } from '../format.js';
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
  const [review, setReview] = useState({ rating: 0, text: '' });
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const [d, r, rv, cs, us] = await Promise.all([
        api(`/api/books/${id}`),
        api(`/api/books/${id}/related`),
        api(`/api/books/${id}/reviews`),
        api(`/api/books/${id}/cross-sell`).catch(() => []),
        api(`/api/books/${id}/up-sell`).catch(() => []),
      ]);
      setDetail(d);
      setRelated(r);
      setReviews(rv);
      setCrossSell(cs);
      setUpSell(us);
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
    if (!review.rating) {
      notify('Pick a star rating first', 'error');
      return;
    }
    try {
      await api(`/api/books/${id}/reviews`, { method: 'POST', body: { rating: review.rating, text: review.text } });
      setReview({ rating: 0, text: '' });
      notify('Thanks for your review');
      load();
    } catch (err) {
      notify(err.message, 'error');
    }
  }

  if (error) return <p className="error">{error}</p>;
  if (!detail) return <p className="loading">Loading…</p>;
  const { book, author } = detail;
  const searchBy = (name) => `/?q=${encodeURIComponent(name)}`;

  return (
    <div className="detail">
      <Breadcrumbs items={[{ label: 'Home', to: '/' }, ...categoryCrumbs(book.categories), { label: book.title }]} />

      <div className="detail-layout">
        <div className="detail-main">
          <div className="detail-top">
            <div className="covers">
              <Cover book={book} size="lg" />
              <BackCover book={book} author={author} />
            </div>
            <div className="detail-info">
              <h1>{book.title}</h1>
              <p className="by">by <Link className="ulink" to={searchBy(book.authorName)}>{book.authorName}</Link></p>
              <p className="desc full">{book.description}</p>
              {detail.publisher && (
                <p className="published">
                  Published by: <Link className="ulink" to={`/?brand=${encodeURIComponent(detail.publisher)}`}>{detail.publisher}</Link>
                </p>
              )}
              <p className="fmt">{formatLabel(book.format)}</p>
              <CategoryLinks categories={book.categories} />
              <p className="price big">{money(book.price)}</p>
              <p className="delivery">Delivery by <strong>{deliveryDate(book.estimatedDelivery)}</strong></p>
              {detail.inStock ? (
                <div className="row detail-actions">
                  <label className="qty">
                    <span className="sr-only">Quantity</span>
                    <select aria-label="Quantity" value={quantity} onChange={(e) => setQuantity(Number(e.target.value))}>
                      {[1, 2, 3, 4, 5].map((n) => <option key={n}>{n}</option>)}
                    </select>
                  </label>
                  <button className="btn icon" onClick={() => addToCart(book.id, quantity)}>
                    Add to Cart <CartIcon />
                  </button>
                  <button className="btn secondary icon" onClick={() => addToWishlist(book.id)}>
                    Add to Wishlist <BookmarkIcon />
                  </button>
                </div>
              ) : (
                <p className="error">Out of stock</p>
              )}
              <div className="detail-meta">
                <div className="meta-item">
                  <span className="meta-icon" aria-hidden="true">Aa</span>
                  <span>Language</span>
                  <Link className="ulink" to={`/?language=${encodeURIComponent(book.language)}`}>{book.language}</Link>
                </div>
                <div className="meta-item">
                  <span className="meta-icon" aria-hidden="true">☆</span>
                  <span>Rating</span>
                  {book.rating ? <Stars value={book.rating} /> : <span className="muted">No ratings yet</span>}
                </div>
                <div className="meta-item">
                  <span className="meta-icon" aria-hidden="true">$</span>
                  <span>Sells</span>
                  <strong>{detail.copiesSold} copies sold</strong>
                </div>
              </div>
            </div>
          </div>

          <h2>About the writer</h2>
          <div className="writer">
            <Avatar author={author} />
            <div className="grow">
              <h3>{author.name}</h3>
              <p className="muted">{author.bio || 'No biography available.'}</p>
            </div>
          </div>

          <h2>Reviews</h2>
          <div className="reviews-grid">
            <div>
              {user ? (
                <form className="review-form" onSubmit={submitReview}>
                  <div className="review-head">
                    <label htmlFor="review-text">Leave Your Review</label>
                    <span>{review.text.length}/100</span>
                  </div>
                  <textarea
                    id="review-text" rows={6} maxLength={100} required placeholder="Write your review"
                    value={review.text} onChange={(e) => setReview({ ...review, text: e.target.value })}
                  />
                  <div className="review-foot">
                    <div className="star-input" role="group" aria-label="Your rating">
                      {[1, 2, 3, 4, 5].map((n) => (
                        <button
                          type="button" key={n} aria-label={`${n} star${n > 1 ? 's' : ''}`}
                          aria-pressed={review.rating === n} className={n <= review.rating ? 'on' : ''}
                          onClick={() => setReview({ ...review, rating: n })}
                        >
                          {n <= review.rating ? '★' : '☆'}
                        </button>
                      ))}
                    </div>
                    <button className="btn icon">Submit <ArrowIcon /></button>
                  </div>
                </form>
              ) : (
                <p className="muted">Log in to leave a review.</p>
              )}
            </div>
            <div>
              {reviews.length === 0 && <p className="muted">No reviews yet.</p>}
              <ul className="reviews">
                {reviews.map((r) => (
                  <li key={r.id}>
                    <h4>{r.userName} <span className="muted small">· {dateTime(r.createdAt)}</span></h4>
                    <p>{r.text}</p>
                    <Stars value={r.rating} />
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>

        <aside className="related-col">
          <h2>Related Reads</h2>
          {related.length === 0 && <p className="muted">No related reads yet.</p>}
          {related.map((b) => <BookCard key={b.id} book={b} />)}
        </aside>
      </div>

      {crossSell.length > 0 && (
        <div className="section">
          <h2>Customers also bought</h2>
          <div className="grid">
            {crossSell.map((b) => <BookCard key={b.id} book={b} />)}
          </div>
        </div>
      )}

      {upSell.length > 0 && (
        <div className="section">
          <h2>Upgrade your pick</h2>
          <div className="grid">
            {upSell.map((b) => <BookCard key={b.id} book={b} />)}
          </div>
        </div>
      )}
    </div>
  );
}

/** Five stars, filled up to the rounded rating. */
function Stars({ value }) {
  const filled = Math.max(0, Math.min(5, Math.round(value)));
  return (
    <span className="stars" role="img" aria-label={`${value} out of 5`}>
      {'★'.repeat(filled)}{'☆'.repeat(5 - filled)}
    </span>
  );
}

/** Generated back cover (blurb and author note) beside the front cover, as in the wireframe. */
function BackCover({ book, author }) {
  const note = author.bio && author.bio.length > 240 ? `${author.bio.slice(0, 240)}…` : author.bio;
  return (
    <div className="cover lg back" style={{ background: coverGradient(book.id) }} aria-label={`Back cover of ${book.title}`}>
      <p className="blurb">{book.description}</p>
      {note && (
        <>
          <h4>About the Author</h4>
          <p>{note}</p>
        </>
      )}
    </div>
  );
}
