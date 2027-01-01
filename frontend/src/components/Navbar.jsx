import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useStore } from '../store.jsx';

export default function Navbar() {
  const { user, cartCount, logout } = useStore();
  const navigate = useNavigate();
  const isAdmin = user?.role === 'ADMIN';

  const logoutButton = (
    <button
      className="link-btn"
      onClick={() => {
        logout();
        navigate('/');
      }}
    >
      Logout
    </button>
  );

  // Admins get their own bar: no shop, cart, orders or wishlist.
  if (isAdmin) {
    return (
      <header className="navbar">
        <Link to="/admin" className="brand">📖 Book Worm · Admin</Link>
        <nav />
        <div className="nav-right">
          <span className="muted">{user.name}</span>
          {logoutButton}
        </div>
      </header>
    );
  }

  return (
    <header className="navbar">
      <Link to="/" className="brand">📖 Book Worm</Link>
      <nav>
        <NavLink to="/orders">My Orders</NavLink>
        <NavLink to="/wishlist">My Wishlist</NavLink>
        <NavLink to="/writers">My Writers</NavLink>
        <NavLink to="/book-requests">Request a Book</NavLink>
      </nav>
      <div className="nav-right">
        <Link to="/cart" className="cart-link" aria-label="Cart">
          🛒{cartCount > 0 && <span className="badge">{cartCount}</span>}
        </Link>
        {user ? (
          <>
            <span className="muted" title={`${user.giftPoints} gift points`}>
              {user.name} · ⭐ {user.giftPoints}
            </span>
            {logoutButton}
          </>
        ) : (
          <Link to="/login" className="icon-btn" aria-label="Login or register" title="Login / Register">
            <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" aria-hidden="true">
              <circle cx="12" cy="12" r="10" />
              <circle cx="12" cy="10" r="3.2" />
              <path d="M5.8 18.6c1.4-2.6 3.6-3.8 6.2-3.8s4.8 1.2 6.2 3.8" />
            </svg>
          </Link>
        )}
      </div>
    </header>
  );
}
