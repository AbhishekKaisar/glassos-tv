# Changelog

## Unreleased

- The screensaver shows the whole photo, whatever its shape: its frame now takes the photo's own shape (a wide strip
  for a panorama, a tall one for a phone photo, a square for a square photo), as large as fits left of the clock. It
  used to crop every photo to one of two frames, a wide one or a 3:4 one.
- Control Center no longer freezes the remote on a busy TV. It asked the system for the Wi-Fi name, the VPN state and
  what is playing while opening, and right after boot the Wi-Fi answer could take over 5 seconds, so Android reported
  GlassOS not responding. These are now read in the background: the panel opens at once with the last ones and
  updates when the new ones come in. The home also checks for music only when it could open Now Playing, not every
  15 seconds.
- Holding OK on an app or a TV input opens its options (Move, Add to or Remove from top row, Change icon for an
  input, Hide) instead of starting the move straight away. They used to need the Menu button while moving, which many
  remotes (Chromecast with Google TV, Google TV Streamer and others) do not have, so an input's icon could not be
  changed on those TVs.
- Control Center looks like tvOS's: the time and date head the panel, with the tabs beside them as round icons
  (Profile, Controls, and Now Playing and VPN while active) and the shown tab lit. The tab name above the buttons is
  gone, and nine buttons make a three by three grid instead of two full rows and one button on its own.
- Control Center pages (Sleep Timer, Inputs, Switch Profile) are lists, as in tvOS: long input names fit, the Turn Off
  row shows the time left, and a list longer than half the screen scrolls.
- Control Center's Profile tab has a Name and Photo row that opens GlassOS settings, so it is not empty on TVs
  without profiles.
- Now Playing shows the progress with the elapsed and remaining time, and Down from its tab lands on Play/Pause. When
  the track changes while Control Center is open it shows the new title and art (it kept the old ones), and the
  buttons control the session shown even if another app took over.
