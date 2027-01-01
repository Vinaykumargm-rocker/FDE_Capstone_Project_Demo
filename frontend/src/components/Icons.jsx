/** Small line icons (24x24 grid) matching the wireframes; they inherit the text colour. */
function Icon({ size = 20, strokeWidth = 1.6, children }) {
  return (
    <svg
      width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth={strokeWidth} strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"
    >
      {children}
    </svg>
  );
}

export const BookIcon = (p) => (
  <Icon {...p}>
    <rect x="3" y="4" width="18" height="16" rx="1" />
    <path d="M12 4v16M6 8h3M6 11h3M15 8h3M15 11h3" />
  </Icon>
);

export const CartIcon = (p) => (
  <Icon {...p}>
    <circle cx="9" cy="20" r="1.3" />
    <circle cx="18" cy="20" r="1.3" />
    <path d="M2 3h3l2.6 12.2h11L21 7H6" />
  </Icon>
);

export const UserIcon = ({ size = 26, ...p }) => (
  <Icon size={size} {...p}>
    <circle cx="12" cy="12" r="10" />
    <circle cx="12" cy="10" r="3.2" />
    <path d="M5.8 18.6c1.4-2.6 3.6-3.8 6.2-3.8s4.8 1.2 6.2 3.8" />
  </Icon>
);

export const SearchIcon = (p) => (
  <Icon {...p}>
    <circle cx="11" cy="11" r="6.5" />
    <path d="M16 16l5 5" />
  </Icon>
);

export const BookmarkIcon = (p) => (
  <Icon {...p}>
    <path d="M6 3h12v18l-6-4-6 4z" />
    <path d="M12 7v5M9.5 9.5h5" />
  </Icon>
);

export const ArrowIcon = (p) => (
  <Icon {...p}>
    <path d="M4 12h16M14 6l6 6-6 6" />
  </Icon>
);

export const CardIcon = (p) => (
  <Icon {...p}>
    <rect x="2" y="5" width="20" height="14" rx="1.5" />
    <path d="M2 10h20M6 15h4" />
  </Icon>
);

export const CheckIcon = ({ size = 32, ...p }) => (
  <Icon size={size} strokeWidth={2.6} {...p}>
    <path d="M5 12.5l4.5 4.5L19 7.5" />
  </Icon>
);
