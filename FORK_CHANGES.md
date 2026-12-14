# Phoebe+ fork changes

This fork ([jpage4500/Phoebe](https://github.com/jpage4500/Phoebe)) adds features and fixes on top of upstream [j-roskopf/Phoebe](https://github.com/j-roskopf/Phoebe). This page lists them at a high level, grouped by area.

- ~~Struck-through~~ items have been merged upstream. The upstream PR is linked.
- *(upstream #N open)* means the item is in an open upstream PR.
- Everything else is only in this fork.

Builds of the fork are published as **Phoebe+** on this fork's [Releases](https://github.com/jpage4500/Phoebe/releases) page.

## Fork builds and releases

- Android, Windows and Linux builds are published to this fork's Releases whenever a PR is merged. A failed platform can be re-run on its own. macOS is built only when the workflow is run by hand, because GitHub often has no Mac runner free.
- Android and desktop apps are named **Phoebe+**, and desktop update checks point at this fork's releases.
- Fork builds don't report crashes to upstream's Sentry project.
- Script to build a release's macOS DMG locally.

## Sign-in and accounts

- Mobile sign-in is a grid of server tiles. Each server opens its own connect page. *(upstream #235 open)*
- Server addresses are more forgiving: `http://` and the server's default port are added when missing. *(upstream #235 open)*
- Sign-in errors are shown as one readable sentence, with provider tooltips on the tiles. *(upstream #235 open)*
- Jellyfin server discovery results show under the Find servers button. *(upstream #235 open)*
- Signing out asks for confirmation first. *(upstream #235 open)*
- The keyboard's Enter key moves from server to username to password, then closes the keyboard.
- Sign out is a large button at the bottom of Settings > Account, instead of an item in the mobile overflow menu.
- ~~Jellyfin sign-in works on newer servers (sends the `Authorization` header).~~ ([#227](https://github.com/j-roskopf/Phoebe/pull/227))

## Settings

- Mobile Settings opens to a hub of category pages. Each sub-page has a single header. *(upstream #235 open)*
- Navidrome, Jellyfin and Emby can switch between Quick and Full library sync in Settings without signing out.

## Navigation and general UI

- ~~Back no longer revisits the same screen twice.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))
- ~~The mobile A-Z scrub bar no longer steals taps and back swipes.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))
- ~~Collection sort chips scroll horizontally instead of being cut off.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))
- Library and Playlists put search in the toolbar title and add a favorites filter on mobile. *(upstream #235 open)*
- Toasts can be swiped away.
- Tighter spacing on the mobile Home and Library screens.

## Home

- Favorite playlists show as artwork tiles, like favorite albums.
- Placeholder tiles show while home favorites load.
- Long-press favorite or recently added artists and albums to shuffle them. *(upstream #234 open)*
- Favorites "View all" opens the filtered browse tab on mobile.
- The Decade Mix dialog closes once the chosen decade starts playing.

## Library and search

- Search queries the Subsonic server alongside the local catalog.
- Navidrome now-playing and richer artist pages.
- Artists, Albums and Songs each keep their own sort, order and view.
- The "Not in library" badge shows on song rows and queue rows, and survives a restart.
- ~~The artist A-Z rail shows when sorting by date added.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))

## Playlists

- Shuffle button next to Play All on mobile playlist pages. *(upstream #234 open)*
- Playlist create actions moved into the mobile overflow menu.
- Removed the "Curated by" line from playlist details.
- Playlists the server no longer has (such as expired Octo radio playlists) are removed instead of showing empty. A refresh replaces the server's playlists instead of merging them.
- A failed playlist load is reported as an error instead of showing an empty playlist.
- Long-pressing a playlist to shuffle it shows an error on phones when its songs can't be loaded, instead of doing nothing. Songs fetched while a play-history sync is running are no longer lost.
- The Playlists screen can be sorted by name, last updated, date created, recently played or most played, ascending or descending (mobile overflow menu, desktop header). Dates come from the server. Play counts are kept by the app, since servers don't report them.
- Home's favorite playlists, artists and albums rows follow the chosen sort: the Playlists screen's order for playlists, the Library tab's order for artists and albums. The Favorite Playlists pages follow it too and have the same sort menu.

## Playback

- Song radio: start a radio from a single song (Jellyfin, Emby, Navidrome; hidden for Plex). *(upstream #234 open)*
- Volume normalization using ReplayGain loudness data, with Off/Track/Album/Auto modes. *(upstream #234 open)*
- Long-press Play All on an album to shuffle it. *(upstream #234 open)*
- Tighter Song Detail layout. *(upstream #234 open)*
- Swipe the mobile mini player down to dismiss it while paused.
- Queue edits while casting reach the Cast device: reordering, removing, Play Next and Add to Queue. On Android the current song keeps playing.
- Playback recovers when a VPN (such as Tailscale) is slow to wake: longer timeouts while a VPN is active, and a retry when a stream stalls. Android waits 15 seconds before retrying, so a NAS has time to wake its drives.
- The queue and position survive Android closing the app: the app reopens on the paused queue, and a Bluetooth, headset or car play button resumes it.
- The queue keeps playing after a stream had to be retried. Before, playback could stop after that song when away from home Wi-Fi, or restart the song a few seconds in.
- Playback pauses when headphones are unplugged or Bluetooth audio (such as a car) disconnects, instead of continuing on the phone speaker.
- ~~Shuffle works when tapping a song or while casting.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))
- ~~Navidrome artist radio and Keep Playing suggestions.~~ ([#228](https://github.com/j-roskopf/Phoebe/pull/228))
- ~~Up Next no longer crashes when the queue holds the same track twice.~~ ([#230](https://github.com/j-roskopf/Phoebe/pull/230))

## Downloads and offline

- Redesigned Downloads page with status sheets and moving downloads between folders.
- Downloaded songs stay playable offline when the catalog is refreshed.
- When the server can't be reached, playback skips to the next downloaded song, and shows a notice when the server is back.

## Library sync

- The launch refresh skips the full sync when the server reports no library changes.
- A full Navidrome sync only fetches new or changed albums.
- A library sync cut short (screen off, app frozen or killed) resumes when the app is next opened or brought back. A Navidrome Full sync saves its progress every 100 albums, so it only fetches the rest. If the network drops mid-sync, the albums fetched so far are still saved, and a resumed sync's progress counts on from where it stopped.
- Phones load every playlist's songs in the background after a sync, as desktop already did, so opening or shuffling a playlist doesn't wait on the server. Each playlist is fetched once, then again only when the server reports it changed.
- During a Navidrome Full sync, artists, albums and playlists show as soon as the album list loads, and songs fill in every 100 albums instead of all at the end. The progress reads "Loading album songs…".
- The library loading strip uses short messages, with counts such as "168 / 830 albums" on the same line when they fit.
- Subsonic play-history sync is faster (parallel requests, only recently played albums) and shows its progress on refresh.

## Backup and restore

- Backups are saved and restored through the system file dialogs.

## Developer

- Settings > About has a Debug logging switch so release builds write their logs to logcat. Logs stay on the device.
- On Android, debug logging also writes to two rotating files of about 1.5 MB each, including crashes, so a problem can be read back later: `adb pull /sdcard/Android/data/<package>/files/logs/`. Playback logs each step of finishing a song and moving to the next, plus player errors and commands from cars and headsets.
- ~~Debug builds skip the startup update check.~~ ([#233](https://github.com/j-roskopf/Phoebe/pull/233))
