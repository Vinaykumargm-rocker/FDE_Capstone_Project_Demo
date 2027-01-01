import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import BookCard from '../components/BookCard.jsx';
import { SearchIcon } from '../components/Icons.jsx';
import { useStore } from '../store.jsx';

const FORMATS = [['PAPERBACK', 'Paperback'], ['HARDCOVER', 'Hardcover'], ['EBOOK', 'eBook']];
const LANGUAGES = ['English', 'Hindi'];
const SORTS = [
  ['relevance', 'Relevance'],
  ['price_asc', 'Price: low to high'],
  ['price_desc', 'Price: high to low'],
  ['rating', 'Rating'],
  ['newest', 'Newest'],
];
const PRICE_RANGES = [
  { label: 'All', min: '', max: '' },
  { label: 'Under ₹200', min: '', max: '200' },
  { label: '₹200 – ₹400', min: '200', max: '400' },
  { label: '₹400 – ₹600', min: '400', max: '600' },
  { label: 'Above ₹600', min: '600', max: '' },
];

export default function Catalogue() {
  const { user } = useStore();
  const [params, setParams] = useSearchParams();
  const [categories, setCategories] = useState([]);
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
  const priceIndex = PRICE_RANGES.findIndex((r) => r.min === minPrice && r.max === maxPrice);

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

  // Author and category links elsewhere change ?q=, so keep the search box in step with the URL.
  useEffect(() => setSearch(q), [q]);

  useEffect(() => {
    api('/api/categories').then(setCategories).catch((e) => setError(e.message));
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
      <aside className="sidebar" aria-label="Categories">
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
          <Field label="Search you want to read here">
            <input placeholder="Search" aria-label="Search by title or author" value={search} onChange={(e) => setSearch(e.target.value)} />
            <button type="submit" className="icon-btn" aria-label="Search"><SearchIcon /></button>
          </Field>
          <Field label="Language">
            <select className={language ? 'set' : ''} value={language} onChange={(e) => update({ language: e.target.value })}>
              <option value="">All</option>
              {LANGUAGES.map((l) => <option key={l}>{l}</option>)}
            </select>
          </Field>
          <Field label="Format (Paperback, ebook etc)">
            <select className={format ? 'set' : ''} value={format} onChange={(e) => update({ format: e.target.value })}>
              <option value="">All</option>
              {FORMATS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </Field>
          <Field label="Price Range">
            <select
              className={priceIndex === 0 ? '' : 'set'}
              value={priceIndex}
              onChange={(e) => {
                const range = PRICE_RANGES[Number(e.target.value)];
                if (range) update({ minPrice: range.min, maxPrice: range.max });
              }}
            >
              {priceIndex === -1 && <option value={-1}>₹{minPrice || 0} – {maxPrice ? `₹${maxPrice}` : 'any'}</option>}
              {PRICE_RANGES.map((r, i) => <option key={r.label} value={i}>{r.label}</option>)}
            </select>
          </Field>
          <Field label="Sort by">
            <select className={sort === 'relevance' ? '' : 'set'} value={sort} onChange={(e) => update({ sort: e.target.value })}>
              {SORTS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </Field>
        </form>

        {error && <p className="error">{error}</p>}

        {!filtered && (
          <>
            {user && <Section title="Recommended for You" books={sections.recommended} />}
            <Section title="Bestsellers this Month" books={sections.bestsellers} />
            <Section title="New Launches" books={sections.newLaunches} />
          </>
        )}

        <h2 className="results-title">{filtered ? 'Search results' : 'All Books'}</h2>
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

/** A filter box: small label above, flat control with an underline. */
function Field({ label, children }) {
  return (
    <label className="field">
      <span>{label}</span>
      <div className="field-row">{children}</div>
    </label>
  );
}

/** The wireframe shows three books per home section; the full list is in "All Books" below. */
function Section({ title, books }) {
  if (!books.length) return null;
  return (
    <div className="section">
      <h2>{title}</h2>
      <div className="grid">
        {books.slice(0, 3).map((b) => <BookCard key={b.id} book={b} />)}
      </div>
    </div>
  );
}
