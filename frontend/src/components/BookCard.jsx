import { Link } from 'react-router-dom';
import { deliveryDate, formatLabel, money } from '../format.js';
import { useStore } from '../store.jsx';
import Cover from './Cover.jsx';

/** "Non-fiction, Self-help" as underlined links that filter the catalogue. */
export function CategoryLinks({ categories }) {
  return (
    <p className="cats">
      {categories.map((c, i) => (
        <span key={c}>
          {i > 0 && ', '}
          <Link className="ulink" to={`/?category=${encodeURIComponent(c)}`}>{c}</Link>
        </span>
      ))}
    </p>
  );
}

/** Book card used by the catalogue, wishlist, cart suggestions and related-reads lists. */
export default function BookCard({ book, actions }) {
  const { addToCart, addToWishlist } = useStore();

  return (
    <article className="book-card">
      <Link to={`/books/${book.id}`}>
        <Cover book={book} />
      </Link>
      <div className="book-info">
        <h3><Link to={`/books/${book.id}`}>{book.title}</Link></h3>
        <p className="by">by <Link className="ulink" to={`/?q=${encodeURIComponent(book.authorName)}`}>{book.authorName}</Link></p>
        <p className="desc">{book.description}</p>
        <p className="fmt">{formatLabel(book.format)}</p>
        <CategoryLinks categories={book.categories} />
        <p className="price">{money(book.price)}</p>
        <p className="delivery">Delivery by <strong>{deliveryDate(book.estimatedDelivery)}</strong></p>
        {actions ? (
          <div className="row">{actions}</div>
        ) : (
          <div className="card-actions">
            <button className="btn" onClick={() => addToCart(book.id)}>Add to Cart</button>
            <button className="btn secondary" onClick={() => addToWishlist(book.id)}>♡ Wishlist</button>
          </div>
        )}
      </div>
    </article>
  );
}
