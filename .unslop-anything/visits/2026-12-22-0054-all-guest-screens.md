# Dr. Unslopovich's diagnosis

Verdict: Not ready: an ingredient disappears without recovery, and the nutrition explanation disappears when the text gets larger.

Stack: Kotlin / Jetpack Compose / Material 3, Android; one MainActivity hosts the Compose screens.
Reviewed: Native app profile, expanded at the user's request to every guest-reachable screen and source inspection of gated screens. Entered through “Khám phá trước”. Tasks: find a meal; manage ingredients/preferences; save and read recipes offline. Current checkout built and installed as a separate debug application, com.example.comnhalacanh.review, on Medium_Phone (1080×2400, density 420). Existing signed installation/data preserved.
Score: 13/24 — Admitted; Critical findings override release readiness. Task path 2 · Truth 2 · Native fit 3 · States and input 2 · Access 1 · Specificity 3.
Performance: Not profiled. Emulator/debug observations are not evidence of production speed.

## Critical

1. **Fridge deletion has no recovery.** `app/src/main/java/com/example/comnhalacanh/ui/fridge/FridgeScreen.kt:279` immediately calls `onItemsChange(items - pantry)` from the X control. `ui/home/MainScreen.kt:380` wires this directly to the repository; there is no fridge undo host/confirmation. Confirmed by adding Trứng gà, then tapping X: the row disappeared straight into the empty state. Quantity and unit information can be lost through a mistap. Add Undo after deletion; preserve the existing delete control. Evidence: `screenshots/all-screens/fridge-item-unknown.png` and `fridge-after-delete.png`.

2. **Nutrition help is clipped and cannot scroll at font scale 2.0.** `ui/recipe/RecipeDetailScreen.kt:453` renders the full help body in a plain Text inside AlertDialog, without a scroll modifier. At enlarged text, only the introduction and first disclaimer fit; sources and remaining qualifications are invisible. An attempted upward swipe did not reveal the rest. Make the text area scrollable while keeping the dismissal action reachable. Evidence: `nutrition-info-large.png` and `nutrition-info-large-scrolled.png`. The text is clipped, not merely below a normal scrolling page.

## Noticeable

3. **Cached data is labeled as a disconnected device.** `data/repository/RecipeRepository.kt:127` returns isFromCache=true whenever all requested saved recipes exist as downloads, regardless of connectivity. `ui/notebook/NotebookScreen.kt:139` then shows CacheNoticeBanner, whose string at `app/src/main/res/values/strings.xml:87` includes “(ngoại tuyến)”. Observed in Notebook while online, before connectivity was disabled. Separate data provenance from connection state: say the recipes are stored on the device, and only call the device offline when that is known. Evidence: `notebook-saved.png`.

4. **Partial nutrition reads like a usable dish total despite missing the main ingredient.** `ui/recipe/RecipeDetailScreen.kt:366` chooses metrics without considering coverage, and 408–424 presents them as the normal energy/macronutrient rows. Trứng hấp showed 0.3 kcal and 0 g protein while the disclosure said only 1/8 ingredients were counted and 1/1 main ingredients were missing. The partial warning is present, so this is not invented data; the hierarchy still gives the subtotal too much authority. Make insufficient main-ingredient coverage the dominant state and clearly qualify any subtotal. Changing the nutrition status policy needs product/data agreement. Evidence: `recipe-steps-light.png`, `nutrition-large-heading.png`.

5. **Processing diagnostics leak into cooking copy.** `ui/recipe/RecipeDetailScreen.kt:427` joins uncalculatedItems directly into visible copy; 441 appends assumptions verbatim. Observed `shared_group_amount`, “trạng thái raw”, “rủi ro dòng”, and “chế độ thử nghiệm nội bộ”. Translate structured reasons into short user explanations at their source; keep detailed provenance available separately. The Android mapper currently passes these strings through (`data/mapper/KitchenMappers.kt:121`). Do not merely replace them with hard-coded component text. Evidence: `nutrition-large-visible.xml`, `nutrition-info.png`.

6. **Setup and decorative chrome take priority over recipes.** Home puts the fridge hero and taste setup before suggestions (`ui/home/MainScreen.kt:526`, 534, 559); Discover adds an eyebrow, headline and intro before search and multi-row chips (`ui/discover/DiscoverScreen.kt:99`). Screenshots confirm that at normal text only a small number of recipes fit; at enlarged text most of the first viewport is setup/chrome. Reduce repeated explanatory copy and make returning-user recipe content easier to reach. Keep the product's terracotta, cream and Vietnamese typefaces. Evidence: `home-light.png`, `discover-light.png`, `discover-large.png`.

