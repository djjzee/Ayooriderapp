# AYOO Global Design System V2 — Official Logo-Based Branding (Android Light + Dark)

**Status:** Approved V2 brand foundation / project-wide color standard  
**Applicability:** AYOO Customer, Vendor, Rider Android apps (same file in all project roots)  
**Companion instructions:** `AGENTS.md`  
**Goal:** Modern Minimalist, professional, accessible AYOO magenta/pink-accented UI inspired by the official app-logo color; no excessive neon and no runtime theme service.

> This file defines **visual tokens and rules**, not a demand to immediately redesign an existing working app. Apply it when a UI change is expressly requested. The app must use **local Android resources** at runtime.

## 1. Project defaults (universal file, app-aware)

| App | Known `applicationId` | First-launch default | Available theme modes |
|---|---|---|---|
| Customer | `com.jcdevstudio.ayoocustomerapp` | **Light** | Light / Dark / System |
| Vendor | `com.jcdevstudio.ayoovendorapp` | **Light** | Light / Dark / System |
| Rider | `com.jcdevstudio.ayooriderapp.ui` | **Dark** | Light / Dark / System |

The listed default applies **only if no saved choice exists**. A manual user choice always takes precedence. If `System` is chosen, follow Android's system theme, including subsequent OS changes. Detect the actual project; never hardwire Rider's default into Vendor or Customer.

## 1A. The official AYOO family of app logos

The three **user-approved** icons use the **same solid magenta background `#EF06F1` and white silhouette**, changing **shape, not color**, to indicate the app role:

| Android app | Official source image filename | Distinguishing silhouette |
|---|---|---|
| Customer | `customer_icon.png` | Original AYOO rounded guitar-pick containing the custom lowercase `ay` mark |
| Rider | `rider_icon_logo.png` | Motorcycle helmet containing the `ay` mark |
| Vendor | `vendor_app_icon.png` | Storefront/awning containing the `ay` mark |

These files were supplied separately as approved image references; **this two-Markdown-file design-system distribution does not contain bitmap artwork**. Check whether the real images already exist in the Android project before using them. Do not invent or recolor missing assets.

**Official logo rules**

- Exact logo background: `#EF06F1` (sampled from the three approved source images). White logo geometry: `#FFFFFF`.
- Keep the actual approved logo shapes, lettering, orientation and proportions. The `ay` mark is custom artwork: do not reconstruct its letters with Fredoka/Poppins/Roboto or any other font.
- These logos have **flat, clean, solid fills**. Never add gradients, shadow, gloss, bevel/emboss, outer stroke, 3D, or unrelated symbols.
- Display the same approved logo in Light and Dark themes, **without automatic tinting**. Theme colors apply to app-owned interface elements, not to the branded logo pixels.
- Use original locally supplied imagery for launcher icons, splash/logo uses and brand marks as appropriate; do not replace with generic `store`, `bike`, `helmet`, or `shopping-bag` icons. Launcher replacement is a separate authorized task.
- For any Android adaptive icon conversion, respect Android's foreground safe area/masking and verify appearance on multiple launcher masks; don't unintentionally crop the logo. Preserve an existing working monochrome-icon asset unless its replacement is specifically approved.

## 2. Brand primitives — exact approved HEX colors

| Palette token | HEX | Purpose |
|---|---|---|
| `brandPrimary` | `#C000C8` | Contrast-safe primary CTA in Light Mode; white label |
| `brandDeepPink` | `#711477` | Dark magenta for text on soft pink |
| `brandDarkAccent` | `#C900CE` | Contrast-safe primary CTA in Dark Mode; white label |
| `brandSoftPink` | `#FCEBFC` | Selected/secondary surface in Light Mode |
| `brandLogoPink` | `#EF06F1` | Exact official app logo background; not a white-label small-text button |
| `brandHoney` | `#E7AD2B` | Honey points/rewards, **not body text on light** |
| `successBase` | `#25866B` | Success identity |
| `warningBase` | `#C48A22` | Warning identity |
| `errorBase` | `#C84D61` | Error identity |
| `infoBase` | `#3577C5` | Information identity |

**Usage guideline:** ~70–80% neutral backgrounds/surfaces, ~15–20% deliberate AYOO magenta accents, ~5–10% status/reward/marketing accents. Do not use brand gradient fills for ordinary screens or buttons. Keep full-screen bright magenta only for explicitly approved brand-centric artwork, not general application pages. The same palette applies to **all** three apps; do not assign one hue per role.

