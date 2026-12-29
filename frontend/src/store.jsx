import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { api, getToken, setToken } from './api.js';

const StoreContext = createContext(null);
export const useStore = () => useContext(StoreContext);

/** Holds the logged-in user, cart badge count, toast messages and the shared add-to-cart/wishlist actions. */
export function StoreProvider({ children }) {
  const navigate = useNavigate();
  const location = useLocation();
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(!getToken());
  const [cartCount, setCartCount] = useState(0);
  const [toast, setToast] = useState(null);

  const notify = useCallback((message, kind = 'info') => {
    setToast({ message, kind });
    setTimeout(() => setToast(null), 3000);
  }, []);

  const refreshCart = useCallback(async () => {
    if (!getToken()) return setCartCount(0);
    try {
      setCartCount((await api('/api/cart')).itemCount);
    } catch {
      setCartCount(0);
    }
  }, []);

  const refreshUser = useCallback(async () => {
    try {
      setUser(await api('/api/users/me'));
    } catch {
      setUser(null);
    }
  }, []);

  // Restore the session on page load.
  useEffect(() => {
    if (!getToken()) return;
    refreshUser().then(refreshCart).finally(() => setReady(true));
  }, [refreshUser, refreshCart]);

  const logout = useCallback(() => {
    setToken(null);
    setUser(null);
    setCartCount(0);
  }, []);

  // Fired by api.js when the server rejects an expired/invalid token.
  useEffect(() => {
    window.addEventListener('bw-logout', logout);
    return () => window.removeEventListener('bw-logout', logout);
  }, [logout]);

  const startSession = useCallback(
    async (auth) => {
      setToken(auth.token);
      setUser(auth.user);
      await refreshCart();
    },
    [refreshCart],
  );

  const requireLogin = useCallback(() => {
    if (getToken()) return true;
    navigate('/login', { state: { from: location.pathname + location.search } });
    return false;
  }, [navigate, location]);

  const addToCart = useCallback(
    async (bookId, quantity = 1) => {
      if (!requireLogin()) return;
      try {
        await api('/api/cart/items', { method: 'POST', body: { bookId, quantity } });
        await refreshCart();
        notify('Added to cart');
      } catch (e) {
        notify(e.message, 'error');
      }
    },
    [requireLogin, refreshCart, notify],
  );

  const addToWishlist = useCallback(
    async (bookId) => {
      if (!requireLogin()) return;
      try {
        await api(`/api/wishlist/${bookId}`, { method: 'POST' });
        notify('Added to wishlist');
      } catch (e) {
        notify(e.message, 'error');
      }
    },
    [requireLogin, notify],
  );

  const value = {
    user, ready, cartCount, toast,
    notify, refreshCart, refreshUser, logout, startSession, addToCart, addToWishlist,
  };
  return <StoreContext.Provider value={value}>{children}</StoreContext.Provider>;
}
