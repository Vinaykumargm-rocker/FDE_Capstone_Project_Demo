import { useState } from 'react';

/** Book cover image; a coloured tile with the title when there is no URL or the image cannot be loaded. */
export default function Cover({ book, size = 'md' }) {
  const [failed, setFailed] = useState(false);
  if (book.coverUrl && !failed) {
    return <img className={`cover ${size}`} src={book.coverUrl} alt={book.title} onError={() => setFailed(true)} />;
  }
  const hue = (book.id * 47) % 360;
  return (
    <div
      className={`cover ${size}`}
      style={{ background: `linear-gradient(145deg, hsl(${hue} 60% 40%), hsl(${(hue + 40) % 360} 55% 25%))` }}
      aria-label={book.title}
    >
      <span>{book.title}</span>
    </div>
  );
}