## 3. EXACT semantic colors — Light Mode

| Component / semantic token | HEX | Notes |
|---|---|---|
| `background` | `#F7F8FC` | Main page / screen background |
| `surface` | `#FFFFFF` | Cards, sheets, dialogs |
| `surfaceElevated` | `#FFFFFF` | Popovers, elevated panels, subtle shadow/border |
| `surfaceSoft` | `#FCEBFC` | Selected/soft pink surface |
| `primary` | `#C000C8` | Primary button / active emphasis |
| `onPrimary` | `#FFFFFF` | Text and icons inside primary button |
| `primaryPressed` | `#A400AC` | Pressed state; keep readable white text |
| `secondaryButton` | `#FCEBFC` | Secondary button background |
| `onSecondaryButton` | `#711477` | Secondary button text |
| `textPrimary` | `#202134` | Headings, normal body text |
| `textSecondary` | `#687083` | Secondary labels and helper text |
| `textOnSoft` | `#711477` | Text on soft pink surfaces |
| `heading` | `#202134` | Major headings |
| `headerBackground` | `#FFFFFF` | App bar / top bar |
| `headerForeground` | `#202134` | Top bar labels/icons |
| `navigationBackground` | `#FFFFFF` | Bottom nav / navigation rail |
| `navigationActive` | `#B000B8` | Active icon AND caption, contrast-safe on white |
| `navigationInactive` | `#687083` | Inactive icon AND caption: readable small text |
| `inputBackground` | `#FFFFFF` | Text field surface |
| `inputText` | `#202134` | Entered text |
| `inputHint` | `#687083` | Placeholder/helper text |
| `inputBorder` | `#DADCE7` | Unfocused outline |
| `inputFocusBorder` | `#C000C8` | Focused outline |
| `divider` | `#E5E6EE` | Hairlines / separators |
| `iconPrimary` | `#202134` | Standard icon |
| `iconSecondary` | `#687083` | Muted icon |
| `iconOnPrimary` | `#FFFFFF` | Icon on primary CTA |
| `switchChecked` | `#C000C8` | Toggles / selection |
| `progressActive` | `#C000C8` | Spinner/progress bar |
| `scrim` | `#66000000` | 40% black overlay for modal |
| `disabledBackground` | `#E5E6EE` | Disabled control surface |
| `disabledForeground` | `#5C6375` | Disabled label; remain visibly disabled |

The original `#EF06F1` logo pink has about **3.52:1** contrast against white, below the 4.5:1 ordinary-body-text target. It is intentionally **not** used for white-label primary CTA buttons. `#C000C8` + white exceeds 4.5:1.

For status text/badges, see Section 5: **do not automatically use white body text on `warningBase`**.

## 4. EXACT semantic colors — Dark Mode

| Component / semantic token | HEX | Notes |
|---|---|---|
| `background` | `#171827` | Main page / screen background (not pure black) |
| `surface` | `#242539` | Cards, bottom nav, panels |
| `surfaceElevated` | `#303149` | Dialogs, elevated panels, popovers |
| `surfaceSoft` | `#303149` | Selected/soft dark surface |
| `primary` | `#C900CE` | Primary CTA: readable magenta with white label |
| `onPrimary` | `#FFFFFF` | Text and icons inside primary button |
| `primaryPressed` | `#B000B8` | Pressed dark-theme CTA; keep readable white text |
| `secondaryButton` | `#303149` | Secondary button background |
| `onSecondaryButton` | `#F5F3FA` | Secondary button text |
| `textPrimary` | `#F5F3FA` | Headings, normal body text |
| `textSecondary` | `#B5B8CC` | Secondary labels, helper text |
| `textOnSoft` | `#F5F3FA` | Text on elevated dark surface |
| `heading` | `#F5F3FA` | Major headings |
| `headerBackground` | `#171827` | Top bar / app bar |
| `headerForeground` | `#F5F3FA` | Top bar labels/icons |
| `navigationBackground` | `#242539` | Bottom nav / navigation rail |
| `navigationActive` | `#F0A4F1` | Active icon AND caption |
| `navigationInactive` | `#B5B8CC` | Inactive icon AND caption |
| `inputBackground` | `#303149` | Text field surface |
| `inputText` | `#FFFFFF` | Entered text |
| `inputHint` | `#B5B8CC` | Placeholder/helper text |
| `inputBorder` | `#666880` | Unfocused outline |
| `inputFocusBorder` | `#F0A4F1` | Focused outline |
| `divider` | `#414258` | Hairlines / separators |
| `iconPrimary` | `#F5F3FA` | Standard icon |
| `iconSecondary` | `#B5B8CC` | Muted icon |
| `iconOnPrimary` | `#FFFFFF` | Icon on primary CTA |
| `switchChecked` | `#F0A4F1` | Toggles / selection |
| `progressActive` | `#F0A4F1` | Spinner/progress bar |
| `scrim` | `#99000000` | 60% black overlay for modal |
| `disabledBackground` | `#38394C` | Disabled control surface |
| `disabledForeground` | `#B5B8CC` | Disabled label; use opacity carefully |

