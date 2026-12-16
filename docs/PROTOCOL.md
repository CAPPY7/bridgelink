# Protocol

Version 1. Both installable apps use this. The browser desk does not.

## Framing

Each message is a frame:

1. 1 byte type. `1` means JSON. `2` means binary and is reserved.
2. 4 byte big-endian payload length.
3. Payload. Maximum 1,048,576 bytes. A peer that exceeds this is disconnected.

## JSON envelope

```json
{"v":1,"id":"<uuid>","type":"text","from":"android","ts":1000,"payload":{"body":"hello"}}
```

| Field | Meaning |
|---|---|
| v | Must be 1 |
| id | Unique id. Receivers drop duplicates |
| type | Message name |
| from | `android` or `mac`. An older sender name is still read, then the message is ignored |
| ts | Unix milliseconds |
| payload | JSON object. Unknown fields are ignored |

Golden fixture: `docs/fixtures/text.json`.

## Pairing proof

The phone never sends the PIN.

A QR or `bridgelink://` link contains the Mac certificate fingerprint. The phone sends a PIN proof only when the certificate it sees matches that fingerprint:

```text
proof = HMAC-SHA256(key = PIN, message = fingerprint from the QR)
```

If the certificate is different, the phone sends nothing. Someone in the middle cannot collect a proof and guess the PIN offline.

If the phone has no fingerprint yet (typed address or Wi-Fi discovery), it sends only `SHA-256(phoneNonce)`. The Mac answers with only `SHA-256(macNonce)`. After both commits, each side reveals its nonce. A reveal that does not match the commit drops the link. The 6-digit code is computed only after both reveals, from the certificate the phone actually saw. Someone in the middle cannot grind a nonce after the commit, so it cannot force both screens to show the same code. Three wrong confirms, or one bad reveal, end the attempt on both sides.

```text
code = first 6 digits of HMAC-SHA256(key = "bridgelink-sas-v1",
        message = macFingerprint + newline + phoneNonce + newline + macNonce)
```

The phone uses the fingerprint it actually saw. The Mac uses its own. Someone in the middle makes the codes differ. The Mac issues a token only after both sides tap confirm and the codes match. The phone also refuses that token unless this phone proved the Mac: the QR fingerprint matched and a PIN proof was sent, the user tapped Codes match and the phone's own code equals the Mac's, or the certificate was already in the saved token book. The phone does not pin the fingerprint on a saved-token reconnect. Three wrong confirms end the attempt.

A saved token is sent only when the certificate matches the pinned fingerprint. The Mac stores a hash of each phone token, not the token itself. `New PIN` adds a slot. It does not remove phones that are already paired.

`forget` tells the other side to drop that device. The Mac only drops the phone on the same link and ignores any `deviceId` the phone sends. Fatal error codes are `bad_proof`, `bad_token`, `bad_pin`, `bad_version`, `key_changed`, and `bad_code`. The phone does not retry those.

A waiting connection must send hello within 10 seconds. A fifth waiting connection is refused. Three failed hellos from one address pause that address for 60 seconds.

## Types in 0.4.0

| type | payload | Who sends it |
|---|---|---|
| hello | `name`, plus `proof`, `token`, or `commit` | Phone, first message |
| sas | `commit` = SHA-256 of the Mac nonce | Mac, before the reveal |
| sas_reveal | `nonce` | Each side, after both commits |
| sas_confirm | `code` | Phone, after the user taps Codes match |
| paired | `token` | Mac, after a good QR PIN, a match code, or a known token |
| error | `body` | Either side |
| text | `body` | Either side |
| clipboard | `body` | Either side |
| ping | empty | Phone, about every 20 seconds |
| pong | empty | Mac |
| ring | `flash`, `vibrate` optional | Mac |
| find_stop | empty | Either side |
| find_mac | empty | Phone |
| notify | `app`, `title`, `body` | Phone, only if mirroring is on |
| otp | `body` the code | Phone, only if OTP is on |
| battery | `level`, `charging` | Phone |
| link | `url` http or https only | Either side |
| file_begin | `id`, `name`, `size` | Either side |
| file_chunk | `id`, `offset`, `data` base64, at most 32 KB decoded | Either side |
| file_end | `id`, `sha256` | Either side |
| file_cancel | `id` | Either side |
| file_have | `id`, `offset` bytes already stored | Receiver, after `file_begin` |