7. **Missing food imagery becomes repeated large bowl tiles.** `ui/components/RecipePresentation.kt:26` has specific artwork for only a small set of IDs; other missing images fall back to the same bowl. `ui/recipe/RecipeDetailScreen.kt:481` gives the detail artwork a fixed 195 dp region. Observed identical bowls across unrelated Discover recipes and a large bowl hero in Trứng hấp. Use a compact, honest fallback with better category differentiation, or supply real licensed dish imagery. Do not fabricate dish-specific photography. Evidence: `discover-light.png`, `recipe-top-light.png`.

8. **The bottom bar becomes hard to scan at 320 dp with large text.** `ui/home/MainBottomBar.kt:47` reserves 64 dp for the assistant and 67 gives the other four destinations weighted columns. At 320 dp/font scale 2.0, labels split inside words (Trang and Khám), and the bar consumes a large part of the screen. Reflow the existing destinations and center action without clipping or splitting words. Do not move/remove destinations without agreement. Evidence: `discover-small-large.png`.

9. **Guest cold launch repeats the account screen.** `ui/AppRoot.kt:68` initializes showAuth=true; the guest landing choice is not a durable preference. Confirmed after force-stop/relaunch: “Khám phá trước” must be selected again. Its position after all account controls remains a discovery cost (`ui/auth/AuthScreen.kt:238`). Propose remembering guest entry, subject to agreement because it changes initial navigation. Evidence: `auth-cold-guest-confirmed.png`.

10. **Home has no updating indicator for retained suggestions.** `ui/home/HomeViewModel.kt:73` retains old lists while setting isLoading; `ui/home/MainScreen.kt:572` shows loading only when both lists are empty. This remains a source-confirmed lead from the first review; a slow-request reproduction was not performed. Mark retained content as updating until it matches current pantry/preferences.

## Screen coverage

| Screen or state | Checked | Result / limit |
|---|---|---|
| Sign-in / guest entry | Runtime, source, cold launch | Guest entry works; repeated sign-in landing confirmed. |
| Registration | Runtime/source | Fields and return-to-login inspected; no registration submitted. |
| Password recovery request | Runtime/source | Opens and returns; plain form differs from branded sign-in. No email sent. |
| Reset-password token flow | Source only | Requires a real recovery token; no token fabricated. |
| Home | Normal and enlarged text | Setup dominates first viewport; loading state observed. |
| Discover / search | Normal, enlarged and exploratory 320 dp | Live list, 14,984 server-reported count, zero-results search inspected. No assertion that count independently matches the database. |
| Filter sheet | Normal and enlarged text; applied a filter | 15-minute draft count became 916, then applied list showed 916. Sheet has a scrollable form. |
| Recipe details | Runtime/source | Ingredients, instructions, section jumps, save state and nutrition viewed. Opened Trứng hấp and Mực xào tỏi. |
| Nutrition help | Normal and enlarged text | Large-text clipping confirmed. |
| Notebook | Saved and empty runtime states, enlarged text | Download readiness displayed; offline-label defect confirmed. Full removal/Undo round trip not completed. |
| Offline recipe | Wi-Fi and mobile data disabled | Downloaded recipe opened; serving selector changed from 2 to 3 with updated quantity heading. Arithmetic was not independently validated. |
| Fridge | Empty, populated, deletion, enlarged text | Unknown quantity accepted; edit dialog inspected; delete lacks recovery. |
| Ingredient dialog | Add/edit, quantity entry, enlarged text | Quantity/unit controls and optional-quantity hint inspected. IME occlusion not fully verified. |
| Suggestions | Runtime/source | Empty-result state and route back to fridge inspected. Populated matching groups checked in source only. |
| Taste editor | Normal/enlarged text and discard dialog | Selection works and Back prompts before discarding; confirmed discard returns to Profile. |
| Profile / About / privacy | Runtime/source, enlarged text | Guest account note and local/server disclosure inspected. |
| Update check | Runtime/source | Check completed and displayed latest-version status for the review build. No download/install performed; available-release dialog source-reviewed. Review version code/name make this unsuitable as a production update test. |
| AI entry gate | Runtime | Guest prompt opens, “Để sau” returns to the app. |
| AI chat / recipe-context chat | Source only | Requires sign-in; not bypassed. Composer, retry, context removal and reset confirmation inspected in source. |

## Ask first

- `ui/home/MainBottomBar.kt:47`: AI gets the strongest center treatment but guests encounter sign-in. Confirm its intended importance before changing its position/emphasis.
- `ui/theme/Theme.kt:38`: explicit light-only palette; system night mode was enabled and the app stayed light. Confirm light-only intent before introducing dark/dynamic color. This is not recorded as a user-approved waiver.
- Agree before changing guest landing, navigation priority or nutrition coverage policy. This visit is review-only; no treatment approval is requested to finish it.

## Worth keeping

- Distinct terracotta/cream/olive identity and Vietnamese fonts; the food/kitchen voice is recognizable. The issues do not call for a new visual identity.
- Labeled save/password actions and saved-state descriptions; proper selectable/toggleable roles in the taste editor.
- Filter counts update with the draft; search has a real empty state and clear-query control.
- Taste changes have discard protection. Guest downloads can be opened offline; errors/loading/cache are modeled separately in source.
- LazyColumn and stable keys on primary lists. No performance-health claim follows from this.

