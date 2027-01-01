# Design system

The web UI in [`frontend/`](../frontend) uses a dark, flat style modelled on IBM's Carbon design language: square
corners, grey layers, one blue action colour. It is plain CSS in [`frontend/src/styles.css`](../frontend/src/styles.css)
with CSS variables; there is no component library. Related: [PRODUCT-REQUIREMENTS](PRODUCT-REQUIREMENTS.md).

![Catalogue](screenshots/catalogue.png)

## 1. Colour tokens

| Token | Value | Use |
|---|---|---|
| `--bg` | `#161616` | Page background |
| `--nav` | `#0d0d0d` | Top bar |
| `--card` | `#262626` | Panels, book cards, sidebar |
| `--card-2` | `#333333` | Secondary buttons, chips, tab buttons, inset blocks |
| `--text` | `#f4f4f4` | Body text |
| `--muted` | `#a8a8a8` | Labels, helper text, inactive links |
| `--blue` | `#0f62fe` | Primary action, active tab, selected category |
| `--blue-hover` | `#0353e9` | Primary action on hover |
| `--red` | `#fa4d56` | Errors, danger button, cart badge |
| `--green` | `#24a148` | Success toast, saving line in the totals |
| `--amber` | `#f1c21b` | Warning tick on the confirmation page |

Links use `#78a9ff`. Input fields are `#393939` with a 1px bottom border `#6f6f6f` (the Carbon "filled" field).
Contrast: text `#f4f4f4` on `#262626` and white on `#0f62fe` are both well above 4.5:1; muted text `#a8a8a8` on
`#262626` is about 5.7:1. This was calculated, not tested with an accessibility tool.

## 2. Typography and spacing

- System font stack from the browser; base size 16px. Headings use the default weight scale; prices use 600.
- Prices: `.price` 1.2rem, `.price.big` 1.8rem on the product page. Helper text: `.small` 0.8rem.
- Spacing is in `rem` steps of 0.25 (panel padding 1.25rem, card padding 0.9rem, grid gap 1rem). Page width is capped at
  1280px (`main`).
- Corners are square on purpose; only chips and status pills are fully round (`border-radius: 999px`).

## 3. Components

| Component | Class | Notes |
|---|---|---|
| Button | `.btn` | Blue. Variants `.secondary` (grey), `.danger` (red), `.full` (100% wide). Disabled at 50% opacity |
| Text link button | `.link-btn` | Used for small in-row actions such as "Edit" |
| Login page | `.panel.narrow`, `.pw-field`, `.eye`, `.switch-mode` | Centred card: Email, Password with an eye toggle, "New user? Register here" swaps in the Name field |
| Panel | `.panel` | Grey card. `.panel.narrow` is the centred 420px card (login page and empty states) |
| Form | `.form`, `.form.two-col`, `.span2` | Label above field; two-column grid with full-width rows |
| Tabs | `.tabs` | Equal-width buttons; active is blue. Used for payment method and the admin workspace |
| Book card | `.book-card` | Cover, title, author link, chips, price, delivery date, add buttons |
| Cover | `.cover.sm/.md/.lg` | Open Library cover image by ISBN; a generated coloured tile with the title when the URL is missing or fails to load. Authors use the same rule with an initials avatar |
| Chip | `.chip` | Category and format labels |
| Status pill | `.status` | Colour by status, see below |
| Stepper | `.stepper` | Quantity minus / plus in the cart |
| Toast | `.toast`, `.toast.error` | Top centre, green or red |
| Admin table | `.admin-table` | Dense table with an Edit link per row; used in the admin tabs |
| Checkbox group | `fieldset.checks` | Category selection in the book form |

### Status pills

| Class | Colour | Meaning |
|---|---|---|
| `.status.confirmed`, `.approved`, `.added` | green `#198038` | Paid order; book request approved or added |
| `.status.pending_payment`, `.submitted` | amber `#8e6a00` | Waiting: unpaid order, request not yet reviewed |
| `.status.cancelled`, `.rejected` | red `#8a3038` | Cancelled order, rejected request |

## 4. Layout patterns

- **Catalogue:** 220px sidebar of categories (sticky) beside a result grid of cards; horizontal scrollers for
  Recommended, Bestsellers and New Launches.
- **Product page:** large cover left, facts and actions right; then reviews, related reads, cross-sell and up-sell.
- **Cart:** two columns, lines on the left and a sticky 360px Grand Total panel on the right.
- **Payment:** a left list of methods (card, UPI, wallet) and the form on the right.
- **Admin:** one page `/admin` with four tabs (Books, Authors, Categories, Book requests). The Books, Authors and Categories tabs have an "Add" button that
  opens a form, and a table whose rows have an "Edit" link (the Books table shows stock in red when it is 0).

![Book page](screenshots/book-detail.png)

![Writers](screenshots/writers.png)

## 5. Two navigation bars

The same `Navbar` component renders one of two bars by role:

| Role | Bar |
|---|---|
| Guest or customer | Brand, My Orders, My Wishlist, My Writers, Request a Book, cart icon with a count badge, name with gift points and Logout, or (when logged out) the user icon that links to `/login` |
| Admin | Brand with "Admin", the admin's name and Logout. No cart, orders or wishlist |

`App.jsx` also restricts the routes: an admin is redirected to `/admin` from every other path, and a non-admin has no
`/admin` route at all. This separation is in the UI only; the server still decides what each role may call.

## 6. Rules for new screens

1. Reuse the tokens above; do not add a new colour without adding it to `:root`.
2. Primary action is blue and there is only one per view; destructive actions are red.
3. Every status shown to a user uses `.status` with the lower-case status name as a second class.
4. Show errors from the API's RFC 7807 `detail` in a `.toast.error` or inline `.error` text.
5. Prices go through `money()` and dates through `deliveryDate()` / `dateTime()` in `frontend/src/format.js`.
