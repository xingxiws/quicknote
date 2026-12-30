# Quick Note User Guide

Quick Note keeps all its data on this device. Daily timeline entries and notes are stored in the app's private directory; the app accesses the network only when you tap “Check for updates” in About. There are no accounts, cloud sync, ads, or analytics.

## How to use

The app opens on today's page. Write a line in the input field at the bottom and tap ↑ to save.

Voice input is available only in the Chinese interface. There, tap the large microphone at the bottom to start speaking, then tap it again to stop. The recognized text goes into the input field, and you tap ↑ to save after checking it. The microphone is the same size as the send button: the microphone is a filled gradient circle with a larger icon, while send has a light background in the same color family with a dark arrow.

Swipe left in the date header area or on empty page space to view the previous day, and swipe right to go to the next day. Tap the date to pick a date directly, or tap ‹ › to move between days. Swiping left or right on the page only changes the date and never deletes entries.

Tap the circle in front of an entry to mark it done; tap again to clear it. Pending entries from earlier days are carried to "Pending from before" above today. By default only the most recent one is shown; tap "Show all N notes" to see them all, and "Collapse" to fold them back.

Tapping an entry opens the centered "Edit" panel, where you can change the text or delete it; saving detects the time again from the new text. The ⋯ panel to the right of an entry also has "Edit", "Move to notes", and "Delete". "Move to notes" cancels any reminder and removes the entry from the day page, and deletion asks for confirmation again.

"Weekly summary" in the top-right corner shows records from Monday to Sunday of the current week; "Monthly summary" in the top-right ⋯ menu shows records from the 1st of the month. The banner at the top of the page still opens the day's summary. The summary page contains the completion progress, an overview, the pending list, and the recorded entries.

In the top-right ⋯ menu you can change the appearance (Paper, Minimal, Night Ink, Bamboo Green, Indigo Night), adjust the font size (Small, Standard, Large, Extra large), set the daily reminder time, and open "Help" and "About". On the About page, a 64dp round cat avatar is centered to the right of the version number and author lines. Font size affects only your own date entries, note body text, and records on the summary page; the top bar, menus, buttons, titles, and explanatory text do not change with it. Body text uses the LXGW WenKai font (SIL OFL 1.1); links in date entries, note cards, and summary records can be tapped to open in an external browser.

## Language and English interface

"Language" in the top-right ⋯ menu switches between the Chinese and English interfaces, and the choice is saved on this device. On first launch the app follows the phone's system language by default. Switching the language does not translate the date entries, notes, and images you have already written.

In the English interface the app name is Quick Note. The English interface hides the voice input button; the lunar calendar shows only a simple date, without the sexagenary cycle and zodiac, holidays, or auspicious/avoid activities; reminders currently accept a numeric date and time (for example `2026-12-24 08:00`), while English natural-language reminders are not yet supported. The launcher icon name follows the phone's system language and does not change with the in-app switch. Switching back to Chinese restores voice input and the full almanac.

## Almanac and holidays

In the Chinese interface, below the date, the app shows the day's lunar date and sexagenary cycle/zodiac, along with "Auspicious" and "Avoid" almanac entries. On a holiday, the holiday name is shown above them first.

The Chinese interface shows the full lunar calendar, sexagenary cycle and zodiac, holidays, and auspicious/avoid entries; the English interface shows only the simple lunar date.

In the Chinese interface, all auspicious/avoid entries are kept. Short lists show 2–3 lines; when they exceed 3 lines they start collapsed with “Show all”, and can be expanded and collapsed again.

Chinese holidays include the Lunar New Year, Lantern Festival, Qingming, Dragon Boat Festival, Qixi, Mid-Autumn Festival, Double Ninth Festival, Laba Festival, Xiaonian, New Year's Eve, and other traditional holidays, plus the 24 solar terms and days such as New Year's Day, Arbor Day, Labor Day, Teachers' Day, and National Day. Well-known international holidays include Valentine's Day, April Fools' Day, Mother's Day, Father's Day, Halloween, Thanksgiving, Christmas Eve, Christmas, and Easter.

