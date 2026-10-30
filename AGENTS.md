# AYOO — Universal Android Project Instructions (Global V2 — Official Logo Brand)

> **ONE universal file for every AYOO Android Studio project.** Copy this file **unchanged** into the project root of the Customer, Vendor, or Rider app (next to `settings.gradle` / `settings.gradle.kts`). Keep `AYOO_DESIGN_SYSTEM.md` alongside it. This file guides the coding assistant; it is **not read by the running app**.

## 1. Scope and precedence

- Apply these instructions to all files beneath this repository root, unless narrower `AGENTS.md` files apply to a subdirectory or more specific user instructions override them.
- **Read `AYOO_DESIGN_SYSTEM.md` before changing UI-related code.** It is the single approved V2 reference for official logo usage, semantic color tokens, component assignments, Light/Dark/System themes, and accessible states.
- Preserve existing developer instructions. If this repository already has an `AGENTS.md`, **merge** rather than replace it; do not discard project-specific security, build, or workflow requirements.
- If a direct user request conflicts with this design guide, follow the latest explicit user request unless doing so would break functionality; flag consequential trade-offs.
- A request to "read/recognize the design system" is **not authorization to change UI or application code**.

## 2. Identify the current AYOO app — automatically

Before changing a screen, identify **this project's** app type by checking actual project metadata and the app's package/application ID (do not rely on the name of the chat):

| Project | Known package/application ID | Default mode on first install |
|---|---|---|
| AYOO Customer | `com.jcdevstudio.ayoocustomerapp` | **Light** |
| AYOO Vendor | `com.jcdevstudio.ayoovendorapp` | **Light** |
| AYOO Rider | `com.jcdevstudio.ayooriderapp.ui` | **Dark** |

- Prefer the current Gradle `applicationId` (including product flavors or suffixes where relevant); confirm using the manifest, app label, module structure, and existing features.
- **If identification is ambiguous, ask which AYOO app is open before choosing a default theme.** Do not silently treat every project as Rider.
- The **same design tokens and official brand color** work in all three projects. Only the approved app icon/silhouette, initial theme default, and existing app-specific behavior differ.
- Do not change package names or application IDs to make them match the table.

## 2A. Approved AYOO app identities (same official pink, different silhouettes)

| App | Approved image filename | White silhouette on the same `#EF06F1` background |
|---|---|---|
| Customer | `customer_icon.png` | Original rounded guitar-pick badge with `ay` |
| Rider | `rider_icon_logo.png` | Motorcycle helmet with `ay` inside |
| Vendor | `vendor_app_icon.png` | Storefront/awning with `ay` inside |

- These three image files are **references supplied separately**, not bundled with the Markdown documents. Inspect actual project assets before changing anything. If the approved image for this project is missing, report it; do not generate a replacement or silently substitute a generic icon.
- **All three logos share the exact brand background `#EF06F1`, with white graphics.** Distinction is shape, not a different app-specific color.
- Do not redraw the custom `ay` lettering using a font, modify geometry, add effects, or recolor logos for Dark Mode. Original marks use flat fills; no bevel, emboss, gradients, shadows or glow.
- Treat launcher/adaptive icons and splash marks as **brand assets**, not as Material theme-colored UI icons. Keep Android adaptive-icon safe area and appropriate monochrome-icon handling in mind if an icon update is separately authorized.
- Refer to the image/launcher implementation requirements in `AYOO_DESIGN_SYSTEM.md`; updating this document alone is not authorization to replace existing app icons.

## 3. AYOO theme contract

- Use semantic tokens from `AYOO_DESIGN_SYSTEM.md`, e.g. `colorBackground`, `colorSurface`, `colorPrimary`, `colorOnPrimary`, `colorTextPrimary`, `colorTextSecondary`, `colorBorder`, `colorSuccess`, `colorWarning`, `colorError`, `colorInfo`.
- Official **logo background** for all apps: `#EF06F1` (brand asset, **not** a default CTA or full-page color).
- Primary CTA in **Light Mode**: background `#C000C8`, text `#FFFFFF`.
- Primary CTA in **Dark Mode**: background `#C900CE`, text `#FFFFFF`.
- Main page background: **Light** `#F7F8FC`; **Dark** `#171827`.
- **Never invent a different palette for a different AYOO app.** The icons differ by silhouette, not by brand color. Use semantic V2 pink accents sparingly on neutral backgrounds. Apply functional warning/error/success colors consistently.
- `#EF06F1` with white text has insufficient contrast for normal UI text (~3.52:1); do not turn the logo color into a filled small-label button. Prefer the V2 contrast-safe `primary` tokens. Preserve decorative/logo marks as supplied.
- Support `Light`, `Dark`, and `System Default` when the user requests theme implementation or screen-wide theme application. For new theme selectors, store the chosen mode locally and honor the user's prior choice. `System Default` must track OS changes.
- A project's listed default is the **initial mode for users without a stored preference**, not a forced override of an existing preference.
- Ensure status/navigation bars, splash/launch, dialogs, sheets, input fields, keyboard insets, and icons follow theme where the app controls them.

## 4. Engineering rules: Android

