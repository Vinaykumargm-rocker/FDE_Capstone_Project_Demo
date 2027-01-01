import { Link } from 'react-router-dom';

/** "Home / Non-fiction / Self-help" trail; items without `to` are plain text (the current page). */
export default function Breadcrumbs({ items }) {
  return (
    <nav className="breadcrumbs" aria-label="Breadcrumb">
      {items.map((item, i) => (
        <span key={`${item.label}-${i}`}>
          {item.to ? <Link to={item.to}>{item.label}</Link> : item.label}
          {i < items.length - 1 && <span className="sep">/</span>}
        </span>
      ))}
    </nav>
  );
}

/** Breadcrumb items for a book's categories, each linking back to the filtered catalogue. */
export function categoryCrumbs(categories) {
  return categories.map((c) => ({ label: c, to: `/?category=${encodeURIComponent(c)}` }));
}
