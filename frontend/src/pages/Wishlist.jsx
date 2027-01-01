import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import BookCard from '../components/BookCard.jsx';
import { useStore } from '../store.jsx';

export default function Wishlist() {
  const { addToCart, notify } = useStore();
  const [books, setBooks] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api('/api/wishlist').then(setBooks).catch((e) => setError(e.message));
  }, []);

  async function remove(id) {
    try {
      setBooks(await api(`/api/wishlist/${id}`, { method: 'DELETE' }));
    } catch (e) {
      notify(e.message, 'error');
    }
  }

  if (!books) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
  if (books.length === 0) {
    return (
      <div className="panel narrow center">
        <h2>Your wishlist is empty</h2>
        <Link className="btn" to="/">Browse books</Link>
      </div>
    );
  }

  return (
    <div>
      <h1>My Wishlist</h1>
      <div className="grid">
        {books.map((b) => (
          <BookCard
            key={b.id}
            book={b}
            actions={
              <>
                <button className="btn" onClick={() => addToCart(b.id)}>Add to Cart</button>
                <button className="btn secondary" onClick={() => remove(b.id)}>Remove</button>
              </>
            }
          />
        ))}
      </div>
    </div>
  );
}
