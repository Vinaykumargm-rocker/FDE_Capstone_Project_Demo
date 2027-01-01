import { useEffect, useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { CardIcon } from '../components/Icons.jsx';
import { money } from '../format.js';
import { useStore } from '../store.jsx';

const METHODS = [
  ['CREDIT_CARD', 'Credit Card'],
  ['DEBIT_CARD', 'Debit card'],
  ['UPI', 'UPI'],
  ['WALLET', 'Wallet'],
];
const WALLETS = ['Paytm', 'PhonePe', 'Amazon Pay'];

/** Instant client-side checks; the server (and gateway) remain the source of truth. */
function paymentProblem(method, f) {
  if (method === 'CREDIT_CARD' || method === 'DEBIT_CARD') {
    if (!/^\d{13,19}$/.test(f.cardNumber.replace(/[\s-]/g, ''))) return 'Enter a valid card number';
    if (!f.nameOnCard.trim()) return 'Name on card is required';
    if (!/^\d{3}$/.test(f.cvv)) return 'CVV must be 3 digits';
    const m = /^(\d{2})\/(\d{4})$/.exec(f.expiry);
    if (!m || Number(m[1]) < 1 || Number(m[1]) > 12) return 'Expiry must be MM/YYYY';
  }
  if (method === 'UPI' && !/^[\w.-]{2,}@[\w.-]{2,}$/.test(f.upiId.trim())) return 'Enter a valid UPI ID (name@bank)';
  return '';
}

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
    const problem = paymentProblem(method, form);
    if (problem) {
      setError(problem);
      return;
    }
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
                <input placeholder="XXXX-XXXX-XXXX-XXXX" value={form.cardNumber} onChange={set('cardNumber')} inputMode="numeric" maxLength={23} />
              </label>
              <label>Name on Card<input placeholder="Name" value={form.nameOnCard} onChange={set('nameOnCard')} maxLength={100} /></label>
              <label>CVV<input placeholder="XXX" value={form.cvv} onChange={set('cvv')} maxLength={3} type="password" inputMode="numeric" /></label>
              <label>Date of Expiry<input placeholder="MM/YYYY" value={form.expiry} onChange={set('expiry')} maxLength={7} /></label>
            </>
          )}
          {method === 'UPI' && (
            <label className="span2">UPI ID<input placeholder="name@bank" value={form.upiId} onChange={set('upiId')} maxLength={100} /></label>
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
            <button className="btn icon" disabled={busy}>Pay Now <CardIcon /></button>
          </div>
          <p className="muted small span2">
            Demo gateway: {isCard && 'test card 4111 1111 1111 1111 succeeds (any 3-digit CVV, future expiry); 4000 0000 0000 0002 is declined and 4000 0000 0000 9995 has insufficient funds.'}
            {method === 'UPI' && 'any name@bank succeeds; an ID starting with fail@ is declined.'}
            {method === 'WALLET' && 'payments above ₹10,000 are declined.'}
          </p>
        </form>
      </div>
    </div>
  );
}
