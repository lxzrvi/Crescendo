# Crescendo

## Lyrics

Open Lyrics from Now Playing or tap the cover. Crescendo checks an imported local
`.lrc`/text file first, then supported embedded ID3v2.3/v2.4 USLT or
millisecond-timed SYLT lyrics. Use **Choose file** in the Lyrics panel to import
lyrics for the current song. Synced lines follow playback and can be tapped to
seek; plain lyrics are scrollable.

When **Settings → Music → Online lyrics** is enabled and no local lyrics are
available, Crescendo may query [LRCLIB](https://lrclib.net/) over HTTPS when the
Lyrics panel is opened. A lookup sends the song title and artist, and when
available its album and duration; the service also sees the connection's IP
address and the app's identifying user agent. Results can be cached on the
device. Turn the setting off to prevent online lookups; existing local and
cached lyrics remain available. Not all songs have matching lyrics.
