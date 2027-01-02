# UI/UX specification (applies to every app)

This is the concrete, measured specification. Follow it literally unless a
project explicitly overrides it. When you restyle anything, change the shared
component and every usage in the same change.

## 1. Colour

* Strict two-colour design in light mode: black `#000000` on white `#FFFFFF`.
* Dark mode is the exact inverse: white on black.
* **Text is never gray.** No 60–70 % gray for secondary text, placeholders,
  dates, hints, empty states, or status strips. Use full-contrast ink.
* Hierarchy comes from weight and style, not colour:
  * Primary: regular/bold ink.
  * Secondary/labels: italic ink.
* Disabled icons may use ~40 % alpha ink. Disabled **text** is not used; hide
  the action or keep it enabled with a message.
* No coloured error red/green. Errors are black, bold label + ink message.
* Nav bar inverts the page: black bar with white content on light; white bar
  with black content on dark.

## 2. Type

* Platform font (Roboto on Android) unless a font is explicitly chosen.
* Base body: 16 sp / 22 sp line height.
* Secondary/body-small: 13 sp / 18–20 sp.
* Metadata (dates, counts, units): 11 sp, italic.
* Titles: 17 sp SemiBold in bars; 16 sp bold in content headings.
* Section headers: 10 sp, bold, uppercase, ink.
* Do not flatten all text to one size. Do not introduce new sizes casually.
* Placeholders are the same size and line box as the input text, italic.
* Message/email header: bold 16 sp subject, then meta rows at 16 sp italic
  labels (`from`, `on`, `to`, `cc`, `bcc`), all the same line height.

## 3. Spacing scale

Only use `2 / 4 / 8 / 12 / 16` dp.

* Screen horizontal margin: **12 dp**, consistently on every screen and list.
* Compound row padding: 4 dp vertical, 12 dp horizontal.
* Gap between adjacent compound items: 4 dp (padding provides it).
* Section header: 8 dp above, 2 dp below.
* Top bar: 52 dp tall.
* Top-bar action slot: 44 dp wide × 52 dp high, 2 dp edge padding.
* Menu row: 38 dp tall, 12 dp horizontal content padding.
* Buttons/action rows: 9 dp vertical padding, 12 dp horizontal.
* Loading/empty/error copy: 12 dp horizontal, 12 dp vertical.
* No double margins: a screen that applies its own 12 dp margin must pass
  `indent = 0` to section headers inside it.

## 4. Shape

* **No rounded corners anywhere.** No rounded menus, dialogs, cards, buttons,
  text fields, or chips.
* Menus: square, 1 dp ink border, flat (zero elevation/shadow), page
  background.
* Buttons that start work: square, 1 dp ink border, text-sized (not
  full-width unless the action is the only content of the row).
* Chips: square, 1 dp border; active = inverted fill.

## 5. Top bar

* 52 dp tall, inverted colours, no divider line.
* Leading slot (44 × 52) holds Back **or** a primary leading action (for
  example Save draft). Both occupy the same slot; never add an extra spacer
  when a leading action exists.
* Title: 17 sp SemiBold, single line, ellipsis. If it opens a picker, append
  the down-arrow and make the whole title area clickable.
* Actions: 44 × 52 slots, 22 dp glyphs, flush to the right edge with 2 dp
  padding. The two rightmost actions must sit at identical x positions on
  every bar; adding a third action adds a slot on the left, not a shift.
* Menus anchored to a bar action open below the bar's bottom edge. Anchor them
  to a full-height slot.
* Search mode: Back on the **left**, input flexible, then scope/match actions.
  Placeholder is exactly `Search`. No X on the right.

## 6. Compound rows (conversations, maildirs, identities, contacts)

One anatomy, one component:

* Optional leading marker (selection check, unread dot, attachment icon).
* Bold 16 sp title on the first line, single line, ellipsis.
* Optional inline trailing metadata on the same line (time, size), 11 sp
  italic.
* Italic secondary line (13 sp) for snippet/subject/path/address.
* One trailing affordance, right-aligned: chevron for navigation, kebab for
  actions, check for selection.
* Padding 4 dp vertical / 12 dp horizontal; internal line heights 20/18.
* Selection checkmarks always use the same icon in the same right-hand slot.
* Message/email rows: sender 16 sp bold, date 11 sp italic, subject 13 sp
  regular ink. From-self messages show the first `To` address instead of the
  sender.

## 7. Settings rows and forms

* Section header as defined above.
* Settings items do not all need a subtitle. Prefer a single label, or a
  title plus value (like maildirt settings), over descriptive secondary lines.
