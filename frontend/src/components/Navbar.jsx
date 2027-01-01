import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useStore } from '../store.jsx';
import { BookIcon, CartIcon, UserIcon } from './Icons.jsx';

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
        <Link to="/admin" className="brand"><BookIcon /><span>Book Worm · Admin</span></Link>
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
      <Link to="/" className="brand"><BookIcon /><span>Book Worm</span></Link>
      <nav>
        <NavLink to="/orders">My Orders</NavLink>
        <NavLink to="/wishlist">My Wishlist</NavLink>
        <NavLink to="/writers">My Writers</NavLink>
        <NavLink to="/book-requests">Request a Book</NavLink>
      </nav>
      <div className="nav-right">
        <Link to="/cart" className="cart-link" aria-label="Cart">
          <CartIcon size={22} />
          {cartCount > 0 && <span className="badge">{cartCount}</span>}
        </Link>
        {user ? (
          <>
            <span className="user-chip muted" title={`${user.giftPoints} gift points`}>
              <UserIcon size={24} />
              {user.name} · ⭐ {user.giftPoints}
            </span>
            {logoutButton}
          </>
        ) : (
          <Link to="/login" className="icon-btn" aria-label="Login or register" title="Login / Register">
            <UserIcon />
          </Link>
        )}
      </div>
    </header>
  );
}
