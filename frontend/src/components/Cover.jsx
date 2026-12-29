/** Book cover placeholder (the seeded books have no image URL): a coloured tile with the title. */
export default function Cover({ book, size = 'md' }) {
  if (book.coverUrl) {
    return <img className={`cover ${size}`} src={book.coverUrl} alt={book.title} />;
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