* No instructional prose in settings pages (for example, "Move the side
  switch down to ..."). Keep labels and current values only.
* Value row: 16 sp title left, 13 sp italic value right, 4 dp vertical
  padding; tap opens the editor. No Edit item in the kebab.
* Form field:
  * Optional label above: 11 sp italic ink.
  * Input: 16 sp / 22 sp ink.
  * Placeholder: same 16 sp / 22 sp, italic.
  * One 1 dp rule under the field at ~25 % ink.
  * One-line fields: minimum height 36 dp, fixed, so the row does not change
    height when text is entered. Multi-line fields grow line by line.
* Password fields: the visibility icon must not increase the row height; use
  a 24 dp icon slot.
* Actions that start work (test connection, send): a compact bordered button
  sized to its text, left-aligned. No full-width bar, no redundant "Run".
  Result appears on the same line to the right, one line, ellipsized. A
  failure may also be shown as one inline line before the affected content.
* Menus: every kebab/dropdown uses the shared square bordered menu and compact
  38 dp items. No raw Material menu styling.

## 8. Feedback

* Validation and send failures keep the user's input and display one inline
  line: bold short label (`Not sent`, `Connection failed`) plus italic detail.
* Terminal/blocking errors may use a bordered StatusNote block: 1 dp ink
  border, bold 14 sp title, 13 sp message.
* No dialogs, no snackbars for errors, no red/green. A modal choice is a
  fullscreen view.
* Connection tests show `Testing…` then `OK` or a truncated failure reason.

## 9. Lists, empty states, scrolling

* Empty/loading copy: 13 sp italic ink at the 12 dp margin. Not 14/16 dp, not
  gray, not centered with extra padding.
* E-ink: paged scrolling by default, minimal motion, no flings.
* Paged scrolling must be reversible exactly: remember page anchors so
  down-then-up returns to the same row.
* Never clear a multi-selection for a non-destructive action (mark read);
  archive/delete/move may clear it.

## 10. Message/email rendering

* Strip `<style>`/`<link>` blocks from received HTML. Email CSS otherwise
  overrides app CSS and produces colored backgrounds, odd line heights and
  wide margins.
* Do not force `table-layout: fixed` or `td { width: auto }`; use
  `table-layout: auto`, width 100 %, and keep cell proportions.
* Header: bold subject, then a two-column table with a fixed ~54 dp italic
  label column (12 dp right padding) and values that wrap under themselves.
  `bcc` only when present.
* Attachments: one per line, icon prefix, name, size, share icon suffix. No
  "N attachments" summary.
* Source viewer: monospace, 12 px, body padding only (never padding on both
  `html` and `body`, which doubles to 24 px).

## 11. Navigation and navigation bar

* The nav bar is always visible, short (52 dp) and inverted.
* Back and leading actions share one slot; right actions occupy fixed slots.
* Search replaces the bar content, keeps the same height and slots.

## 12. Terminology and labels

* Keep labels short. No redundant verbs (`Run`, `Edit`, `Search maildir`).
* A menu action is `Go to`, `Refresh`, `Settings` in that order when all exist.
* Role/task assignment lives in one place (e.g. Settings → Roles), with the
  current value on the right side of the row.

## 13. Verification (mandatory)

* Build and install on the smallest target display before calling UI done.
* Measure with `uiautomator` bounds:
  * Adjacent one-line rows must start on a constant pitch.
  * Type into each field and re-dump: row height and everything below must not
    move.
  * Compare the two rightmost bar actions across screens; their x centers must
    match exactly.
* Check both light and dark modes when the app supports them.
* Do not rely on "looks fine"; record the measured numbers in the task notes.

## 14. The design routine (follow this order every time)

1. **Inventory first.** List every screen, state and entry point that uses the
   component or spacing you are about to change (list, detail, editor, picker,
   search, empty, error, light/dark, selection mode).
2. **Change the shared component, not the page.** Add or amend it once in the
   app's `Ui.kt`; pages may only supply content and one trailing action.
3. **Apply the token scale.** Use only 2/4/8/12 dp and the type roles; do not
   introduce a one-off size, colour or margin for a single screen.
4. **Use weight/italic for hierarchy.** Never gray. Never rounded corners.
5. **Update every call site in the same change**, then delete the old variant.
6. **Build and install on the smallest display** (Kompakt 480×800, 320×533 dp).
7. **Measure, do not eyeball.** Dump `uiautomator` bounds:
   * adjacent rows start on a constant pitch;
   * the two rightmost bar actions have identical x centres across screens;
   * typing into a field does not move the rows above or below;
   * the leading action and Back occupy the same slot.
8. **Check both themes** where supported (light = black-on-white, dark = the
   exact inverse; the bar always inverts the page).
9. **Record** the measured numbers and any adopted preference in the project
   context, and update this file if the rule itself changed.

A design change is not finished when it compiles; it is finished when the
measured geometry matches across all screens.

## 15. E-ink specifics

These override general mobile habits.

* **Two colours only.** Pure black and pure white. No gray text, no coloured
  states, no translucent text. Alpha is allowed only for disabled icons and
  the 1 dp field rule; never for readable copy.
* **No soft UI.** No shadows, elevation, blur, gradients, ripples or rounded
  corners. Surfaces are flat; separation comes from 1 dp black rules, spacing
  and inversion.
* **Inverted nav bar.** A solid black bar with white content (white bar with
  black content in dark mode) gives the eye a fixed orientation anchor.
* **Minimal motion.** No transitions, flings or animated indicators. Paged
  scrolling by default; a page turn lands on a deterministic row. Loading and
  status text is static.
* **Minimise redraws.** E-ink refreshes are slow and visible. Keep stable list
  keys, cached snapshots and derived indices, avoid recomputing large lists on
  every keystroke, and avoid continuous animation of any kind.
* **Legible glyphs.** 22 dp icons with solid, simple silhouettes; avoid hairline
  icon strokes below ~1.8 dp and avoid tiny metadata below 11 sp.
* **Compact but touchable.** Visual density is high (4 dp row padding), while
  top-bar actions keep 44×52 dp hit areas.
* **Full-width, single column.** 12 dp margins; no nested indents; no cards.
  Content should start at the same left edge on every screen.
* **Images.** Grayscale, cached, and never required for layout. Remote images
  are an explicit setting with a local cache so an offline device still renders
  previously seen messages.
* **Test on the panel.** Emulator geometry is necessary but not sufficient;
  verify the 480×800 Kompakt layout (320×533 dp) before shipping.