The almanac, lunar calendar, and all holidays are calculated offline by local algorithms built into the app package; no network is used for the calculation.

## Exiting

Pressing the system Back button on the day page, or swiping back from the screen edge, opens an exit confirmation panel: choose "Exit" to close Quick Note or "Keep writing" to return to the page. The top bar no longer has an exit button, so it is not crowded together with the summary and menu.

Entries and notes are saved automatically on this device and are still there next time. If there is unsent text in the input field, the confirmation panel warns that it will be lost. When the notes drawer or another panel is open, the Back button closes that first; pressing it again opens the exit confirmation.

## Checking for updates

Tap ⋯ in the top-right corner, then “About”, and tap “Check for updates”. The app reads the version information from the public GitHub repository `xingxiws/quicknote`. If a newer version exists, it shows the release notes, and after confirmation downloads the APK and verifies its SHA-256. After downloading, tap “Install” and confirm with the system; the downloaded APK is automatically deleted after a successful install. If there is no newer version, it says that the app is already up to date.

The app accesses the network only to check for and download updates; entries, notes, voice recognition, and almanac calculations do not upload data.

## Time labels and reminders

The English interface currently recognizes numeric dates and times, for example `2026-12-24 08:00` or `2026-12-24 9:30`. Saving such an entry marks a reminder time under it. Tap that label to cancel the reminder; marking the entry done or deleting it also cancels the reminder. English natural-language phrases such as "tomorrow at eight" are not yet supported.

The Chinese interface also recognizes common Chinese date and time phrases, including "明天八点", "九点提醒我", "本周五早九点", "12月20日 15:30", and "下周三下午3点". The app treats a Chinese phrase like "明天八点" written between midnight and 4 am as today, because midnight has already passed; only if that time today has already passed is it treated as literally tomorrow. Only one-time times are recognized, and Chinese phrases that are not times are skipped. If "本周五" has already passed on the day the entry is written, the next Friday is used.

Reminders are scheduled at the system alarm level, and an alarm icon appears in the status bar. At the set time the system wakes the app; this does not depend on the app staying in the background, so reminders still fire if the process is cleared, and they are rescheduled automatically after a reboot. The first time you set a reminder, if the system has not yet allowed Quick Note to use "Alarms & reminders", the app prompts you to enable it. Without that permission, the system may delay reminders and they may not be on time. Reminders do not appear in the Clock app's alarm list, because the Clock app can only set a time of day or day of week, not a specific date.

Every evening a reminder fires once at 22:30 by default; you can change it to 23:00 or turn it off in "Reminder time" in the top-right ⋯ menu. If you have already opened today's summary during the day, the evening reminder is skipped.

If you tap "Force stop" for Quick Note in the system settings, in-app reminders stop working; setting battery to "Unrestricted" is more reliable.

## How to keep reminders from failing

If a reminder does not fire on time, check these items first:

1. System notification permission: Settings → Apps → Quick Note → Notifications, turn on "Allow notifications" and turn on "Sound and vibration" and "Pop on screen". If you want a ringtone when a reminder fires, do not mute the phone or enable Do Not Disturb.
2. Exact alarm permission: Settings → Apps → Quick Note → Special app access → Alarms & reminders, turn on "Allow". The app also prompts you to enable it the first time you set a reminder. Without this permission, the system may delay reminders.
3. Background activity: Settings → Apps → Quick Note → Battery → Background activity, choose "Optimized" (you do not need "Unrestricted"); do not choose "Restricted" or "Deep sleep".
4. Do not tap "Force stop" for Quick Note in the system settings. Force stopping cancels reminders that are already set; reminders are scheduled again only after you reopen the app.
5. After restarting the phone or changing the system time or time zone, the app reschedules reminders automatically; there is no need to set them again.

With the settings above, reminders fire on time even after you swipe the app out of the background.

## Notes drawer

Tap ☰ in the top-left corner to open the notes drawer. Each note shows a title, body preview, and modification time; notes are stored separately from the date page's timeline entries and do not set reminders automatically. New notes appear at the top. Press and drag a card up or down to reorder; the order is saved when you let go. Clear the search before dragging to reorder. A search field at the top of the drawer searches note titles and body text; a note without a title can still be found by its body, and "Clear" restores all notes.

