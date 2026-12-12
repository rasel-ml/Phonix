# Review fixes

## Calls
- One `Call` wrapper per telecom call (`Call.of`): stable ids, consistent equals/hashCode, no leaked callbacks. Conference calls (hold, merge, swap, hang up) now act on the right call.
- Call direction on Android 8/9 works (outgoing calls open the call screen).
- Call list keeps insertion order; main call falls back to the first call.
- Notification: no stale update after the call ends, silent low-importance ongoing channel (new id `cnc_ongoing_call`), the main-thread exception handler is no longer replaced, and a full-screen intent is added in "full screen" mode when the phone is locked or asleep.
- Call screen: timer is a lifecycle-bound coroutine (no leaked thread per call), listeners are unregistered, state re-attaches on `onStart`, proximity lock is renewed/released properly, no `!!` crashes on mute/speaker, caller photo no longer sticks between calls. RxJava removed.

## Data and input
- Call-log search uses query arguments (no SQL injection, `%`/`_` are literal).
- `tel:+880...` keeps its `+`.
- Placing a call without CALL_PHONE no longer crashes.
- Permission requests use distinct codes; a dismissed dialog is no longer treated as granted.
- Dialer: `singleTask` + `onNewIntent`, `CALL_BUTTON` handled, default-dialer prompt once per app start.
- Block/unblock finishes before the menu closes; contacts without numbers aren't shown as blocked; delete-call-log asks the right question; caption no longer ends in a stray bullet.

## Cleanup
- Chooloo leftovers renamed (`PhonixTheme`, `preferences_base`, `menu_base`, `Phonix.*` styles); `ChoolooApp` merged into `PhonixApp`.
- Removed dead code (`askForSim`, `askForColor`, `CallsInteractorImpl.instance`, unused injections), 23 unused strings and stale translation keys, unused storio/RxJava dependencies.

## Build and CI
- Optional release signing from environment, tests in both workflows, GitHub release on `v*` tags, ProGuard rules, `.gitignore`, unit tests for number parsing and the selection builder.

## Not changed (needs a build/device)
- AGP/Kotlin/targetSdk upgrades, translating the ~200 missing strings per language, localizing `TimeUtils` text, `app_source_url` still points to the original Koler repo.

## UI pass
- Call screen: callers without a photo (unknown number, company, conference) used to get no avatar at all; they now get a round avatar with an icon, in the theme's container colours.
- Call notification (pop-up and ongoing) now shows the contact's photo, or a round avatar with initials / an icon when there is none.
- Placeholder avatars in recents, the call list, recent details and contact details are drawn with explicit theme colours from the screen's own theme, so they are readable in light, dark and the in-app theme choice.
- Answer / hang-up icons have enough contrast in dark mode (white on the green and red buttons).
- `ColorsInteractor.getAttrColor` now follows the in-app light/dark choice (it used the system mode).


## Round 4: dialer, recents, call screen
- Notification caller photo is now circular (`Bitmap.toCircle`).
- Dialer: typing, pasting and long-press `+` all happen at the cursor; backspace deletes the digit
  right before the cursor (nothing at position 0) and never moves the cursor to the end.
- Recents/Contacts: the list is now capped to the screen (`items.xml`: `wrap_content` +
  `constrainedHeight` + bottom constraint; `0dp` broke every list hosted in a wrap_content parent:
  dialer suggestions, group history, contact phones), so the fast scroller stays inside it; the list gets bottom padding
  (`list_bottom_clearance`) so the last row can scroll clear of the dialpad button.
- Call screen shows the SIM ("SIM 2 • name") under the caller, refreshed on every call update so
  outgoing calls pick it up once the account is chosen/dialed (`CallSimResolver.label`).
- Incoming popup: reviewed, left unchanged (see reply).
- Fix: group recents details and dialer suggestions were empty after the list height change;
  the extra bottom padding now applies only to the main Recents/Contacts tabs.
- Call screen SIM line is now the call-log SIM icon (slot number inside) + SIM name, in the SIM colour from Android settings.

## Round 5: contact popup redesign
- `brief_contact.xml` rebuilt: centred photo inside a ring (small gap), name below, a star badge on
  the ring for favourites. Phone numbers are one row each (number + label, SMS and call buttons);
  the WhatsApp row is gone.
- Fixed bottom action bar (favourite toggle, edit, delete, call history) outside the scroll view,
  fading/sliding in with the popup. It reuses `BriefContactMenuViewState` (favourite, delete + confirm,
  history), `BriefContactViewState.onEditClick`, and `PhonesViewState` (call, copy) as before.
- The popup opens at "photo + name + up to 5 numbers" (`MaxHeightNestedScrollView`); further numbers,
  emails, organisation, addresses, websites, nickname, dates and notes (`ContactDetailsReader`)
  are below, reached by scrolling.
- `BriefContactMenuFragment` (the "more" sheet) removed; its observers moved into the popup.
  `AccountsFragment` / `AccountsViewState` are no longer shown anywhere and can be deleted.
