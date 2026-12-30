/** Author photo, or a round placeholder with initials when the author has none. */
export default function Avatar({ author }) {
  if (author.photoUrl) {
    return <img className="avatar" src={author.photoUrl} alt={author.name} />;
  }
  const initials = author.name.split(/\s+/).map((w) => w[0]).slice(0, 2).join('').toUpperCase();
  return <div className="avatar" aria-hidden="true">{initials}</div>;
}
