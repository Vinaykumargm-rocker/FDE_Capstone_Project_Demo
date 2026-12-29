import { Link } from 'react-router-dom';
import { deliveryDate, money } from '../format.js';
import { useStore } from '../store.jsx';
import Cover from './Cover.jsx';

/** Book card used by the catalogue, wishlist and related-reads lists. */
export default function BookCard({ book, actions }) {
  const { addToCart, addToWishlist } = useStore();

  return (
    <article className="book-card">
      <Link to={`/books/${book.id}`}>
        <Cover book={book} />
      </Link>
      <div className="book-info">
        <h3><Link to={`/books/${book.id}`}>{book.title}</Link></h3>
        <p className="muted">by {book.authorName}</p>
        <p className="desc">{book.description}</p>
        <p className="muted small">{book.format.charAt(0) + book.format.slice(1).toLowerCase()}</p>
        <p className="chips">
          {book.categories.map((c) => <span key={c} className="chip">{c}</span>)}
        </p>
        <p className="price">{money(book.price)}</p>
        <p className="muted small">Delivery by <strong>{deliveryDate(book.estimatedDelivery)}</strong></p>
        <div className="row">
          {actions ?? (
            <>
              <button className="btn" onClick={() => addToCart(book.id)}>Add to Cart</button>
              <button className="btn secondary" onClick={() => addToWishlist(book.id)}>♡ Wishlist</button>
            </>
          )}
        </div>
      </div>
    </article>
  );
}
