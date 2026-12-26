# Point voice protocol, version 2

Plugin channel: `PointVoice`, both directions, over the normal Minecraft connection.
Numbers are big-endian. The first byte is the type. `str` is a u8 length and that many UTF-8 bytes.

| Direction | Type | Body |
|---|---|---|
| client to server | 1 HELLO | u8 version |
| client to server | 2 AUDIO | u8 flags, u16 sequence, Opus frame |
| client to server | 3 GROUP JOIN | str name, str password (creates the group if there is none) |
| client to server | 4 GROUP LEAVE | |
| server to client | 1 WELCOME | u8 version, u8 max kbit/s |
| server to client | 2 AUDIO | 16 byte speaker UUID, u8 flags, u8 volume, u16 sequence, Opus frame |
| server to client | 3 GROUPS | str own group (empty: none), u8 count, each: str name, u8 has password, u8 members |
| server to client | 5 PLAYER | u8 present, 16 byte UUID, str name: who else uses voice |
| server to client | 4 NOTICE | u8 code: 1 wrong password, 2 bad name, 3 too many groups |

- Flags: bit 0 whisper.
- Volume: 0 to 255, how near the speaker is (255 for team, room and group voice).
- Audio: Opus, 48 kHz mono, 20 ms per frame, at most 400 bytes a frame.
- The client sends HELLO once after joining, and speaks only after WELCOME (none: voice is off).
- The sequence counts up per frame and wraps. A receiver drops frames that are late
  and never queues more than about 200 ms.
- The server drops frames from a speaker who exceeds the limit, and does not send
  audio to a listener whose connection is backed up. Nothing is resent.