1. Inspect the codebase before editing: Compose vs XML Views, Material version, existing `Theme`, colors, styles, navigation, preference storage, dependency versions, and existing Dark Mode support.
2. **Reuse the existing UI stack.** For Compose, use a centralized `ColorScheme`/theme and semantic references; for XML Views, use `res/values` and `res/values-night` resources and theme attributes. Do not migrate from Views to Compose (or vice versa) for styling alone.
3. Avoid literal HEX colors across screen components; centralize base/semantic tokens. Existing exceptions (approved official logos, photographs, brand illustrations, map tiles) may remain intentionally colored. Map former V1 purple-primary references to semantic V2 colors where UI theming is specifically authorized.
4. Use native Vector Drawables (`res/drawable/*.xml`) or existing Material/vector icon assets for ordinary UI symbols. Reuse existing icons when sensible. Approved branded app logos are *different from ordinary UI symbols*: use exact supplied artwork, with local PNG/WebP/adaptive-icon resources as appropriate; do not tint them using the theme. Use WebP for photographic/illustrative assets and mascots, not normal single-color UI icons. Avoid unnecessary libraries, large animated assets, and remote icon/theme fetches.
5. Keep theme switching local and lightweight: `DataStore` if already in use; otherwise an appropriate existing local settings method such as `SharedPreferences`. Do **not** add a database table, server API, or network round trip for a theme choice.
6. Avoid a bright flash on dark-theme startup. Apply the selected theme before displaying primary screens wherever the app architecture permits.
7. Meet accessibility targets: body text contrast >= 4.5:1; large text/icons and UI boundaries >= 3:1 where applicable; touch targets >= 48dp where feasible; support font scaling. Do not communicate status with color alone.
8. Do not force-color third-party maps, payment SDK views, camera previews, biometric/face-capture content, or embedded web content without checking their contracts. Theme only the app-owned surrounding chrome unless explicitly requested.
9. Preserve behavior across orientation, phone dimensions, system bars, IME/keyboard appearance, screen reader use, and existing navigation gestures.
10. Don't hard-code a global DayNight setting that discards already-saved user preferences.

## 5. Safety: protect the operational AYOO system

- **UI-only tasks must stay UI-only.** Do not alter booking assignment, Smart Dispatch, back-to-back bookings, rider acceptance, customer checkout, vendor order flow, courier tracking/GPS, face verification, attendance, wallets, settlement/payouts, COD allocation, permissions, notifications, or payment methods unless explicitly requested.
- Do not change API endpoints, request/response fields, database schemas, migrations, business rules, authentication, app signing, package IDs, or Play Store metadata as collateral styling work. Do not alter launcher icons or splash artwork as a side effect of a colors-only or documentation-only task.
- Do not re-implement prior AYOO phases or duplicate migrations. Inspect rather than assume a feature is missing.
- Prefer a **small patch** that can be reviewed over full-file rewrites. Preserve strings and translations, accessibility labels, loading/error/empty states, and responsiveness.
- Never commit credentials, signing files, secrets, service account JSON, local `.env` values, or private keys in a design-system patch.

## 6. Expected behavior for common prompts

| User says | Assistant should do |
|---|---|
| "Basahin ang AGENTS.md / design system" | Read and summarize only; do not edit application code. |
| "Palitan ang theme ng Rider app" | Confirm Rider project, use **Dark default**, implement requested styling according to both files, preserve existing logic. |
| "Palitan ang theme ng Vendor app" | Confirm Vendor project, use **Light default**, same token system. |
| "Palitan ang theme ng Customer app" | Confirm Customer project, use **Light default**, same token system. |
| "Ayusin ang booking bug" | Fix bug only; do not use it as an excuse to redesign the UI. |
| "Baguhin ang primary color" | Update the centralized V2 semantic token(s), examine both light/dark counterparts, and verify contrast and usages; preserve approved logo colors. |
| "Apply AYOO Global Design System V2" | Inspect existing theme first, patch UI theme only within the user-authorized scope; do not modify business logic or assets without authorization. |

## 7. Checks and handoff after authorized UI work

- Report which app/project was detected, which files changed, which official logo belongs to this app, and which theme mode is the initial default.
- Check Light, Dark and System modes where implemented; verify selection persistence and OS-driven changes; inspect all affected screens, dialogs and UI states.
- Run the existing project build or relevant tests **when practical**. If something cannot be run, say so rather than claiming success.
- Report any pre-existing issues or unavoidable exceptions; do not silently patch unrelated workflows.
- For requested design-only preparation, **do not auto-redesign all screens**. Confirm readiness and wait for the user's target screen or scope. If a user **explicitly requests V2 UI implementation**, apply the styles only within that request's screen/app scope.

**Design specification:** [`AYOO_DESIGN_SYSTEM.md`](./AYOO_DESIGN_SYSTEM.md)


## 8. V2 implementation handoff (when the user explicitly authorizes a UI patch)

1. Read this document and `AYOO_DESIGN_SYSTEM.md` **from the current project root**. Identify Customer/Vendor/Rider from the real Gradle `applicationId` and existing app structure.
2. Inspect the existing theme, semantic colors, design assets, light/dark preference, and screen styles. Keep the current Compose/XML architecture.
3. Implement V2 semantic colors and minimalist component styling only where authorized. Use `#EF06F1` for official brand artwork, not all screen backgrounds; use `#C000C8` (Light) / `#C900CE` (Dark) for white-label primary buttons.
4. Preserve the user's saved Light/Dark/System preference; first-install defaults are Customer **Light**, Vendor **Light**, Rider **Dark**.
5. Keep the working authentication, order/dispatch, vendor, payments, wallet/COD, GPS, and attendance flows unchanged. No database migrations, API changes, package ID changes, dependency upgrades or phase reapplications for branding.
6. Verify contrast, icon readability, keyboard/insets, a small phone viewport, dialog states, navigation, and all enabled theme modes. Report files changed, build/test outcome, and anything blocked by missing logo assets.

**V2 source of truth:** [`AYOO_DESIGN_SYSTEM.md`](./AYOO_DESIGN_SYSTEM.md). This document is the same in all three Android projects.
