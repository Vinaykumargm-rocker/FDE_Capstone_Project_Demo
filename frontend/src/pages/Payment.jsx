import { useEffect, useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { money } from '../format.js';
import { useStore } from '../store.jsx';

const METHODS = [
  ['CREDIT_CARD', 'Credit Card'],
  ['DEBIT_CARD', 'Debit card'],
  ['UPI', 'UPI'],
  ['WALLET', 'Wallet'],
];
const WALLETS = ['Paytm', 'PhonePe', 'Amazon Pay'];

export default function Payment() {
  const { orderId } = useParams();
  const navigate = useNavigate();
  const { refreshCart, refreshUser } = useStore();
  const [order, setOrder] = useState(null);
  const [method, setMethod] = useState('CREDIT_CARD');
  const [form, setForm] = useState({
    cardNumber: '', nameOnCard: '', cvv: '', expiry: '', upiId: '', walletProvider: WALLETS[0],
  });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api(`/api/orders/${orderId}`).then(setOrder).catch((e) => setError(e.message));
  }, [orderId]);

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });
  const isCard = method === 'CREDIT_CARD' || method === 'DEBIT_CARD';

  async function pay(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const body = { method };
      if (isCard) Object.assign(body, {
        cardNumber: form.cardNumber, nameOnCard: form.nameOnCard, cvv: form.cvv, expiry: form.expiry,
      });
      if (method === 'UPI') body.upiId = form.upiId;
      if (method === 'WALLET') body.walletProvider = form.walletProvider;

      const result = await api(`/api/orders/${orderId}/payments`, { method: 'POST', body });
      await Promise.all([refreshCart(), refreshUser()]);
      navigate(`/confirmation/${orderId}`, { state: { message: result.message } });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  if (!order) return error ? <p className="error">{error}</p> : <p className="loading">Loading…</p>;
  if (order.status !== 'PENDING_PAYMENT') return <Navigate to="/orders" replace />;

  return (
    <div className="panel pay">
      <div className="pay-header">
        <h2>Complete Payment</h2>
        <strong>Payable Amount: {money(order.pricing.total)}</strong>
      </div>
      <div className="pay-body">
        <ul className="pay-tabs">
          {METHODS.map(([value, label]) => (
            <li key={value}>
              <button className={method === value ? 'active' : ''} onClick={() => { setMethod(value); setError(''); }}>
                {label}
              </button>
            </li>
          ))}
        </ul>
        <form className="form two-col" onSubmit={pay}>
          {isCard && (
            <>
              <label>
                Card Number
                <input placeholder="XXXX-XXXX-XXXX-XXXX" value={form.cardNumber} onChange={set('cardNumber')} inputMode="numeric" />
              </label>
              <label>Name on Card<input placeholder="Name" value={form.nameOnCard} onChange={set('nameOnCard')} /></label>
              <label>CVV<input placeholder="XXX" value={form.cvv} onChange={set('cvv')} maxLength={3} type="password" inputMode="numeric" /></label>
              <label>Date of Expiry<input placeholder="MM/YYYY" value={form.expiry} onChange={set('expiry')} maxLength={7} /></label>
            </>
          )}
          {method === 'UPI' && (
            <label className="span2">UPI ID<input placeholder="name@bank" value={form.upiId} onChange={set('upiId')} /></label>
          )}
          {method === 'WALLET' && (
            <label className="span2">
              Wallet
              <select value={form.walletProvider} onChange={set('walletProvider')}>
                {WALLETS.map((w) => <option key={w}>{w}</option>)}
              </select>
            </label>
          )}
          {error && <p className="error span2">{error}</p>}
          <div className="span2 right">
            <button className="btn" disabled={busy}>Pay Now</button>
          </div>
          {isCard && <p className="muted small span2">Demo gateway: use test card 4111 1111 1111 1111, any 3-digit CVV and a future expiry.</p>}
        </form>
      </div>
    </div>
  );
}