## Detector

Ran `node .../scripts/detect.js app/src/main/java app/src/main/res --platform mobile --json`: 128 files scanned, unreadable=[], skipped=[], exit 2. Two hits: Discover filter Column at line 288 is a false positive (fixed small form, not an unbounded list); strings.xml line 48 em dash is minor copy advice, not a priority. No app source changed.

## Three-user read

- First-time: guest access is available but account entry precedes the cooking value; repeated setup copy delays seeing recipes.
- Returning / one thumb: tabs, section jumps and list-state retention help; no-undo fridge deletion is easy to trigger near Edit; the central AI action has disproportionate emphasis for guests.
- Large text / assistive use: most main content reflows and scrolls, but nutrition help is cut off and small-phone tab words split. Labels in source/UI hierarchy are encouraging; they are not a substitute for TalkBack testing.

## Not checked / evidence limits

- Performance not profiled. No real-device jank, predictive-back animation, refresh-rate or latency measurements.
- TalkBack spoken order/actions, Switch Access, hardware-keyboard focus, exact target/contrast measurements and full IME occlusion checks not completed.
- Tablet/foldable/landscape layouts not exercised. 320 dp testing was exploratory, not a complete small-device pass across every screen. Normal and 2.0 font screenshots cover the main guest screens; no blanket accessibility pass is claimed.
- System dark was sampled on Profile; source always supplies the same light scheme. There is no independent dark design to review.
- Account-only chat/sync/profile states, real reset tokens and APK installation remain untested at runtime. Guest mode was used throughout; no account created or message sent.
- UI automation occasionally returned a previous frame during Activity recreation; suspect transition captures were excluded from findings. Screenshot names are collection labels, not proof of a passed check. Apparent save-persistence inconsistencies were investigated but not isolated sufficiently to report as a confirmed defect.
- No project chart exists. The earlier 16/24 visit was a narrower, largely code-only estimate; 13/24 here reflects newly observed defects over an expanded scope, not regression caused by changes.

## Validation and artifacts

- Current source build succeeded using a temporary Gradle init script under ignored build/ to set only an isolated application ID. No tracked app code, resources, navigation or business logic changed.
- Screenshots/XML: `screenshots/all-screens/` beside this report. Key evidence files are named in each finding.
- Font scale restored to 1.0; display-size override reset; night mode restored to no; rotation restored; Wi-Fi/mobile data re-enabled after offline checks.
- All abbreviated Kotlin paths are relative to `app/src/main/java/com/example/comnhalacanh/`.


## Treatment follow-up (2026-12-22)

Applied the agreed visual treatment while preserving brand colors, typefaces, navigation targets, and app/data logic:

- Home: reduced the greeting/profile chrome and spacing; removed the repeated subtitle under recipe suggestions; replaced the large empty-taste card with the existing compact taste action.
- Discover: removed the decorative eyebrow and redundant introductory sentence; reduced the page title to the existing headline scale.
- Bottom bar: reduced the assistant button size/elevation and prevented destination labels splitting across lines. At very large fonts, labels may ellipsize; the UI automation restart issue prevented confirming the final screenshot at 2.0 scale.
- Recipe artwork: replaced the generic bowl fallback with existing dish illustrations chosen from stable recipe-ID text hints; no dependency, external image or invented photo added.
- Nutrition help: made the existing text area vertically scrollable with a height limit so the dialog action stays available.
- Cache notice: changed the existing localized phrase to “Đang hiển thị dữ liệu đã lưu trên thiết bị.”
- Fridge delete: added an Undo snackbar that restores the prior item list.

Validation: isolated debug build succeeded with the review-only application ID. The UI wiring check reports the fridge `onClick onItemsChange` handler as missing because deletion now goes through an Undo wrapper; the callback and delete action are still present and now provide restoration. Detector scanned 9 changed files with no unreadable/skipped files. Its Discover filter `unvirtualized-list` hit remains a false positive (fixed filter form); the strings em dash remains low-priority unchanged copy.

Guest-mode verification after installation was blocked: the emulator's UI hierarchy bridge returned null and subsequent helper reads were stale. The earlier runtime traversal remains the before evidence, not an after pass. The following still require direct post-change verification: every guest screen, Undo tap restoration, nutrition dialog scroll at font scale 2.0, small-screen tab labels, exact contrast/TalkBack, and screenshot appearance. No performance profile was run.

Self-check: logo-covered screens remain recognizably a Vietnamese cooking app via its copy and retained fonts/colors. Recipe content appears earlier in the source layout. Container count decreased on Home. No new palette colors or metrics. Existing tabs, actions and routes remain. Fresh-context screenshot review was not possible because the emulator UI bridge failed.
