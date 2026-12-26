<p align="center">
  <img src="docs/screenshots/tv-subscriptions.jpg" alt="BeamTube on a TV, showing the Subscriptions feed" width="100%">
</p>

# BeamTube

**An uncluttered YouTube client for Android phones, tablets and TVs, for people who sit down to watch.**

Website: **[beamtube.johankrs.com](https://beamtube.johankrs.com/)**, a short tour in English, Portuguese and Spanish.

The official YouTube app is built to keep you scrolling. Shorts in every corner, comments under
everything, notifications, autoplay into whatever is trending. That's fine when you want it. But a
lot of the time you just want to watch the channels you chose, the hour-long documentary you saved
last week, or a quiet playlist to fall asleep to.

BeamTube starts from that side. It opens on your subscriptions, shows only what matters,
leaves out the things designed to pull you somewhere else, and adds the small tools that make long
videos nicer to watch. One APK runs on your phone, your tablet and your Android TV, and picks the
right interface by itself.

> **BeamTube is an unofficial app.** It is an independent project, not affiliated with, endorsed by
> or sponsored by YouTube or Google. See [Legal](#legal) below.

## Contents

- [How it differs from the official app](#how-it-differs-from-the-official-app)
- [Made for longer videos](#made-for-longer-videos)
- [Falling asleep to videos](#falling-asleep-to-videos)
- [Explore](#explore)
- [Your topics](#your-topics)
- [Subscribe to playlists](#subscribe-to-playlists)
- [On the TV](#on-the-tv)
- [On phones and tablets](#on-phones-and-tablets)
- [Make it yours](#make-it-yours)
- [What's not in BeamTube](#whats-not-in-beamtube)
- [Install](#install)
- [Privacy](#privacy)
- [Building from source](#building-from-source)
- [Legal](#legal)

## How it differs from the official app

| | YouTube app | BeamTube |
| --- | --- | --- |
| **Home screen** | An algorithmic home feed | Your subscriptions, newest first |
| **Shorts** | Everywhere | Nowhere, ever |
| **Comments, live chat, notifications** | Yes | No |
| **Live streams** | Mixed into every feed | Only in search, and in Subscriptions if you turn them on |
| **Titles and audio** | Often auto-translated titles and dubbed audio | Always the original title and the original audio track |
| **Phone, tablet and TV** | Separate apps that look and behave differently, and frequent redesigns | One app with a consistent look that doesn't keep changing, laid out for each screen |
| **Duration filters** | Under 4, 4 to 20, or over 20 minutes | Also 30, 45 and 60 minutes or more |
| **Older videos** | Hard to find | A "Before 2015" (or any year) filter |
| **Subscribing to a playlist** | Not possible | Yes, new videos show up with your subscriptions |
| **Links from other apps** | Go to your watch history | Play without touching your history (you can change this) |
| **Hiding topics** | "Not interested", one video at a time | Topics you see less of, matched by keywords |
| **When a video ends** | Autoplays whatever comes next | A few suggestions, then back to your list (or your choice) |

## Made for longer videos

Most of what BeamTube adds is about the moment after you press play.

- **Long videos are easy to find.** Search and Explore can filter for 30, 45 or 60 minutes or more,
  and "Before *year*" digs up older videos the algorithm has long forgotten.
- **It remembers where you stopped**, on every device, and picks up from there next time.
- **You choose which parts to skip.** A turquoise stretch on the timeline (gold with green,
  teal or blue themes) marks a possible sponsor read or long intro. BeamTube estimates these
  stretches from YouTube’s “most replayed” graph when available. It works for guests and
  free and Premium accounts without a third-party service. Suggestions can differ from YouTube’s.
- **Chapters** show on the timeline, with the current chapter's name and a thumbnail preview while
  you scrub. On the TV, left and right only move the preview: press OK to jump there, or press Back
  to stay where you were. Hold the arrow and it goes faster.
- **Captions you can read, in the language you pick.** In Settings > Captions, choose the app's
  language, each video's original language or English; YouTube translates them when the video has
  no captions in that language. The captions button in the player just turns them on and off.
  Always centered, white with a thin outline, and automatic captions appear two lines at a time
  instead of scrolling word by word.
- **Playlists play in order**, so Watch later works as a real queue. You can reorder it by dragging,
  swipe a video to the top, or swipe it away, with Undo.
- **The best picture your screen can show.** On TV the player goes for 4K first and only steps down
  when the TV really can't keep up; phones and tablets start at 1080p. If you pick a resolution by
  hand, it stays.
- **Loading takes the video's colors.** While a video loads, its thumbnail fills the screen,
  lightly blurred, and the video fades in from it, with no black screen or black bars.
- **The player opens and closes with a quick animation,** growing in over your list and shrinking
  away when you go back, in a fifth of a second. On phones and tablets you can also drag down on
  the video to close it: the video stays put, blurring and darkening as you pull, and closes when
  you let go.
- **When a video ends,** BeamTube shows a few suggestions over the blurred thumbnail (the next video
  from the list you came from, one from the same channel, and related videos that respect your
  topics), with Back already focused on the TV. If you don't pick anything, it takes you back to your list after 15 seconds
  instead of autoplaying the next thing. In Settings you can make it go straight back, play the
  first suggestion, or just stay on the video. Playlists keep following Then play, and with a limit
  there or Turn off set, the video just stops, as before.

<p align="center">
  <img src="docs/screenshots/player-tv.jpg" alt="The player on TV, with chapters on the timeline" width="49%">
  <img src="docs/screenshots/player-phone-jumped.jpg" alt="The phone player after jumping over a sponsor segment" width="49%">
</p>
<p align="center">
  <img src="docs/screenshots/tv-end-screen.jpg" alt="The end of a video on TV: suggestions and a Back button" width="80%">
</p>

## Falling asleep to videos

BeamTube grew out of falling asleep to playlists on the TV, so the player has a sleep mode. Tap
the moon:

- **Brightness:** from 100% down to 0% (in steps of 10 on the TV). The picture and captions dim without touching the TV's own
  brightness, so the room stays dark while the sound keeps going. The player controls and the rest
  of the app dim to the same level (never below 10%, so you can still find your way), and it all
  stays that way until you close the app.
- **Then play:** how many more videos of the playlist should play after this one, from none to all.
- **When done** (TV only): stay on, or **turn the TV off** when the last video ends. You get ten
  seconds to cancel, then the TV goes to sleep (and with HDMI-CEC, the TV set switches off too).

On a phone, you can switch the screen off and the video keeps playing as audio only, without
downloading the picture, with the usual controls on the lock screen. Leave the app while a video is
playing and it moves into a small floating window.

<p align="center">
  <img src="docs/screenshots/player-tv-sleep.jpg" alt="The sleep mode panel in the TV player" width="80%">
</p>

## Explore

Recommended is still there, if you like it. Explore is a different way to find new things, and it
comes from the people you already trust.

Creators often list other channels they like on their own channel page. Explore reads those lists
from the channels you subscribe to, and shows you videos from about ten of the recommended channels
at a time: a couple of recent ones and a couple of their best-known or favorite older ones. Every
refresh draws a different set of channels. Channels you already follow, channels you blocked and
second channels of creators you follow (translations, podcasts, "2nd channel") are left out, and so
are videos you've already watched.

The date, duration and sort filters work here too, so "60 minutes or more, before 2018" is a
perfectly good way to spend an evening.

You can browse those lists yourself, too: a channel's page has a Channels tab with the channels it
features.

<p align="center">
  <img src="docs/screenshots/tv-explore.jpg" alt="Explore on TV" width="66%">
  <img src="docs/screenshots/phone-explore.jpg" alt="Explore on a phone" width="22%">
</p>

## Your topics

The first time you open BeamTube, it asks two questions: what you'd like to see more of, and what
you'd like to see less of. Pick from more than 40 suggestions, from documentaries, history and
engineering to sleep and relaxing videos, or from gaming, news and celebrity gossip on the other
side. You can skip it and come back any time in Settings.

- **See more of:** videos about these topics come first in Recommended.
- **See less of:** videos about these topics don't show up in Recommended, in Explore or in videos
  from subscribed playlists.
- **Your subscriptions are never filtered by topic.** You chose those channels.

A topic is just a name and a list of keywords, matched as whole words in the title and the channel
name. In Settings > Topics > Your topics you can change the keywords of any topic or add your own. You can also block a
channel, and it disappears from everywhere.

<p align="center">
  <img src="docs/screenshots/phone-topics.jpg" alt="Choosing topics to see more of" width="30%">
  <img src="docs/screenshots/phone-topics-less.jpg" alt="Choosing topics to see less of" width="30%">
</p>
<p align="center">
  <img src="docs/screenshots/tv-topics.jpg" alt="Choosing topics on TV" width="80%">
</p>

## Subscribe to playlists

YouTube lets you subscribe to channels, but not to playlists. In BeamTube, open a playlist from any
channel and tap Subscribe. From then on, new videos added to it show up in your Subscriptions feed,
next to the videos from your channels.

The subscription is stored as a saved playlist in your YouTube account, so it's the same on all
your devices. If you already follow the channel, its videos aren't repeated. Settings > Playlists >
Subscribed playlists lists them, and you can unsubscribe from there.

## On the TV

- Made for the remote: big cards, clear focus, everything reachable with the D-pad.
- Hold OK on a video to save it, remove it, go to the channel or see related videos.
  **Related videos** uses chapters and the description when available. If a new upload has few
  matches, BeamTube also looks for earlier videos on the same subject, keeping your filters.
  Automatic searches for related videos go to YouTube without your account or its cookies.
- **Reorder videos in the TV grid.** In Watch later or another playlist you own, wait for the list
  to sync, hold OK on a video and choose **Reorder**. Move it with the arrows. OK saves the new
  position and Back cancels the move. Press OK to pick up another video or Back to finish.
- All your subscribed channels, A to Z, are in the photo menu at the top.
- Search is the magnifying glass to the left of Subscriptions. Back always takes you to
  Subscriptions first, and from there it closes the app.
- Sign in by scanning a QR code with your phone.
- **The YouTube button on your remote can open BeamTube.** Turn on BeamTube's Accessibility
  service once (Settings > YouTube button on the remote takes you there), press the button, and
  the app learns your remote's key by itself.
- Come back after a while and Subscriptions are already refreshed, with the new videos on top.
- Rest the focus on a video for a couple of seconds and BeamTube starts getting it ready, so it
  opens faster when you press OK.
- **Tabs on top or a side menu.** Settings > Layout switches the TV to the tablet layout: the tab
  icons in a menu on the left, with Settings at the bottom, and the name of the open tab on top.
- A near-black background by default, because TV screens show dark grays much lighter than phones
  do.
- **Up next in the player.** Under the player controls there's a row with the next video from your
  list and related and recommended videos. Press Down from the buttons and it slides up while the
  video keeps playing; OK plays the one you pick.
- **Jump ahead with the remote.** Press Right to preview the next 10 seconds. If a white dot
  appears, press Right again to preview that spot. OK confirms the time shown and Back cancels.
- In the player, OK pauses right away, and Left and Right bring up just the timeline with the
  preview. Back hides the controls first, and the row of buttons wraps around from Play to the
  sleep button. OK on the sleep button opens and closes its box and keeps the focus there; Up goes
  into the box, where Left and Right change each line, and Down comes back.

<p align="center">
  <img src="docs/screenshots/player-tv-up-next.jpg" alt="The Up next row in the TV player" width="49%">
  <img src="docs/screenshots/tv-side-menu.jpg" alt="BeamTube on a TV with the side menu" width="49%">
</p>

## On phones and tablets

- Double-tap either side to move 10 seconds and keep tapping to add more. Hold the video
  to watch at 2× until you lift your finger. After moving forward, tap **Jump ahead** if
  it appears and you want to skip the rest of the highlighted section.
- Swipe sideways to switch tabs, pull down to refresh.
- Long-press a video for a menu with the video on top: save it to Watch later, share its YouTube link
  with any app, see related videos, or go to the channel. In your own playlists, long-press and drag
  to reorder.
- The icon next to Subscriptions lists all your subscribed channels, A to Z.
- The player turns by itself to fit the video, and a button switches orientation.
- On tablets, three columns in portrait and a side rail in landscape.

<p align="center">
  <img src="docs/screenshots/tablet-landscape.jpg" alt="BeamTube on a tablet in landscape" width="80%">
</p>
<p align="center">
  <img src="docs/screenshots/phone-watch-later.jpg" alt="Watch later on a phone" width="30%">
  <img src="docs/screenshots/phone-playlist-subscribe.jpg" alt="Subscribing to a playlist" width="30%">
  <img src="docs/screenshots/phone-search.jpg" alt="Search with filters" width="30%">
</p>

## Make it yours

- **One BeamTube for the whole house.** Everyone can sign in with their own YouTube account and
  keep their own topics, blocked channels, settings, saved lists and where each video stopped. Your
  photo at the top switches users, or adds an account. BeamTube opens on the last user, with no
  picker when it starts.
- **Guest.** Use BeamTube without an account, with Search only (YouTube doesn't recommend anything
  without an account). Nothing goes to any account, and the device doesn't remember where you
  stopped.
- **Fourteen icon colors** and **nine highlight colors** in Settings. The highlight color is used for
  the open tab, progress bars, focus on TV and the player.
- **Three backgrounds:** graphite (the phone default), near black (the TV default) and pure black
  for OLED screens.
- **English, Portuguese and Spanish.** BeamTube follows your device's language, or you can pick one
  in Settings > Language.

<p align="center">
  <img src="docs/screenshots/phone-users-menu.jpg" alt="The photo menu, to switch users" width="30%">
  <img src="docs/screenshots/phone-accent-teal.jpg" alt="The Teal highlight color" width="30%">
  <img src="docs/screenshots/phone-settings-pt.jpg" alt="Settings in Portuguese, with the users on top" width="30%">
</p>
<p align="center">
  <img src="docs/screenshots/tv-topics-es.jpg" alt="The topics screen in Spanish on TV" width="80%">
</p>

## What's not in BeamTube

On purpose: Shorts, comments, live chat, notifications, uploads, the Trending and Shopping
sections, and most buttons. You can like, dislike, save and subscribe, and that's it. If you need
the rest, the official app is still there.

## Install

BeamTube needs Android 6.0 or newer, on an ARM device (that's nearly every phone, tablet and
Android TV).

1. Download `beamtube-X.Y.Z.apk` from the latest [release](https://github.com/JohanKRS/beamtube/releases/latest)
   and install it. On a TV, a file manager or the "Downloader" app makes this easier.
2. Open BeamTube and sign in with the code on [youtube.com/activate](https://youtube.com/activate)
   (on TV, scan the QR code). You sign in on Google's own page; BeamTube never sees your password.

**If Play Protect blocks the install.** On some phones, Google Play Protect stops BeamTube with a
message like "This app can request access to sensitive data". That's not because BeamTube is
harmful. In some countries, Brazil among them, Play Protect
[blocks any app installed from a browser, a messaging app or a file manager when it has an Accessibility service](https://developers.google.com/android/play-protect/warning-dev-guidance),
because scam apps abuse that service. BeamTube has one only for the TV (turning the TV off at the
end, and the remote's YouTube button). So it can install on one device and be blocked on another:
it depends on the country, on how you install it and on whether Google has turned this on for that
phone yet.

- If Play Protect only asks to scan the app, let it scan and then install.
- If it blocks it, turn Play Protect off for a moment: in the Play Store, tap your profile picture,
  then Play Protect > Settings (⚙) and turn off "Scan apps with Play Protect". Install BeamTube and
  turn it back on. Do the same if an update is blocked later.
- From a computer, `adb install beamtube-X.Y.Z.apk` also works and isn't blocked this way.

**Updates:** with [Obtainium](https://github.com/ImranR98/Obtainium), add
`https://github.com/JohanKRS/beamtube` and BeamTube updates itself from the releases here.

**Open YouTube links in BeamTube** (Android 12 and newer): in the system settings, open the YouTube
app's "Open by default" page and turn off "Open supported links", then open BeamTube's page and add
youtube.com, m.youtube.com and youtu.be. In BeamTube, Settings > YouTube links (phone and tablet)
shows whether they're on and opens that page.

**Turn the TV off at the end, and the remote's YouTube button** need BeamTube's Accessibility
service: Settings > Accessibility > BeamTube. In BeamTube, Settings > YouTube button on the remote
shows whether it's on and opens that screen. The service only puts the device to sleep and listens
for the remote's YouTube button; it doesn't read the screen. On Android 13 and newer, an app
installed outside the Play Store may need "Allow restricted settings" first (App info > ⋮).
On TCL TVs, the system doesn't let apps start on their own, so after BeamTube updates or the TV
restarts, the YouTube button comes back once you open BeamTube. To skip that, allow auto-start over
ADB: `adb shell appops set app.beamtube AUTO_START allow`.

## Privacy

- BeamTube has no servers, no ads, no analytics and no crash reporting of its own. It sends
  nothing to its developer.
- The app talks to YouTube and Google to sign you in, load your lists and play videos, like any
  YouTube client.
- Your topics, blocked channels, watch positions and settings stay on your device, kept apart for
  each user; the guest keeps nothing. Signing out deletes the account and the lists cached for it,
  but keeps its settings, in case it signs in again.
- To recognize an account when it signs in again, BeamTube keeps its name, email, handle, photo
  address and a short hash of its sign-in token on the device, never the token itself.
- Videos opened from links in other apps aren't added to your watch history, unless you choose
  otherwise.

## Building from source

BeamTube is written in Kotlin with Jetpack Compose (Compose for TV on TV) and plays video with
Media3/ExoPlayer. Sign-in, feeds, playlists and streams come from
[MediaServiceCore](https://github.com/yuliskov/MediaServiceCore), the engine behind
[SmartTube](https://github.com/yuliskov/SmartTube), used unchanged as a git submodule.

```sh
git clone --recursive https://github.com/JohanKRS/beamtube.git
cd beamtube
./gradlew :app:assembleAppDebug
```

You need JDK 17 or newer and the Android SDK (compile SDK 36). The unit tests run with
`./gradlew :app:testAppDebugUnitTest`.

## Legal

**License.** BeamTube's own code is released under the [MIT License](LICENSE). It ships with
open-source software from other people under their own licenses (MIT, Apache 2.0, BSD, EPL 1.0,
CC0 and the SIL Open Font License), listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md),
with the full texts in [licenses/](licenses/). The BeamTube name and logo are not covered by the
MIT License.

**Not affiliated with YouTube or Google.** BeamTube is an independent, unofficial client. It is not
affiliated with, endorsed by, sponsored by or approved by YouTube or Google LLC. YouTube, Android,
Android TV and Google TV are trademarks of Google LLC, used here only to say what BeamTube works
with.

**No warranty.** BeamTube is provided "as is", without warranty of any kind, as the license says.
It depends on how YouTube works today, and YouTube can change that at any time, so things may
break. You use it with your own Google account and at your own risk, and you are responsible for
following YouTube's Terms of Service.

**Content.** All videos, thumbnails, titles and channel names belong to their creators. The
screenshots in this README show public videos from Kurzgesagt, Veritasium, 3Blue1Brown, Real
Engineering, Practical Engineering, Wendover Productions, SmarterEveryDay, PBS Space Time and Kings
and Generals, used only to show the app. BeamTube doesn't download, store or redistribute videos.
