import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Avatar from '../components/Avatar.jsx';

/** "My Writers": the authors in the catalogue, each linking to their books. */
export default function Writers() {
  const [authors, setAuthors] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api('/api/authors').then(setAuthors).catch((e) => setError(e.message));
  }, []);

  if (error) return <p className="error">{error}</p>;
  if (!authors) return <p className="loading">Loading…</p>;

  return (
    <div>
      <h2>My Writers</h2>
      <div className="writers-grid">
        {authors.map((a) => (
          <div className="panel writer" key={a.id}>
            <Avatar author={a} />
            <div className="grow">
              <h3>{a.name}</h3>
              <p className="muted">{a.bio || 'No biography available.'}</p>
              <Link className="btn secondary" to={`/?q=${encodeURIComponent(a.name)}`}>View books</Link>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
