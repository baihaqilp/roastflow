# RoastFlow web: design decisions

A working tool for one coffee business, used mostly on a phone in the processing yard and next to the roaster. Clarity under bright light and with wet or gloved hands beats decoration.

## Palette

- **Primary: `roast`** (`src/theme.ts`), roasted-bean browns from cream (`#fbf6f1`) to espresso (`#4a2716`). Filled buttons use shade 7 (`#80492a`). Mantine's default orange was dropped because white on orange-6 is 2.57:1.
- **Neutrals:** Mantine greys. Secondary text (`dimmed`) is gray-7, not Mantine's gray-6.
- **Status colors** (green, yellow, red, blue, gray, orange) appear only as light badge backgrounds behind near-black text. The badge always carries a text label, so color is never the only signal.

## Measured contrast (WCAG AA)

Every pair below was computed with the antislop contrast checker, not judged by eye.

| Pair | Ratio | Need |
| --- | --- | --- |
| White on roast-7 (filled button) | 7.23 | 4.5 |
| roast-9 on roast-1 (light button, badge) | 10.84 | 4.5 |
| gray-7 on white (secondary text) | 8.18 | 4.5 |
| gray-9 on any status-1 (badges) | ≥ 12.49 | 4.5 |
| White on red-9 (destructive submit) | 5.46 | 4.5 |
| gray-6 on white (input border, tree lines) | 3.32 | 3.0 |

These Mantine defaults fail and must not come back: white on green or yellow at any shade (green-9 is 4.37), white on red-6 (3.28), gray-6 text (3.32), and gray-4 input borders (1.49).

## Components and states

- **One `h1` per screen** via `PageTitle`, which also sets the tab title.
- **Loading** states name what is loading (`LoadingState`). **Errors** show the server message plus a retry (`QueryError`). **Empty** states say why the list is empty and what fills it (`EmptyState`).
- **Actions** appear only when the server would accept them (`nextActions`, `lotActions`). A disabled button always has its reason next to it, for example the end of the resting period.
- **Dates** start at today but are always visible and editable. Operators record when the event really happened.
- **Weights** use `WeightInput`, which keeps the raw text while typing (`1.` is not a number yet).
- **Navigation** is grouped by who uses it, the current page is marked by weight as well as tint, and a skip link leads to the content.
- **Motion:** Mantine transitions only, disabled under `prefers-reduced-motion`. There are no decorative animations. E2E runs with reduced motion so axe never scans a half-faded notification.
- **Tables** that scroll sideways on a phone use `ScrollTable`: a named region that can be focused and scrolled with the keyboard.
- **Type:** system fonts, so nothing has to download over mobile data.
