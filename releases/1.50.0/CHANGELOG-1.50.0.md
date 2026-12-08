# Nightshade Client 1.50.0

For Minecraft 1.21.8, 1.21.11, 26.1, 26.2 and 26.3.

## Performance Pass
- **Faster start-up:** Nightshade now loads about a third faster when the game opens. Account sign-in tools are only set up when you actually sign in.
- **New Low-end preset:** for PCs that struggle. It sets:
  - Render distance 5 and simulation distance 5.
  - Clouds, shadows, smooth lighting, mipmaps and VSync all off.
  - The fewest particles and a shorter entity distance.
  It's suggested automatically when your FPS is under half your target. **Undo** puts every setting back.
- **Quick FPS test on first launch:** the first time you play, Nightshade quietly checks your FPS for 15 seconds and tells you which preset suits your PC. It never changes anything by itself; you choose whether to apply it in **Options > Boost FPS**.
- **Before and after:** after applying a preset, the next FPS test shows what your FPS was before, so you can see the difference.

## Fixes
- **Saving FPS reports:** Save now opens the folder the report went to, and older results no longer show "null" for the version.
- **Menu FPS Cap:**
  - Caps above 60 now work on the title screen; Minecraft was holding it at 60 regardless.
  - Chat is no longer capped, since you can still see the game behind it.
- **Friends with Entity Culling:** friends are never hidden behind walls when Cull Players is on, and their name tags are never hidden by Name Tag Culling.
- **Boost FPS screen on smaller windows:** the Smart preset row was cut off at GUI scale 3 on a 1080p screen. The mod list now gets compact rows so everything fits.
