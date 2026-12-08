**Message 1**
```
# 🗺️ Nightshade Client Roadmap: 1.52 → 2.0

## ✅ 1.51 · The Big One (out now)
- Search every module and setting, a What's New screen, and a free cosmetic every week

## 1.52 · Cleaner Chat
- **Hide the noise:** turn off join/leave, death and advancement messages, one type at a time
- **Word filter:** hide or *** out words you don't want to see
- **Mentions tab:** your last 50 mentions in one place, so you never miss one in a busy lobby
- Sound when someone messages you privately

## 1.53 · Settings That Follow You
- **Cloud backup:** your modules, HUD layout and profiles are saved to your Nightshade account
- New PC or reinstall? Sign in and everything comes back in one click
- Share a profile as a short link instead of a long code

## 1.54 · Play With Friends
- See **which server** each friend is on
- **Join** their server in one click from the Friends list
- **Invite** friends to your server or LAN world
```

**Message 2**
```
## 1.55 · Wing Remodels
- Origami, Prism and Sakura wings rebuilt from scratch with brand-new models and animations
- If you own them, you keep them
- Bigger, clearer previews in the Shop

## 1.56 · Smooth on Every PC
- **Lag spike finder:** after a big stutter, see what caused it (loading chunks, too many mobs, memory)
- **Frame time graph** HUD, to see stutters that the FPS counter hides
- **Memory check:** warns if Minecraft has too little or far too much memory, and how to fix it
- Suggests the Low-end preset if your FPS stays low for a while (it never changes anything without asking)

## 1.57 · Launcher Link
- **Update Nightshade from inside the game** when you use the Nightshade Launcher
- Your points and cosmetics show in the launcher
- Friend invites open the right instance in the launcher automatically

## 2.0 · Nightshade 2 🎉
- **New settings menu:** bigger, clearer and quicker to find things
- **Accessibility:** text size, colour-blind friendly colours and a reduce motion option
- A short tour for new players
- 🔧 Every module checked and polished

**Plus every update:** fixes for the bugs you report, and support for new Minecraft versions as they come out.
```

---

## Notes for us (not for Discord)

Why each release is here, what it needs, and what it depends on.

- **1.52 Cleaner Chat**
  - This is the rest of the chat checklist from Muse thread 004. Stack Repeats, mention highlight, mention sound, extra words and chat history already exist in Chat Tools, so they are not listed again.
  - Client only; no server work.
  - Build it on the existing ChatTabs code: the Mentions tab is a new tab fed by the mention check ChatTools already does.
  - Join/leave and death detection needs the translation keys (`multiplayer.player.joined`, `death.*`, `chat.type.advancement.*`), not text matching, so it works in every language.

- **1.53 Settings That Follow You**
  - Needs the cosmetics server:
    - a `settings` table holding one JSON blob per player, about 100 KB at most
    - `GET` and `PUT /v1/me/settings`
  - Needs a deploy.
  - The client can reuse ProfileManager.snapshot()/apply().
  - Keybinds already stay put on profile switch (1.51), so a restored backup should ask before overwriting keys.

- **1.54 Play With Friends**
  - Needs the cosmetics server: presence (server address, shown only to mutual friends, opt-out in settings), and an invite endpoint.
  - Needs a deploy.
  - Privacy: hide the server address when Nick Hider or Streamer mode is on.

- **1.55 Wing Remodels**
  - This is Cory's direction from 2026-12-08: no new wing models; remodel the weak ones.
  - Needs Muse/artist models for Origami, Prism and Sakura. (Crystal and Circuit were removed on 2026-12-08 at Cory's request.)
  - Keep the item ids so owners keep them.
  - Don't use models ripped from other clients or mods.

- **1.56 Smooth on Every PC**
  - Follows on from 1.50. FrameTimeTracker and PerformancePack already record frame times.
  - The spike finder needs a ring buffer that samples:
    - chunk builds per frame
    - entity count
    - GC pauses, from the GarbageCollectorMXBean
  - The suggestion reuses SmartPreset.recommend(), and must never auto-apply (Muse brief 005).

- **1.57 Launcher Link**
  - Depends on NightshadeLauncher. It needs a small local handshake: the launcher writes a file the client reads, so there is no open port.
  - In-game update means downloading the jar the launcher already verifies; the client never replaces its own jar while running.

- **2.0 Nightshade 2**
  - The settings redesign builds on the 1.51 search, SettingsPanel and ModuleCard.
  - Accessibility options go in Theme. Reduce motion turns off menu parallax, card animations and screen transitions.
  - "Every module checked" means a test pass over all 111 modules on all supported versions before release.

- **Every release:** keep supporting new Minecraft versions as they come out. Each one is a new folder copied from the latest, plus the javap-guided bump.