Tapping a note's title, preview, or date opens a read-only view; tap "Edit" in the top-right corner to enter edit mode. In read-only mode the delete, take photo, insert image, and voice buttons are hidden. The edit page saves automatically, and tapping "Done" or going back also saves. In the Chinese interface, the bottom of the edit page has a round "Voice input" button; tap it to start speaking, and the button becomes a square showing "Listening, tap the square to stop". Recognized text is inserted at the current cursor position, and you tap the square again to stop when you finish. Voice recognition runs offline on this device and does not need a network. While editing a note, URLs in the body are shown in blue and underlined; tapping a URL opens it in an external browser, and multiple URLs in one note can each be tapped. Other text in the edit box can be edited as usual, and URLs in the read-only preview and note cards are also tappable. Long-press anywhere on a card (including the title, preview, date, and link text) and drag up or down to reorder. Swipe a card left to reveal the red "Delete" button; tap it and confirm to delete. Swipe right to close it.

While editing a note, tap "Take photo" at the top to take a photo directly, or "Insert image" to pick an image with the system image picker. Images are inserted at the current cursor position, and a note can have multiple images, with text written before and after them. Tap an image to view it full screen; in full screen, pinch to zoom and drag to pan, and tap once to go back. Zooming happens only in full screen; images in the body keep a fixed width. While editing, tap "Edit" on an image to rotate it, or drag out the area to keep for cropping; press and hold "Drag" then drag up or down to reorder images and text, and tap "Remove image" to delete one. A note with only images and no text can still be saved. Notes with images show "Image N" next to the time.

Tap "+" in the top-right corner of the drawer to create a note, and "Paste" to save the current clipboard text directly as a note. "Delete" appears in the top-right corner only after an existing note enters edit mode.

## Exporting and importing note backups

Export: tap "Export" in the top-right corner of the notes drawer. The app first shows the number of notes and warns that the backup file is plain text. After you confirm, the system file picker opens so you can choose where to save it; the app creates a ZIP backup containing the text, images, creation times, and modification times of all notes.

Import: tap "Import" in the top-right corner of the notes drawer and choose a previously exported ZIP backup; older JSON text backups can also be imported. The app first parses the file and shows how many notes are in the backup and how many you currently have, and imports only after you confirm again. Import merges: notes not yet in the app are added and existing notes are not deleted; notes with the same text, creation time, and modification time are skipped, so repeated imports do not keep adding duplicates.

A backup contains only the contents of the notes drawer (text and images), not the timeline entries on the date page. Before switching phones or reinstalling, copy the backup file to a computer, another phone, or another safe location; if it stays only on the phone, it is lost along with the phone. After reinstalling the app, open it first, then tap "Import" and choose that backup file.

Backup files are plain text, so keep them safe. If a file is corrupted or has the wrong format, import reports failure and does not change existing notes.

## Data and privacy

Entries and notes are stored only in this phone's app-private directory. The app accesses the network only to check for updates on the public GitHub repository; there are no accounts, cloud sync, ads, or analytics, and entries, notes, and voice are never uploaded.

In the Chinese interface, voice input uses the fully local voice pack bundled in the app package and does not invoke the keyboard's voice input. The new version uses a small streaming Chinese model; whether its accuracy is sufficient depends on your own speaking tests. The app does not keep original recordings, only the recognized text.

Links in date entries, notes, and the summary page open in an external browser.

## Fully offline voice pack

Quick Note includes a complete offline voice pack. The model is `sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01`, a small streaming Chinese model with model files of about 26 MB, plus the sherpa-onnx runtime. Speech recognition runs entirely on this device and does not depend on the network, and recordings or recognition results are never uploaded; the app uses the network only for update checks.

In the Chinese interface, the first time you tap the large microphone at the bottom or the round "Voice input" button on the note edit page, the app unpacks the model into its internal directory, which takes a moment; after that it works even offline. The app package is over 60 MB, mostly the local voice model, runtime, and bundled LXGW WenKai font.

Voice input supports Chinese only and is shown only in the Chinese interface; the English interface provides no voice input entry point.

