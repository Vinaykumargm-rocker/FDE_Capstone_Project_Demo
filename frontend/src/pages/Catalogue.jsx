import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import BookCard from '../components/BookCard.jsx';
import { useStore } from '../store.jsx';

const FORMATS = ['PAPERBACK', 'HARDCOVER', 'EBOOK'];
const LANGUAGES = ['English', 'Hindi'];
const SORTS = [
  ['relevance', 'Relevance'],
  ['price_asc', 'Price: low to high'],
  ['price_desc', 'Price: high to low'],
  ['rating', 'Rating'],
  ['newest', 'Newest'],
];

export default function Catalogue() {
  const { user } = useStore();
  const [params, setParams] = useSearchParams();
  const [categories, setCategories] = useState([]);
  const [brands, setBrands] = useState([]);
  const [result, setResult] = useState(null);
  const [sections, setSections] = useState({ recommended: [], bestsellers: [], newLaunches: [] });
  const [error, setError] = useState('');

  const category = params.get('category') || 'All';
  const q = params.get('q') || '';
  const language = params.get('language') || '';
  const brand = params.get('brand') || '';
  const format = params.get('format') || '';
  const minPrice = params.get('minPrice') || '';
  const maxPrice = params.get('maxPrice') || '';
  const sort = params.get('sort') || 'relevance';
  const page = Number(params.get('page') || 0);
  const [search, setSearch] = useState(q);

  const filtered = category !== 'All' || q || language || brand || format || minPrice || maxPrice;

  function update(changes) {
    const next = new URLSearchParams(params);
    Object.entries(changes).forEach(([key, value]) => {
      const empty = value === '' || value == null || (key === 'category' && value === 'All');
      if (empty) next.delete(key);
      else next.set(key, value);
    });
    if (!('page' in changes)) next.delete('page');
    setParams(next);
  }

  useEffect(() => {
    api('/api/categories').then(setCategories).catch((e) => setError(e.message));
    api('/api/brands').then(setBrands).catch((e) => setError(e.message));
  }, []);

  // Home sections: recommended (logged-in only), bestsellers, new launches.
  useEffect(() => {
    Promise.all([
      user ? api('/api/books/recommended') : Promise.resolve([]),
      api('/api/books/bestsellers'),
      api('/api/books/new-launches'),
    ])
      .then(([recommended, bestsellers, newLaunches]) => setSections({ recommended, bestsellers, newLaunches }))
      .catch((e) => setError(e.message));
  }, [user]);

  useEffect(() => {
    const qs = new URLSearchParams({ sort, page, size: 12 });
    if (category !== 'All') qs.set('category', category);
    if (q) qs.set('q', q);
    if (language) qs.set('language', language);
    if (brand) qs.set('brand', brand);
    if (format) qs.set('format', format);
    if (minPrice) qs.set('minPrice', minPrice);
    if (maxPrice) qs.set('maxPrice', maxPrice);
    api(`/api/books?${qs}`).then(setResult).catch((e) => setError(e.message));
  }, [category, q, language, brand, format, minPrice, maxPrice, sort, page]);

  return (
    <div className="catalogue">
      <aside className="sidebar">
        <h4>Categories</h4>
        <ul>
          {['All', ...categories.map((c) => c.name)].map((name) => (
            <li key={name}>
              <button className={category === name ? 'active' : ''} onClick={() => update({ category: name })}>
                {name}
              </button>
            </li>
          ))}
        </ul>
      </aside>

      <section className="results">
        <form className="filters" onSubmit={(e) => { e.preventDefault(); update({ q: search.trim() }); }}>
          <input
            placeholder="Search by title or author"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select value={language} onChange={(e) => update({ language: e.target.value })}>
            <option value="">Any language</option>
            {LANGUAGES.map((l) => <option key={l}>{l}</option>)}
          </select>
          <select value={brand} onChange={(e) => update({ brand: e.target.value })}>
            <option value="">Any brand</option>
            {brands.map((b) => <option key={b}>{b}</option>)}
          </select>
          <select value={format} onChange={(e) => update({ format: e.target.value })}>
            <option value="">Any format</option>
            {FORMATS.map((f) => <option key={f} value={f}>{f.charAt(0) + f.slice(1).toLowerCase()}</option>)}
          </select>
          <input
            className="price-input" type="number" min="0" placeholder="Min ₹"
            value={minPrice} onChange={(e) => update({ minPrice: e.target.value })}
          />
          <input
            className="price-input" type="number" min="0" placeholder="Max ₹"
            value={maxPrice} onChange={(e) => update({ maxPrice: e.target.value })}
          />
          <select value={sort} onChange={(e) => update({ sort: e.target.value })}>
            {SORTS.map(([value, label]) => <option key={value} value={value}>Sort: {label}</option>)}
          </select>
          <button className="btn">Search</button>
        </form>

        {error && <p className="error">{error}</p>}

        {!filtered && (
          <>
            {user && <Section title="Recommended for You" books={sections.recommended} />}
            <Section title="Bestsellers this Month" books={sections.bestsellers} />
            <Section title="New Launches" books={sections.newLaunches} />
          </>
        )}

        <h2>{filtered ? 'Search results' : 'All Books'}</h2>
        {result && result.content.length === 0 && <p className="muted">No books match your filters.</p>}
        <div className="grid">
          {result?.content.map((b) => <BookCard key={b.id} book={b} />)}
        </div>
        {result && result.totalPages > 1 && (
          <div className="pager">
            <button className="btn secondary" disabled={page === 0} onClick={() => update({ page: page - 1 })}>
              ‹ Prev
            </button>
            <span>Page {page + 1} of {result.totalPages}</span>
            <button
              className="btn secondary" disabled={page + 1 >= result.totalPages}
              onClick={() => update({ page: page + 1 })}
            >
              Next ›
            </button>
          </div>
        )}
      </section>
    </div>
  );
}

function Section({ title, books }) {
  if (!books.length) return null;
  return (
    <div className="section">
      <h2>{title}</h2>
      <div className="scroller">
        {books.map((b) => <BookCard key={b.id} book={b} />)}
      </div>
    </div>
  );
}