A sender waits up to one second for `file_have`. It skips that many bytes and continues. The same file keeps the same id, so a dropped link can resume. The receiver keeps the partial until the hash matches. A file name is the last path segment, with control characters removed. `..` is not a name. The receiver checks the SHA-256 and deletes the file if it does not match. Files over 4 GB are refused. A folder is zipped first. `file_cancel` drops the partial. A link that is not http or https is refused. Clipboard images use `clipboard_image` and must fit in one frame.

Since 1.3.2 (no new message types):

- `file_cancel` from the receiver, for a file the other side is sending, stops the sender's loop. The sender clears its progress row. The Mac sends it once when it refuses a file (bad chunk, write error) and when you press Cancel on its Receiving card. Chunks that arrive after that are dropped without another message.
- A sender that did not get `file_have` in time starts at offset 0. If the Mac already holds a partial for that id, a chunk at offset 0 restarts the partial instead of being refused.
- Camera, screen, and photos answers use `error` with `code` and `feature` (`camera`, `mirror`, or `photos`) and a plain `body`:
  - `feature_off`: the switch for that feature is off on the phone. The phone also shows a notification that opens Settings.
  - `ask_wait`: the phone is showing its Allow screen. The Mac says "Tap Allow on your phone" until a frame or an answer arrives.
  - `denied`: you tapped Don't allow, or closed Android's screen-share dialog.
  Older Macs only show `body`. Older phones send no `feature`; the Mac then reads the old sentence.
- `cam_state` with `on` = `1` means the phone turned its camera on from its own screen. A `mirror_on` the Mac did not ask for means the phone started screen share itself. The Mac shows both and posts a notification.
- `folder_root` is a phone-only command from the phone screen to its own folder code. It is never sent to the Mac.

## Types in 0.12.0

