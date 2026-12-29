import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import Cover from '../components/Cover.jsx';
import { deliveryDate, money } from '../format.js';
import { useStore } from '../store.jsx';

const EMPTY_ADDRESS = {
  firstName: '', lastName: '', addressLine: '', email: '', city: '',
  pinCode: '', phone: '', state: '', country: 'India',
};

export default function Cart() {
  const { user, refreshCart } = useStore();
  const navigate = useNavigate();
  const [cart, setCart] = useState(null);
  const [tick, setTick] = useState(0);
  const [couponInput, setCouponInput] = useState('');
  const [coupon, setCoupon] = useState('');
  const [couponError, setCouponError] = useState('');
  const [redeem, setRedeem] = useState(false);
  const [addresses, setAddresses] = useState([]);
  const [addressId, setAddressId] = useState('new');
  const [form, setForm] = useState(EMPTY_ADDRESS);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // Cart + Grand Total preview. A rejected coupon is dropped and its reason shown next to the coupon field.
  useEffect(() => {
    const qs = new URLSearchParams();
    if (coupon) qs.set('couponCode', coupon);
    if (redeem) qs.set('redeemGiftPoints', 'true');
    let cancelled = false;
    api(`/api/cart?${qs}`)
      .then((c) => !cancelled && setCart(c))
      .catch((e) => {
        if (cancelled) return;
        if (coupon) {
          setCouponError(e.message);
          setCoupon('');
        } else {
          setError(e.message);
        }
      });
    return () => { cancelled = true; };
  }, [coupon, redeem, tick]);

  useEffect(() => {
    api('/api/addresses').then((list) => {
      setAddresses(list);
      if (list.length) setAddressId(String(list[0].id));
    }).catch((e) => setError(e.message));
  }, []);

  const reload = () => {
    setTick((t) => t + 1);
    refreshCart();
  };

  async function changeQuantity(bookId, quantity) {
    setError('');
    try {
      await api(`/api/cart/items/${bookId}`, { method: 'PUT', body: { quantity } });
      reload();
    } catch (e) {
      setError(e.message);
    }
  }

  async function remove(bookId) {
    await api(`/api/cart/items/${bookId}`, { method: 'DELETE' });
    reload();
  }

  function applyCoupon(e) {
    e.preventDefault();
    setCouponError('');
    setCoupon(couponInput.trim());
  }

  async function checkout() {
    setError('');
    setBusy(true);
    try {
      let id = addressId;
      if (id === 'new') {
        id = (await api('/api/addresses', { method: 'POST', body: form })).id;
      }
      const order = await api('/api/orders', {
        method: 'POST',
        body: { addressId: Number(id), couponCode: coupon || null, redeemGiftPoints: redeem },
      });
      navigate(`/pay/${order.id}`);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  const setField = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  if (!cart) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
  if (cart.items.length === 0) {
    return (
      <div className="panel narrow center">
        <h2>Your cart is empty</h2>
        <Link className="btn" to="/">Continue your Shopping</Link>
      </div>
    );
  }
  const p = cart.pricing;

  return (
    <div className="cart-layout">
      <div>
        <div className="panel">
          <h2>Your cart ({cart.itemCount} items)</h2>
          {cart.items.map(({ book, quantity, lineTotal }) => (
            <div className="cart-line" key={book.id}>
              <Cover book={book} size="sm" />
              <div className="grow">
                <Link to={`/books/${book.id}`}><strong>{book.title}</strong></Link>
                <p className="muted small">by {book.authorName} · {book.format.toLowerCase()}</p>
                <p className="muted small">Delivery by {deliveryDate(book.estimatedDelivery)}</p>
                <button className="link-btn" onClick={() => remove(book.id)}>Remove</button>
              </div>
              <div className="stepper">
                <button onClick={() => changeQuantity(book.id, quantity - 1)} disabled={quantity <= 1}>−</button>
                <span>{quantity}</span>
                <button onClick={() => changeQuantity(book.id, quantity + 1)}>+</button>
              </div>
              <div className="price">{money(lineTotal)}</div>
            </div>
          ))}
        </div>

        <div className="panel">
          <h2>Delivery address</h2>
          {addresses.map((a) => (
            <label key={a.id} className="radio">
              <input type="radio" name="address" checked={addressId === String(a.id)} onChange={() => setAddressId(String(a.id))} />
              <span>
                <strong>{a.firstName} {a.lastName}</strong>, {a.addressLine}, {a.city}, {a.state} - {a.pinCode}
                <br /><span className="muted small">{a.phone} · {a.email}</span>
              </span>
            </label>
          ))}
          {addresses.length > 0 && (
            <label className="radio">
              <input type="radio" name="address" checked={addressId === 'new'} onChange={() => setAddressId('new')} />
              <span>Use a new address</span>
            </label>
          )}
          {addressId === 'new' && (
            <div className="form two-col">
              <label>First name<input value={form.firstName} onChange={setField('firstName')} /></label>
              <label>Last name<input value={form.lastName} onChange={setField('lastName')} /></label>
              <label className="span2">Address<input value={form.addressLine} onChange={setField('addressLine')} /></label>
              <label>Email<input type="email" value={form.email} onChange={setField('email')} /></label>
              <label>City<input value={form.city} onChange={setField('city')} /></label>
              <label>Pin code<input value={form.pinCode} onChange={setField('pinCode')} maxLength={6} /></label>
              <label>Phone<input value={form.phone} onChange={setField('phone')} maxLength={13} /></label>
              <label>State<input value={form.state} onChange={setField('state')} /></label>
              <label>Country<input value={form.country} onChange={setField('country')} /></label>
            </div>
          )}
        </div>
      </div>

      <aside className="panel totals">
        <h2>Grand Total</h2>
        <Row label={`Price (${cart.itemCount} items)`} value={money(p.subtotal)} />
        <Row label="Tax (12%)" value={money(p.tax)} />
        <Row label="Delivery charges" value={Number(p.deliveryCharge) === 0 ? 'Free' : money(p.deliveryCharge)} />

        <form className="coupon" onSubmit={applyCoupon}>
          <input placeholder="Coupon code (e.g. SAVE100)" value={couponInput} onChange={(e) => setCouponInput(e.target.value)} />
          <button className="btn secondary">Apply</button>
        </form>
        {couponError && <p className="error small">{couponError}</p>}
        {p.couponCode && <Row label={`Coupon ${p.couponCode}`} value={`− ${money(p.couponDiscount)}`} accent />}

        <label className="radio">
          <input type="checkbox" checked={redeem} disabled={!user?.giftPoints} onChange={(e) => setRedeem(e.target.checked)} />
          <span>Redeem gift points ({user?.giftPoints ?? 0} available)</span>
        </label>
        {p.pointsRedeemed > 0 && <Row label="Gift points" value={`− ${money(p.pointsDiscount)}`} accent />}

        <Row label="Total" value={money(p.total)} total />
        {error && <p className="error">{error}</p>}
        <button className="btn full" onClick={checkout} disabled={busy}>Pay Now</button>
      </aside>
    </div>
  );
}

function Row({ label, value, total, accent }) {
  return (
    <div className={`row-between${total ? ' total' : ''}${accent ? ' accent' : ''}`}>
      <span>{label}</span>
      <span>{value}</span>
    </div>
  );
}