`#F0A4F1` is for readable **on-dark active navigation**, focus indicators and accents, not a replacement for the filled-button primary `#C900CE`. `#C900CE` + white text exceeds 4.5:1.

## 5. Functional states — BOTH modes

Base colors in Section 2 identify intent. For small text and filled buttons use the **contrast-safe** variants here.

| Purpose | Light text/icon | Light soft badge surface | Dark text/icon | Dark soft badge surface | Filled background + foreground when needed |
|---|---|---|---|---|---|
| Success / Delivered / Online | `#237B62` | `#E7F5EE` | `#69D4AC` | `#193E35` | `#237B62` + `#FFFFFF` |
| Warning / Pending | `#8C5B12` | `#FFF4DE` | `#F1C36D` | `#45371F` | `#8C5B12` + `#FFFFFF` |
| Error / Cancelled | `#BD4054` | `#FCECEF` | `#FF8798` | `#4A2731` | `#BD4054` + `#FFFFFF` |
| Info / Updates | `#3577C5` | `#EAF2FC` | `#82B9FA` | `#1D3656` | `#3577C5` + `#FFFFFF` |

- Use both **label and icon** for statuses; never only a color dot.
- Make destructive buttons visually distinct from the ordinary magenta CTA and require any existing confirmation rules.
- Rewards: `#E7AD2B` can be used for icons/illustrations; for small text on white use `#5F4610` instead.
- Bright official logo pink `#EF06F1` is reserved for brand/logo artwork and intentional decorative accents; for readable magenta small text on white use `#B000B8` instead.
- Error/help text must remain readable under font scaling and accessibility contrast requirements.

## 6. Component design mapping — no guessing by screen

| UI element | Light Mode | Dark Mode |
|---|---|---|
| Full screen | `background` | `background` |
| Primary button | `primary` BG + `onPrimary` label/icon | `primary` BG + `onPrimary` label/icon |
| Secondary button | `secondaryButton` BG + `onSecondaryButton` label | Same semantic tokens, dark values |
| Outlined button | Transparent/surface BG + `primary` label + `primary` outline | Transparent/surface BG + `#F0A4F1` label/outline |
| Card/list row | `surface` BG + `textPrimary` + subtle `divider` | `surface` BG + `textPrimary` + subtle `divider` |
| Top app bar | `headerBackground`, `headerForeground` | `headerBackground`, `headerForeground` |
| Bottom navigation | `navigationBackground`, `navigationActive` / `navigationInactive` | Corresponding dark tokens |
| Text field | `inputBackground`, `inputText`, `inputHint`, `inputBorder` | Corresponding dark tokens |
| Focused text field | `inputFocusBorder` | `inputFocusBorder` |
| Dialog/modal | `surfaceElevated` + `textPrimary` | `surfaceElevated` + `textPrimary` |
| Bottom sheet | `surface` + `textPrimary` | `surfaceElevated` + `textPrimary` |
| Switch/check/radio | `switchChecked` when selected | `switchChecked` when selected |
| Loading indicator | `progressActive` | `progressActive` |
| Snackbars/toasts | Themed container/text, readability first | Themed container/text, readability first |
| Disabled controls | `disabledBackground`, `disabledForeground` | Corresponding dark tokens |
| Status badges | Section 5 functional colors | Section 5 functional colors |
| System/status/nav bars | Light surfaces with dark icons where supported | Dark surfaces with light icons where supported |

**Examples:**

- Dark Mode `Accept Booking` button: **BG `#C900CE`**, **text `#FFFFFF`**, optional icon `#FFFFFF`.
- Light Mode `Accept Booking` button: **BG `#C000C8`**, **text `#FFFFFF`**.
- Dark Mode `View Details` secondary button: **BG `#303149`**, **text `#F5F3FA`**.
- Light Mode `View Details` secondary button: **BG `#FCEBFC`**, **text `#711477`**.
- Rider online badge: use `Success`, not the standard magenta CTA color.

