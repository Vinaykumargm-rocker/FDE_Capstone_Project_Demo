import { useState } from 'react';

/** Author photo, or a round placeholder with initials when the author has none or the image cannot be loaded. */
export default function Avatar({ author }) {
  const [failed, setFailed] = useState(false);
  if (author.photoUrl && !failed) {
    return <img className="avatar" src={author.photoUrl} alt={author.name} onError={() => setFailed(true)} />;
  }
  const initials = author.name.split(/\s+/).map((w) => w[0]).slice(0, 2).join('').toUpperCase();
  return <div className="avatar" aria-hidden="true">{initials}</div>;
}
