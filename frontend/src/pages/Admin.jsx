import { useState } from 'react';
import AuthorsTab from './admin/AuthorsTab.jsx';
import BooksTab from './admin/BooksTab.jsx';
import CategoriesTab from './admin/CategoriesTab.jsx';
import RequestsTab from './admin/RequestsTab.jsx';

const TABS = [
  { id: 'books', label: 'Books', Component: BooksTab },
  { id: 'authors', label: 'Authors', Component: AuthorsTab },
  { id: 'categories', label: 'Categories', Component: CategoriesTab },
  { id: 'requests', label: 'Book requests', Component: RequestsTab },
];

/** The store owner's workspace. Admins see only this; the customer screens are not reachable for them. */
export default function Admin() {
  const [tab, setTab] = useState('books');
  const { Component } = TABS.find((t) => t.id === tab);

  return (
    <div>
      <h1>Store administration</h1>
      <div className="tabs">
        {TABS.map((t) => (
          <button key={t.id} className={tab === t.id ? 'active' : ''} onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </div>
      <Component />
    </div>
  );
}
