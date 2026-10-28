# Version 1.3 audit

The 1.3 pass reviewed every screen, the account models, session handling, storage, the skin and head caches, ban checking, and the client event hooks. Findings and the resulting fixes are listed in CHANGELOG.md; this note records behavior that is not obvious from the code.

## Locking and passwords

Locking re-encrypts every account with the current key and keeps the ciphertext as the account's pending payload, then forgets the key. Saving a locked repository writes that payload unchanged. Unlocking decrypts the pending payload back into the account. Changing or removing a password swaps the repository's encryption object; accounts encrypt lazily on the next save, so the repository must be fully unlocked first, and the manager screen forces a save right after the swap.

## Capes and previews

Skin, model, and Mojang cape metadata are cached per UUID under `.pugaltmanager/heads`. The flat preview draws the 64x64 layout that Minecraft's skin manager produces for every skin, including legacy 64x32 files. OptiFine capes are downloaded from `s.optifine.net/capes/<name>.png` and padded to a 64x32 multiple, the same way OptiFine's own cape buffer does. Missing capes are retried after ten minutes.

The OptiFine cape editor button reproduces OptiFine's in-game flow: a 128-bit random server id, `joinServer` with the account's session, then `https://optifine.net/capeChange?u=<uuid>&n=<name>&s=<serverId>`. The link is single-use on OptiFine's side; the button copies the last link again until the screen is reopened.

## Access tokens

A pasted access token is accepted on the Session tab when it looks like a JWT. The profile endpoint resolves the name and UUID; invalid or expired tokens are reported instead of added. The account screen shows the token's expiry, read from the JWT `exp` claim only as a hint. Copy token hands out the raw token; anyone holding it can play as the account until it expires, which is the intended temporary-access use.

## Not included

Third-party cosmetics (Lunar, Badlion, Essential, Feather, LabyMod) have no public, stable APIs and would require reverse-engineering each client; they were left out. A full 3D skin editor was judged out of scope for an account manager; the flat preview plus file upload, skin copying, and random skins cover the common cases.

## Verification

The Java 8 production build and the regression suite pass. New tests cover sort ordering, repository lock and password changes, Hypixel ban-duration parsing, duration formatting, and JWT expiry extraction. Live sign-in, cape editing, and OptiFine cape rendering depend on external services and are not part of the automated suite.
