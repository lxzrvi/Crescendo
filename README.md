# Crescendo

## Lyrics

Open Lyrics from Now Playing or tap the cover. Crescendo checks an imported local
`.lrc`/text file first, then supported embedded ID3v2.3/v2.4 USLT or
millisecond-timed SYLT lyrics. Use **Choose file** in the Lyrics panel to import
lyrics for the current song. Synced lines follow playback and can be tapped to
seek; plain lyrics are scrollable.

When **Settings → Playback & privacy → Online lyrics** is enabled and no local lyrics are
available, Crescendo queries [LRCLIB](https://lrclib.net/) over HTTPS when the
Lyrics panel is opened. If there is no synchronized match, it may also query
[SyncLRC](https://synclrc.dev/), which aggregates additional sources. A lookup
sends the title and artist, and when available the album and duration; each
service also sees the connection's IP address and the app's identifying user
agent. SyncLRC may consult its own upstream providers; Crescendo does not save
SyncLRC lyric bodies to disk. LRCLIB results may be reused from a device cache
for up to 24 hours; expired files are removed during later cache access and
Android may clear them sooner. Turn the setting off to prevent online lookups;
imported and embedded lyrics remain available, as do unexpired cached LRCLIB
results. Not all songs have matching lyrics.
SyncLRC states that access does not grant rights to redistribute lyrics. Review
provider terms and applicable content rights before distributing the app.

## Playback and sharing

Playback uses Android's media session and notification. Dismissing the activity
from Recents does not intentionally stop ongoing audio; Android force-stop and
platform battery restrictions still apply. The sleep timer is handled by the
playback service while it is alive. Home pull-to-refresh asks Android to index
accessible, not-yet-indexed audio in common Music, Download, Podcasts and
Audiobooks folders, then re-queries MediaStore. This bounded, best-effort scan
uses the existing audio permission, not broad all-files access; private or
`.nomedia` folders, inaccessible files and Android storage restrictions can
prevent discovery.

The song menu offers a Crescendo image card or the actual local audio file. Cards
are rendered in the app's private cache and shared through temporary read-only
URI grants. Audio sharing includes available title and artist extras, but the
receiving app determines whether it displays a rich preview. No public hosted
share link is created.

A name and design style can be chosen in setup and changed later in Settings.
Material You uses the device's dynamic colors on Android 12 and later; iOS and
Crescendo use their own palettes, shapes, typography and component treatments.
The default accent follows the chosen style; a custom RGB hex color is optional.