| type | payload | Who sends it |
|---|---|---|
| sms_list | `body` encoded texts, `sims` | Phone |
| sms_new | `id`, `address`, `body`, `sim`, `incoming`, `at` | Phone, when a text arrives |
| sms_send | `address`, `body`, `sim` | Mac |
| sms_ask | empty | Mac |
| folder_index | `body` one file per line, `paused`, optional `root` (short id of the sender's folder) | Either side. A changed `root` means another folder: the receiver starts with no agreed versions for it |
| folder_want | `path` inside the shared folder | Either side |
| folder_part | `path`, `offset`, `size`, `mtime`, `sha`, `data` base64 | Either side |
| folder_delete | `path`, `sha` | Either side, only if that copy is unchanged |
| folder_pause | `on` | Either side |
| input | `on` | Either side |
| pointer | `kind`, `x`, `y`, `text` | Phone |
| wifi | `ssid` | Phone |

A shared path cannot start with a slash, contain `..`, or leave the folder. Each side remembers the last version both sides agreed on for every file (its sha256), per pair of folders. An incoming file replaces a local file only when the local file is still that agreed version. If both copies changed, both are kept on both devices: the copy with the lower sha256 keeps the name, the other is saved as `name (BridgeLink conflict).ext`, then `name (conflict 1).ext` up to `(conflict 99)`. A copy that already holds the same bytes is not saved again. A file deleted on one side after both agreed is not downloaded back; that side sends `folder_delete` again. Deletes are sent only after a complete scan: a folder that cannot be read, or that suddenly has no files, sends no deletes. The index is sorted by path and capped at 200 files; files past the cap are never deleted and the user sees a note. Names the other side would change (tab, colon, direction marks, over 120 characters) are left out. Shared files up to 32 MB use `folder_part`; bigger files up to 4 GB use the normal file send with `dest` `folder`; files over 4 GB are skipped with a note. The Mac pushes within 60 seconds of the first change even while files keep changing. Pointer kinds are `move`, `tap`, `right`, `scroll`, `drag`, `key`, `slide`, and `laser`. The Mac ignores them until Accessibility is on.

## Types in 0.13.0

| type | payload | Who sends it |
|---|---|---|
| mirror_start | `quality` low, medium, or high | Mac |
| mirror_stop | empty, or `body` from the phone saying why | Either side. Closing the Mac window sends this. The phone sends it when sharing stops on the phone or the encoder fails; phone control stops at the same moment |
| control | `kind`, `x`, `y`, `x2`, `y2`, `text` | Mac. Kinds are tap, drag, scroll, text, back, home, recents |
| cam_start | `facing`, `zoom`, `flash`, `mic` | Mac |
| cam_stop | empty, or `body` from the phone saying why | Either side. The phone sends it when the camera is lost or refused |

Old message names from the removed remote path are ignored. They are not sent. The old rule messages are ignored and never sent.

Picture and camera bytes use binary frames (type 2), not JSON. A binary payload is a 4 byte stream, 1 flag byte, 2 byte part, 2 byte part count, then bytes. Stream 1 is H.264. Flag 1 is a key frame. Flag 2 is a parameter set. Stream 2 is a JPEG. Stream 3 is 16-bit mic audio.

## Types in phase 2

| type | payload | Who sends it |
|---|---|---|
| call | `label`, `key`, `state` ringing or ended | Phone, when call alerts are on |
| call_decline | `key` | Mac, when you press Decline |
| photo_list | `offset` | Mac |
| photo_page | `offset`, `count`, `ids`, `more` | Phone |
| photo_thumb | `id`, `name`, `data` base64 JPEG | Phone |
| photo_get | `id` | Mac. The full photo then uses file_begin |
| signal | `bars` 0 to 4 | Phone, only when the bars change |

A photo id is digits only. The phone answers photo_list only while phone photos are on. Text from a photo uses a normal clipboard message, not a new type.

## Pairing

The Mac shows a QR code and a 6-digit PIN. The link inside the QR is:

```text
bridgelink://pair?v=1&host=192.168.1.20&port=8787&fp=<sha256>&pin=123456
```

The PIN comes from a secure random generator. It expires in 2 minutes, works once, and locks for 60 seconds after 5 wrong guesses. Comparison is constant-time.

The phone can paste that link, which stores the host, port, and certificate fingerprint before connecting. It can also find the Mac by browsing `_bridgelink._tcp` and type the PIN. There is no in-app camera scanner in 0.3.0. A normal camera app can read the QR, then the link is pasted into the phone.

A correct PIN returns a long `token`. The phone stores that token in encrypted preferences (Android Keystore) and stores the Mac certificate fingerprint. Later connections send the token and must present the same certificate. A changed certificate is rejected with the message "This Mac key changed". Forget the Mac, then pair again, to trust a new key.

The Mac does not drop an already paired phone when a new connection fails the PIN.

Pairing mode (1.3.3). Pairing is closed by default. The Mac opens it only when the user presses "Pair new phone", and closes it after 2 minutes, after one phone pairs, or on Cancel. The QR code and PIN exist only while it is open.

The Mac picks a route for each `hello`, in this order:

1. The token matches a saved phone: connect. This works whether pairing is open or closed.
2. Pairing is closed: drop the connection with no reply. A wrong token still counts as a failure.
3. A token that does not match: error `bad_token`.
4. A match-code `commit` while another match-code pairing is running: error `pair_busy`.
5. A match-code `commit`: start the match code.
6. Otherwise a PIN `proof`.

Waiting connections (not yet past hello) are kept by connection id. At most 4 in total and 2 per address. Each is dropped after 10 seconds without a hello. 3 failures from one address block it for 60 seconds; the Mac shows one notification when a block starts. Log lines show the address, never the token.

Forgotten phones (1.3.4). The Mac keeps the token hashes (never the tokens) of phones it forgot, at most 50. A `hello` with such a token gets error `bad_token` even while pairing is closed, so the phone deletes its token and stops retrying. The Mac sends `forget` to a phone on the link and closes the link only after that message is out.

"Codes match" confirms only the connection that showed the match code, and only the exact code on screen. A new code clears it. A new phone is saved only after it connects.

The Mac keeps the TLS identity in the login keychain so the fingerprint does not change on restart.

## Transport

The Mac listens on TCP port 8787 with TLS. The phone is the client. It pins the Mac certificate's SHA-256 fingerprint after the first successful pair.

This is not mutual TLS. The phone does not present its own certificate in 0.3.0.
