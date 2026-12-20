# On me

Things you said yes to ("Vishal asked me to fill the form and send it on the portal by tomorrow"), and things others said they'd do for you ("Ravi said he'll send the photos"). Personal (beta) build only: `Feature.ON_ME` is in `Experiments.PERSONAL_ONLY` and starts off. Turn it on in Settings → Features → Beta.

## What's built (first round)
- **Typing or sharing in.** Type a line at the top of the page, or share a message from WhatsApp or any app (Share → "On me"). `OnMe.read` picks out who asked, what, when ("tmrw", "by friday 5pm", "25 dec", "in 3 days", "tonight") and a link. Names already in Trips or Settle up are recognised even in lowercase ("vishal form portal tmrw").
- **Reminders in sequence** (`OnMe.nextNudge`): the night before at 9 pm, the morning of at 9, an hour before a set time (or 6 pm when there's none), then the 1st and 3rd mornings once it's late. With no day set, one nudge the next morning. Buttons on a reminder: Done, Open link (or Tonight), Tomorrow.
- **Closing the loop.** Done offers "Tell Vishal", which opens the share sheet with "Done ✅ …" ready, and "Wait for a reply", which keeps it under *Waiting on them* and asks "Heard back from Vishal?" in 3 days. Something on them gets "Did Ravi send the photos?" on its day.
- **Home.** A small "2 things on you today" chip when something is due or late.

## Code map
- `shared/.../domain/OnMe.kt`: model, line reader, reminder times, calendar maths (tests in `OnMeTest`).
- `app/.../ui/onme/OnMeScreen.kt`: `OnMeStore` (saved in `files/on_me.json`, like tickets), the page and the editor.
- `app/.../notifications/OnMeReminders.kt`: one alarm per promise; channel "On me"; actions `onme-done` and `onme-later` in `NoticeActions`.
- The share entry is the `.AddToOnMe` activity alias, switched with the feature in `ShareTargets.publish`.

## Backlog (anyone can pick)
- Include `on_me.json` in backups (tickets have the same gap).
- A pinned "On you today" notification that stays until done.
- Proof: attach the "Submitted" screenshot to a done promise.
- Size each one (2 min / 15 min / big) and offer "three 2-minute things" when you open the app.
- Show "On you: 1 · on them: 0" on a friend's Settle up page.
- A fee in the promise ("₹500 fee") → "Log ₹500" when done, opening the entry sheet.
- Tie a promise to a trip.