## Notes

The overview on the summary page is compiled from counts, completion status, and time; it is not AI-generated.

The current version does not support setting a separate reminder for an individual entry.

Uninstalling the app or clearing its data deletes entries and notes on this device; any backup files you exported must be kept by you.

## Version history

Newest to oldest:

- 1.9.05: Fixed the crash after installing an in-app update; update cache cleanup is deferred until the app is stable or the user checks for updates
- 1.9.04: Test release for verifying the in-app update flow; no visible feature changes
- 1.9.03: Fixed the launch crash after installing 1.9.02; the pending version code is now stored locally and the cached APK is removed after a successful install
- 1.9.02: Improved cleanup of the downloaded update APK; once installed, the cached APK is removed when returning to the app or on the next launch
- 1.9.01: Added “Check for updates” to About; it checks the latest version in the public GitHub repository, shows update notes, downloads and verifies the APK, and allows installation after download with automatic deletion on success; network access is used only for update checks
- 1.6.02: Almanac auspicious/avoid entries are all kept; short lists show 2–3 lines, and longer lists can be expanded with “Show all” and collapsed again
- 1.6.01: Fixed the app remaining on an old date after crossing midnight in the background, which hid the “pending from before” section on Today; returning now follows Today automatically
- 1.2.02: Added in-app Chinese/English switching; the English interface shows Quick Note, hides voice input, and shows only a simple lunar date without the sexagenary cycle/zodiac, holidays, or auspicious/avoid entries; added an English user guide. English mode does not yet support voice, and English natural-language reminders are not yet supported, while numeric date/time reminders work
- 1.2.01: Moved the 64dp round cat avatar on the About page from the right of the title to the right of the version and author lines, vertically centered
- 1.1.01: Added a small round cat avatar to the right of the About page title
- 1.0.69: Opening an existing note now shows it read-only; tap "Edit" in the top-right corner to modify it, preventing accidental edits while copying; new notes still open directly in edit mode
- 1.0.68: URLs in note body text are shown in blue and underlined, and tapping a URL in the text opens it in an external browser; removed the "Open link" button from the top of the edit page, and multiple URLs can each be tapped
- 1.0.67: Fixed URLs next to Chinese text not being recognized and the "Open link" button not appearing on the note edit page; you can now tap "Open link" at the top of the edit page to open in an external browser
- 1.0.66: Moved the voice entry on the note edit page from small text in the top-right corner to the bottom, as a round "Voice input" button; while recording, the round button becomes a square and returns to a circle when stopped; still no network access
- 1.0.65: Replaced the offline speech engine from Vosk with a small Chinese Zipformer model on sherpa-onnx, shared by the main screen and note editor; the app package is still about 66 MB and still has no network access
- 1.0.64: Added offline voice input to the note edit page; while editing, tap "Voice" at the top, and spoken text is inserted at the current cursor, then tap "Stop" to finish; still no network access
- 1.0.63: Tapping a note now opens edit mode directly; swipe a card left to reveal the red delete button, while long-pressing still starts drag reordering
- 1.0.62: The note list supports press-and-drag reordering of cards, and the order is saved; long-press delete was replaced by drag reordering, with deletion still in the edit page
- 1.0.61: Added a search field to the notes drawer to search note text; the body can be found without a title
- 1.0.60: Renamed "Tonight's summary" on the home page to "Today's summary"
- 1.0.59: Renamed "Summary" in the top-right corner to "Weekly summary" (Monday to Sunday), and "Today's summary" in the menu to "Monthly summary" (from the 1st of the month); the summary page now supports weekly and monthly ranges
- 1.0.58: Unified statuses such as "not finished", "not done", and "not yet done" as "Pending"; the top now shows "logged N notes · pending M notes"
- 1.0.57: Pending items from earlier now show only one by default, with options to show all or collapse, leaving room for today's items
- 1.0.56: Replaced the long text on the About page that duplicated the user guide with the version history; kept the version, build time, current appearance, and feedback
- 1.0.55: Removed the duplicate "Entry reminder" notification category left over from older versions
- 1.0.54: Added "How to keep reminders from failing" to the user guide, explaining notifications, exact alarms, background activity, and force stop
- 1.0.53: Fixed reminders not firing; declared exact alarm permission according to system guidelines and added guidance to enable it; switching background activity to "Optimized" passed testing
- 1.0.52: Straightened the standard edition's notepad icon and brought its size closer to the SE edition
- 1.0.51: Changed the icons for the standard and SE editions to the same traditional icon as the password book, with matching scaling
- 1.0.49–1.0.50: Replaced the launcher icon with the note-and-pencil image provided by the user
- 1.0.48: Moved the note image edit button so it does not overlap the remove-image button in the top-right corner
- 1.0.47: Added rotate buttons to the image edit page
- 1.0.45–1.0.46: Full-screen pinch zoom for note images, crop and rotate, and drag reordering
- 1.0.41–1.0.44: Reorganized the user guide page; added camera capture to notes
- 1.0.40: Unified delete confirmation cards; cleaned up orphaned images; the About page now shows the build time
- 1.0.38–1.0.39: Insert images into notes; fixed the remove-image button for earlier images when there are multiple images
- 1.0.37: Added a prompt when the email address is copied
- 1.0.36: Feedback button color
- 1.0.35: Renamed "Content font size" to "Font size"
- 1.0.34: Content font size (adjustable font size)
- 1.0.33: Centered prompt dialogs; restyled three subpages to match the app
- 1.0.32: Bottom panels now use card animation only; unified the top three-dot menu
- 1.0.31: Bottom confirmation and three-dot menus now position themselves before appearing
- 1.0.30: Raised the "Edit" panel further
- 1.0.29: Fixed the "Edit" panel in the middle of the screen
- 1.0.28: Fixed screen flashing when opening "Edit"
- 1.0.27: Fixed the keyboard covering the edit panel; notes now open read-only first
- 1.0.26: Fixed parsing of "tomorrow" between midnight and 4 am
- 1.0.25: Added local almanac, lunar cycle, and holidays below the date
- 1.0.24: Exit is now triggered by the Back button or edge back gesture
- 1.0.23: Added an exit button to the top bar
- 1.0.22: Note import; in-app user guide
- 1.0.21: Note backup export
- 1.0.20: Transitional candidate build (no separate record kept)
- 1.0.19: Hide the keyboard before opening "Edit", and do not reopen it after cancel
- 1.0.18: Send button colors; long-press to delete a note card
- 1.0.17: Changed "Edit" to a rounded bottom panel; microphone and send are the same size
- 1.0.16: Removed swipe-to-delete on entries; swiping left and right changes the date again; changed the three-dot menu to a rounded panel
- 1.0.15: Horizontal swiping on an entry only reveals the delete button; page changes happen only on the date or empty space
- 1.0.14: Slight left/right swipe on an entry reveals the delete button and asks for confirmation
- 1.0.13: Five themes, bundled LXGW WenKai, clickable links
- 1.0.12: Added "Paste" to the notes drawer
- 1.0.11: Swipe-delete confirmation for entries; started manually moving Smartisan Notes
- 1.0.10: Added a ⋯ menu to the right of date entries (Edit / Move to notes / Delete)
- 1.0.09: Notes drawer and automatic note saving
- 1.0.08: Daily summary page; changed the label from "recap" to "summary"
- 1.0.07: Reminders now use AlarmManager system alarm-level scheduling; individual reminders use the alarm ringtone
- 1.0.06: Fixed parsing of "this Friday"
- 1.0.05: Rescanned older records by creation time; tested individual reminders on device
- 1.0.04: Automatically detect times in entries, label them under the entry, and set reminders
- 1.0.03: Bundled offline voice pack
- 1.0.02: Tried iFlytek keyboard voice input (not adopted)
- 1.0.01: Initial version, one page per day; tried system speech recognition

## Version and feedback

Current version: 1.9.05. The About page shows the build time after the version number.

Feedback: xingxiws@gmail.com. You can also tap "Feedback" in the app's top-right ⋯ → "About" to send an email directly; “Check for updates” is in About too.

Almanac: lunar-java (MIT, 6tail)

Author: xingxi by DSH Go