### Implementation notes for component colors

- `brandLogoPink` is **only** the official brand background color; `primary` is the accessible filled CTA color. Do not alias them to one variable.
- Primary buttons: White label/icon, disabled and pressed states from selected theme; loading spinners adopt appropriate `onPrimary` when inside primary buttons.
- Selected bottom navigation and focused inputs: Use **Light** active pink `#B000B8` / focus `#C000C8` and **Dark** active pink `#F0A4F1`. Keep unselected elements subdued but readable.
- Google sign-in: Prefer the official Google sign-in presentation and accessibility requirements applicable to the existing provider SDK. Do not recolor Google's trademark as AYOO pink; retain existing sign-in flow and proper button sizing.
- Use **status colors** for rider online/offline, delivery states, cancellation and alerts; never substitute logo pink for semantic status meaning.
- For images/maps/external SDK content, retain original content color and theme only app-owned chrome.

## 7. Layout, type, shape and motion

- Prefer the app's existing typography system. Where licensed and already installed, **Poppins** is suitable for branding/headings; Android's default Roboto is fine for readable system text. **Do not add font downloads** merely to change colors.
- Maintain consistent spacing (e.g., an **8dp spacing grid** where compatible with the current layout), comfortable form heights, and accessible text sizes.
- Cards: subtle borders or light elevation, moderate corner radii (~12–16dp); primary buttons ~10–14dp. Do not introduce excessive rounding, big shadows or glass effects.
- Native Material ripple/pressed feedback preferred. Keep nonessential animation subtle and respect reduced-motion preferences where applicable.
- Use a calm, business-ready **Modern Minimalist** interface. Avoid intense gradients, glowing magenta borders, blinking elements, saturated full-screen magenta fills and heavy bitmap backgrounds. Distinguish primary/secondary/destructive actions without relying on hue alone.
- Any planned layout adjustment must keep important driver/rider/vendor/customer actions obvious, tappable and readable on small screens and with the keyboard visible.
- Prefer compact login forms, concise headings, flat controls, clear field focus and appropriately sized primary/Google sign-in buttons; never copy a rendered mockup as a full-screen bitmap instead of native interactive controls. Preserve the working authentication implementation.

## 8. Icons and illustrations

- **Standard monochrome UI icons:** native Android **Vector Drawable XML**, including Home, Bookings, Wallet, Profile, Search, Notifications, Back, Settings, Check, Close. These ordinary icons are separate from approved branded app logos.
- If the project uses **Jetpack Compose**, the existing Compose Material vector icon API is also acceptable; retain the same token-based tint rules.
- Source `.svg` artwork may be converted to Android VectorDrawable XML if compatible; don't assume Android's `ImageView` supports raw SVG directly.
- **`.webp`** for mascots, promotional artwork, photos, store/product thumbnails, or complex textured graphics. Approved logo PNGs may remain source assets; if converting, keep transparency/edges/artwork exact.
- For launcher/splash app branding use the correct **approved Customer/Rider/Vendor logo** from Section 1A; do not reinterpret it as a tinted Material icon, and do not make a launcher-asset change without explicit approval.
- Tint standard icons using `iconPrimary`, `iconSecondary`, `navigationActive`, `navigationInactive`, or `iconOnPrimary` as appropriate; **do not export a magenta and a white bitmap copy of every icon**.
- Target ~24dp standard icon size, with accessible **>=48dp tap area** around interactive icons where practical.

## 9. Theme architecture and persistence

**For Compose projects**

- Prefer an existing Material 3 `lightColorScheme` and `darkColorScheme`, or equivalent existing theme API; derive remaining application-specific tokens from central definitions.
- Wire the theme to screen components via `MaterialTheme.colorScheme` and/or a single app theme token provider; avoid inline `Color(0xFF...)` in every screen.
- For full fidelity to these exact colors, explicitly choose the approved AYOO V2 palette over uncontrolled dynamic Material You color substitutions. Treat `brandLogoPink` separately from semantic `primary`.

**For XML/View projects**

- Prefer `res/values/colors.xml`, `res/values-night/colors.xml`, existing `styles.xml`/`themes.xml`, `?attr/...` references, and existing Material theme setup.
- Use semantic colors and theme attributes rather than adding hardcoded values to each layout or drawable. Preserve existing UI component behavior.

