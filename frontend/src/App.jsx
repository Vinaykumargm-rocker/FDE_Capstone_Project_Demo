import { useEffect } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Navbar from './components/Navbar.jsx';
import RequireAuth from './components/RequireAuth.jsx';
import Catalogue from './pages/Catalogue.jsx';
import BookDetail from './pages/BookDetail.jsx';
import Login from './pages/Login.jsx';
import Cart from './pages/Cart.jsx';
import Payment from './pages/Payment.jsx';
import Confirmation from './pages/Confirmation.jsx';
import Orders from './pages/Orders.jsx';
import Wishlist from './pages/Wishlist.jsx';
import Writers from './pages/Writers.jsx';
import BookRequests from './pages/BookRequests.jsx';
import Admin from './pages/Admin.jsx';
import { useStore } from './store.jsx';

export default function App() {
  const { ready, toast, user } = useStore();
  const { pathname } = useLocation();

  // The payment and purchase-confirmation screens sit on the illustrated books background.
  const booksBackdrop = pathname.startsWith('/pay/') || pathname.startsWith('/confirmation/');
  useEffect(() => {
    document.body.classList.toggle('books-bg', booksBackdrop);
    return () => document.body.classList.remove('books-bg');
  }, [booksBackdrop]);

  if (!ready) return <p className="loading">Loading…</p>;

  // An admin only ever sees the admin workspace; every other address leads back to it.
  const isAdmin = user?.role === 'ADMIN';

  return (
    <>
      <Navbar />
      {toast && <div className={`toast ${toast.kind}`}>{toast.message}</div>}
      <main>
        {isAdmin ? (
          <Routes>
            <Route path="/admin" element={<Admin />} />
            <Route path="*" element={<Navigate to="/admin" replace />} />
          </Routes>
        ) : (
          <Routes>
            <Route path="/" element={<Catalogue />} />
            <Route path="/books/:id" element={<BookDetail />} />
            <Route path="/login" element={<Login />} />
            <Route path="/cart" element={<RequireAuth><Cart /></RequireAuth>} />
            <Route path="/pay/:orderId" element={<RequireAuth><Payment /></RequireAuth>} />
            <Route path="/confirmation/:orderId" element={<RequireAuth><Confirmation /></RequireAuth>} />
            <Route path="/orders" element={<RequireAuth><Orders /></RequireAuth>} />
            <Route path="/wishlist" element={<RequireAuth><Wishlist /></RequireAuth>} />
            <Route path="/writers" element={<Writers />} />
            <Route path="/book-requests" element={<RequireAuth><BookRequests /></RequireAuth>} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        )}
      </main>
    </>
  );
}
