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
          <Link to="/login">Login</Link>
        )}
      </div>
    </header>
  );
}