**For either UI stack**

- Theme setting choices: `Light`, `Dark`, `System Default`.
- On first launch without saved setting, apply project default from Section 1.
- Once user chooses a setting, **store it locally**; use the existing preference mechanism, e.g. DataStore or SharedPreferences. Persist across restarts and navigation.
- `System Default` must observe OS setting; a manually selected Light or Dark remains manual until changed.
- Apply the chosen theme early enough to avoid wrong-theme flashes on launch; use available existing architecture and splash setup.
- Avoid new dependencies, HTTP calls, web APIs, MySQL, Firebase Remote Config or server-side theme queries just to determine colors.
- Theme **only app-owned surfaces** around map views, external payment widgets, face cameras and third-party SDK UIs unless supported and explicitly required.

## 10. Contrast, QA and acceptance criteria

- Body text >= **4.5:1** contrast, large text >= **3:1**; component outlines/icons follow applicable accessibility contrast requirements.
- The base success `#25866B`, warning `#C48A22` and error `#C84D61` are **not all safe with small white text**; use Section 5 variants for badges/filled status buttons. Logo-only white graphics on `#EF06F1` are decorative brand marks, not an alternative to readable UI text.
- Standard content must be usable without identifying colors alone; label statuses explicitly.
- Test each affected screen in **Light**, **Dark**, and **System** (if implemented); revisit dialogs, error states, loading, empty states, input focus, bottom navigation, status/navigation bars, keyboard interactions and accessibility font scaling.
- Confirm theme mode survives app restart and System mode tracks system changes.
- Run relevant Android build/tests where practical and truthfully report what was not tested.

## 10A. V1 → V2 migration discipline

- The old purple-first tokens (`#7028B8` Light CTA and `#8850C9` Dark CTA) are **retired from their old UI-primary roles**. When asked to apply V2, map existing UI references to semantic tokens instead of simply replacing every literal in any image, asset, map, or content.
- Check all existing theme files first: Compose `ColorScheme`, XML `values/values-night`, drawables, status/navigation bars, splash theme, and saved settings. Avoid multiplying hardcoded colors.
- This is a **documentation design standard** until the user explicitly requests app code changes. Merely extracting/reading this document should not start a screen redesign.
- Do not force-replace existing launcher images as collateral work. Use approved files only when the user separately authorizes changing branding assets.

## 11. Boundaries and rollout sequence

1. **Setup-only request:** add/merge `AGENTS.md` and this file; inspect actual theme code; do **not** redesign screens automatically.
2. **Theme foundation request:** set up shared semantic theme resources and mode selection, preserving current screen layouts and working logic.
3. **Apply theme to a screen:** change only that screen and its needed shared resources.
4. **Apply theme across the app:** update all app-owned screens/components, preserve layout behavior and functionality, then verify all modes.

**Do not touch unrelated AYOO workflows:** booking, Smart Dispatch, back-to-back, wallets, COD allocation, settlements/payouts, face recognition/attendance, GPS, API contracts, authentication, notification logic, database schema/migrations, signing and app IDs. Never reapply previously completed phase patches just for UI work.

## 12. Reusable prompt templates

**Read-only registration (no code changes)**

> Codex, read `AGENTS.md` and `AYOO_DESIGN_SYSTEM.md` from this Android project's root. Identify whether this is AYOO Customer, Vendor or Rider using the real project metadata. Confirm its approved logo filename, first-launch theme default, official logo pink and exact Light/Dark primary button/text colors. Do not change code yet.

**Apply to current Android app**

> Codex, read `AGENTS.md` and `AYOO_DESIGN_SYSTEM.md`, identify the current AYOO app from Gradle, then implement approved V2 Modern Minimalist Light/Dark semantic theme tokens in the existing native UI components. Use app-specific first-launch defaults and preserve local Light/Dark/System preferences; honor all business-logic boundaries. Do not change logos or launcher assets unless I separately authorize that change. Report changed files and build/test results.

**Single-screen patch**

> Codex, restyle only the [SCREEN NAME] native Android UI according to the exact AYOO V2 semantic tokens and component mappings in `AYOO_DESIGN_SYSTEM.md`. Keep existing behavior, navigation, form interaction and API calls unchanged.

---

**This document is identical for Customer, Vendor and Rider. Each app still needs its own local Android theme resource files and correct approved app logo, but all must use this same V2 brand palette and semantic mappings.**