- Fire TV: after Home, the focus sound and a tile's focus animation no longer repeat on their own every few seconds,
  and the first top row app no longer stays enlarged for a moment. Package broadcasts that change nothing shown now
  refresh the tiles in place instead of rebuilding them (and no longer cancel an app being moved), and only a key
  press plays the focus sound (#16).
- Edit top row: an app being moved no longer snaps back when Fire OS sends a package broadcast that changes nothing
  shown; the move carries on where it is (#23).
- A package broadcast no longer throws away the home GlassOS prepares for the Home button: it takes the new app list
  and stays ready, so Home covers the stock home as fast after app updates as before them (#24).
- Fire TV setup: any refusal from the TV's own ADB other than debugging being off now points to the grants from a
  computer, like a closed connection, instead of "turn debugging off and on" (late Fire OS 6 refuses differently).
  On Fire OS 5 and 6 it names their notification access command, and the next visit leads with the computer steps
  until Fire OS is updated (#20).
- Android TV: when GlassOS is the default home app, Settings shows "Replace Android TV home" dimmed as "Not needed"
  and focus passes over it, instead of reading On for a watcher that does not run (#2).
- Setup: the welcome logo is sharp. It was the 96 px launcher icon stretched to 240 px; it now comes from a vector
  source of the same design (docs/logo.svg), rendered at 480 px. The launcher icon itself is unchanged (#1).
- Shorter first-run setup, like the Apple TV's: welcome, name, top row, permissions (and the home screen step on
  Android TV), then done. The country follows the TV's region and the profile photo is optional, so both moved to
  Settings, which now shows the country in use instead of "Not set". The last step no longer says a long press adds
  an app to the top row; it says to hold OK to move it.
- TVs with no device admin at all, such as the Nvidia Shield, no longer list Device admin as a permission that cannot
  be granted, and Control Center leaves out Sleep and the sleep timer there instead of failing. The README and
  AGENTS.md note that the Shield turns its stock launcher back on at every restart (#31).
- GlassOS no longer prepares the Home overlay when the home watcher cannot run, for example when it is the default
  home app: that prepared home was never shown, and it held a full home's views in memory while other apps ran.
- A small shield shows before the time in the profile pill while a VPN is connected, so you can see it without
  opening Control Center (#26).
- Top Shelf: two more sources in Settings > Top Shelf, TMDB trending today and TMDB trending this week, which show
  TMDB's trending titles whatever service they are on. Every title source now starts in a new order each time
  GlassOS starts (#29).
- README: the install section names the current APK and gives its direct link to type into Downloader; GitHub's
  `releases/latest` link does not work for pre-releases (#21).
- README: a Companion apps section, starting with TV Button, which brings back recent apps on Google TV once the
  stock launcher is off (#28).
- One-tap permissions on rooted TVs: Set Up asks the root manager and runs the same grants as root, with no ADB
  debugging needed, and falls back to the TV's ADB if root is refused (#9).
- Control Center: an Inputs button on TVs with HDMI or other inputs (Fire TV Edition TVs, the Fire TV Cube, Android
  TVs). It lists the inputs by the names given on the TV and opens one in the TV's own player; with a single input it
  opens that one at once (#11).
- Settings > Reduce transparency, like the tvOS accessibility option: every panel, the shelf and the profile pill draw
  a solid base instead of the blurred art, and the drawer a solid ground. Off by default (#10).
- Custom app icons: an image in Pictures/Glass/icons named after an app (or its package) replaces that app's tile
  art, as a banner when wide or as an icon when square. Changes there show on coming back to Home (#32).
- Sleep timer: a timer set before the TV restarted no longer keeps counting down in Control Center. The restart had
  dropped its alarm, so it would never have put the TV to sleep.
- One-tap permissions: when the TV's ADB stops answering before any prompt, setup no longer says "No answer from the
  TV's prompt"; it treats it as the TV closing its ADB (on Fire TV, the computer steps) and does not wait twice.
- Setup: reaching the top row step before the app list has loaded no longer freezes the panel while every app's art
  is rendered; the step says it is loading and fills in when the list is ready.
- Top Shelf: a TV whose language has a region number instead of a country (Spanish for Latin America, es-419) no
  longer sends that number to TMDB, which lost the titles on your services; it uses US until a country is chosen in
  Settings, which shows it.
- Custom icons: the check for changes in Pictures/Glass/icons runs in the background, no longer on the main thread
  at every Home press while GlassOS takes over from the overlay.
- Custom icons: an image named after a package now always beats one named after a label; a label shared by two apps
  matches neither, so they no longer get the same icon; and of two files whose names match the same, the first by
  name is used every time.
- Control Center: Do Not Disturb without notification access now says where to grant it, instead of "(see handoff)",
  a note left over from development.
- Now Playing shows the app that is playing when another app has a paused session listed before it.
- After Home with Control Center open in the overlay, the overlay's Control Center no longer keeps a once-a-second
  timer and a media callback running for good, which kept the whole removed overlay in memory.
- Without a profile photo, the profile pill draws its glass avatar from a bitmap made once, instead of building two
  gradients on every frame of the Top Shelf.

## 1.0.2-beta (2026-10-23)

- Hold OK on any app to move it, like Apple TV: the tile lifts and wiggles, the arrows move it across the top row
  and the apps below, OK drops it and Back puts everything back. A full top row passes its last app down to the
  front of the drawer. Menu while moving adds the app to or removes it from the top row, or hides it.
- Every app can now be re-ordered, not only the top row. The order is kept; new apps go at the end and uninstalled
  apps drop out. Until you move an app the drawer stays alphabetical.
- Hidden apps: hide an app from its menu, or choose apps in Settings > Hidden apps, which also shows them again.
  Hidden apps stay out of the drawer, the top row and the top row picker, and still open from the Top Shelf.
- A hold of OK on an app no longer adds it to or removes it from the top row; that is in the move menu now.
- Edit top row: the other tiles keep jiggling after an app is moved.
- One-tap permission setup: when the TV's ADB accepts the connection and then closes it (Fire OS since 7.6.6.9 and
  8.1.0.3, and late Fire OS 6, block apps from using the TV's own ADB), setup now says so and points to the manual
  grants from a computer. Other ADB errors show the exception and its message.

## 1.0.1-beta (2026-10-22)

GlassOS now targets Android TV and Google TV as well as Fire TV. The repository moved to
https://github.com/AbhishekKaisar/glassos-tv (the old URL redirects).

- Detects the platform (Fire TV, or Android TV / Google TV) and keeps every Fire TV behaviour as it was.
- Android TV: a new setup step, "Make GlassOS your home screen", that tries the system's default home prompt, the
  Default home app page, then `cmd package set-home-activity` over the TV's own ADB. Also in Settings > Home screen.
- When GlassOS is the default home app, the home watcher does not run at all; Home and boot open GlassOS directly.
- Builds that keep their own home (the stock launcher outranks the chosen default) fall back to the watcher, which
  now also covers the Google TV, Android TV and Leanback launchers.
- Control Center on Android TV opens the standard Settings pages (Wi-Fi, Sound, Accessibility, Bluetooth or
  Remotes & Accessories, Settings). Parental is hidden there; Switch Profile opens accounts and profiles where the
  TV has that page.
- Settings pages opened from GlassOS on Android TV get their own task, so Home always returns to GlassOS.
- Setup's debugging instructions and connection errors are written per platform, including Android 11 wireless
  debugging, which does not open port 5555.
- Footer and About: not affiliated with Google, Amazon or Apple; trademark notices for Android TV, Google TV and
  Fire TV.

## 1.0.0-beta (2026-10-22)

First public release.

- tvOS-inspired home for Fire TV: rotating Top Shelf, glass shelf of up to six apps with a peeking app drawer,
  adaptive profile pill, Control Center, comes back after Home, starts at boot.
- Top Shelf sources: TMDB (default, prefers your installed streaming services in your country), Apple TV
  (unofficial, off by default) and built-in scenes.
- First-run setup: name with an on-screen keyboard, profile photo or the glass avatar, country, top-row apps.
- One-tap permission setup through the TV's own ADB, with manual commands documented.
