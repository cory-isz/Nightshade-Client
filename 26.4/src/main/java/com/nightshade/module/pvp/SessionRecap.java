package com.nightshade.module.pvp;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.AttackEntityEvent;
import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.HurtByEvent;
import com.nightshade.event.events.MouseButtonEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.menu.SessionRecapScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ActionSetting;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.Screens;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class SessionRecap extends Module {
   private static final long FIGHT_GAP_MS = 6000L;
   private static final int MAX_FIGHTS = 20;
   private final BooleanSetting afterFights = this.add(new BooleanSetting("After Fights", "Show a short summary when a fight ends", true));
   private final BooleanSetting whenLeaving = this.add(
      new BooleanSetting("When Leaving", "Open the recap when you leave a server or world (if you fought)", true)
   );
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only count fights against players", true));
   private final ActionSetting open = this.add(new ActionSetting("Recap", "Open your session recap now", "Open", this::openNow));
   private long sessionStart = System.currentTimeMillis();
   private String sessionKey;
   private String sessionName = "";
   private int kills;
   private int deaths;
   private int landed;
   private int taken;
   private int swings;
   private int crits;
   private int bestCombo;
   private final List<SessionRecap.Fight> fights = new ArrayList<>();
   private SessionRecap.Fight current;
   private long lastCombat;
   private int combo;
   private boolean wasDead;
   private long lastSwing;
   private final Deque<Long> recentSwings = new ArrayDeque<>();
   private final Map<LivingEntity, Integer> recentHits = new IdentityHashMap<>();
   private boolean pendingOpen;
   private int pendingCrits;

   public SessionRecap() {
      super("Session Recap", "Kills, deaths, accuracy, crits and your recent fights, after a fight and when you leave", ModuleCategory.PVP);
      this.listen(MouseButtonEvent.class, e -> {
         if (e.button() == 0 && e.action() == 1 && Screens.current() == null && mc.player != null) {
            this.swing();
         }
      });
      this.listen(AttackEntityEvent.class, e -> {
         if (System.currentTimeMillis() - this.lastSwing > 100L) {
            this.swing();
         }

         boolean counts = e.target() instanceof LivingEntity && (!this.playersOnly.get() || e.target() instanceof Player);
         if (counts && this.critNow()) {
            if (this.current != null) {
               this.current.crits++;
               this.crits++;
            } else {
               this.pendingCrits++;
            }
         }
      });
      this.listen(HitLandedEvent.class, e -> {
         LivingEntity target = e.target();
         if (!this.playersOnly.get() || target instanceof Player) {
            SessionRecap.Fight f = this.fight();
            f.landed++;
            this.landed++;
            f.hitsOn.merge(target.getName().getString(), 1, Integer::sum);
            this.recentHits.put(target, 60);
            this.combo++;
            f.bestCombo = Math.max(f.bestCombo, this.combo);
            this.bestCombo = Math.max(this.bestCombo, this.combo);
         }
      });
      this.listen(HurtByEvent.class, e -> {
         Entity attacker = e.attacker();
         if (attacker instanceof LivingEntity && (!this.playersOnly.get() || attacker instanceof Player)) {
            SessionRecap.Fight f = this.fight();
            f.taken++;
            this.taken++;
            f.hitsOn.merge(attacker.getName().getString(), 1, Integer::sum);
            this.combo = 0;
         }
      });
      this.listen(TickEvent.Post.class, e -> this.tick());
      this.listen(
         WorldChangeEvent.class,
         e -> {
            if (e.world() == null) {
               this.onLeave();
            } else {
               this.pendingOpen = false;
               String key = mc.getCurrentServer() != null
                  ? "server:" + mc.getCurrentServer().ip
                  : (mc.getSingleplayerServer() != null ? "world:" + mc.getSingleplayerServer().getWorldData().getLevelName() : "");
               if (!key.equals(this.sessionKey)) {
                  this.sessionKey = key;
                  this.sessionName = mc.getCurrentServer() != null
                     ? mc.getCurrentServer().name
                     : (mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : "");
                  this.reset();
               }
            }
         }
      );
   }

   private void onLeave() {
      this.endFight(SessionRecap.Result.ENDED, false);
      if (this.whenLeaving.get() && !this.fights.isEmpty()) {
         this.pendingOpen = true;
      }
   }

   private void swing() {
      long now = System.currentTimeMillis();
      this.lastSwing = now;
      this.swings++;
      if (this.current != null) {
         this.current.swings++;
      } else {
         this.recentSwings.addLast(now);

         while (this.recentSwings.size() > 40) {
            this.recentSwings.removeFirst();
         }
      }
   }

   private boolean critNow() {
      Player p = mc.player;
      return p != null
         && p.fallDistance > 0.0
         && !p.onGround()
         && !p.onClimbable()
         && !p.isInWater()
         && !p.isPassenger()
         && !p.isSprinting()
         && !p.hasEffect(MobEffects.BLINDNESS)
         && p.getAttackStrengthScale(0.5F) > 0.9F;
   }

   private SessionRecap.Fight fight() {
      long now = System.currentTimeMillis();
      this.lastCombat = now;
      if (this.current == null) {
         this.current = new SessionRecap.Fight();
         this.current.start = now;

         while (!this.recentSwings.isEmpty() && now - this.recentSwings.peekFirst() > 1500L) {
            this.recentSwings.removeFirst();
         }

         this.current.swings = this.recentSwings.size();
         this.recentSwings.clear();
         this.current.crits = this.pendingCrits;
         this.crits = this.crits + this.pendingCrits;
         this.combo = 0;
      }

      this.pendingCrits = 0;
      return this.current;
   }

   private void tick() {
      if (this.pendingOpen && mc.level == null) {
         Screen s = Screens.current();
         if (s instanceof TitleScreen || s instanceof NsMenuScreen || s instanceof JoinMultiplayerScreen || s instanceof SelectWorldScreen) {
            this.pendingOpen = false;
            if (!(s instanceof SessionRecapScreen)) {
               Screens.open(new SessionRecapScreen(s, this));
            }
         }
      } else if (mc.player != null) {
         this.recentHits.entrySet().removeIf(en -> {
            LivingEntity entity = en.getKey();
            if (entity.isDeadOrDying()) {
               this.kills++;
               if (this.current != null) {
                  this.current.opponent = entity.getName().getString();
                  this.endFight(SessionRecap.Result.WON, true);
               }

               return true;
            } else {
               int left = en.getValue() - 1;
               if (left > 0 && !entity.isRemoved()) {
                  en.setValue(left);
                  return false;
               } else {
                  return true;
               }
            }
         });
         boolean dead = mc.player.isDeadOrDying();
         if (dead && !this.wasDead) {
            this.deaths++;
            this.endFight(SessionRecap.Result.LOST, true);
         }

         this.wasDead = dead;
         if (this.current != null && System.currentTimeMillis() - this.lastCombat > 6000L) {
            this.endFight(SessionRecap.Result.ENDED, true);
         }

         if (this.current == null && System.currentTimeMillis() - this.lastSwing > 1500L) {
            this.pendingCrits = 0;
         }
      }
   }

   private void endFight(SessionRecap.Result result, boolean announce) {
      SessionRecap.Fight f = this.current;
      if (f != null) {
         this.current = null;
         this.combo = 0;
         f.end = Math.max(this.lastCombat, f.start);
         if (result != SessionRecap.Result.WON || "?".equals(f.opponent)) {
            f.opponent = f.hitsOn.entrySet().stream().max(Entry.comparingByValue()).map(Entry::getKey).orElse(f.opponent);
         }

         f.result = result;
         this.fights.add(0, f);

         while (this.fights.size() > 20) {
            this.fights.remove(this.fights.size() - 1);
         }

         if (announce && this.afterFights.get()) {
            String head = switch (result) {
               case WON -> "Fight won";
               case LOST -> "Fight lost";
               case ENDED -> "Fight over";
            };
            String msg = "vs " + f.opponent + " - " + f.landed + " hits, " + f.crits + " crits, " + f.accuracy() + "% accuracy";
            if (result == SessionRecap.Result.WON) {
               NightshadeClient.client().notifications().success(head, msg);
            } else {
               NightshadeClient.client().notifications().info(head, msg);
            }
         }
      }
   }

   private void openNow() {
      Screens.open(new SessionRecapScreen(Screens.current(), this));
   }

   public void reset() {
      this.sessionStart = System.currentTimeMillis();
      this.kills = this.deaths = this.landed = this.taken = this.swings = this.crits = this.bestCombo = this.combo = this.pendingCrits = 0;
      this.fights.clear();
      this.current = null;
      this.recentHits.clear();
      this.recentSwings.clear();
   }

   public int kills() {
      return this.kills;
   }

   public int deaths() {
      return this.deaths;
   }

   public int landed() {
      return this.landed;
   }

   public int taken() {
      return this.taken;
   }

   public int swings() {
      return this.swings;
   }

   public int crits() {
      return this.crits;
   }

   public int bestCombo() {
      return this.bestCombo;
   }

   public String sessionName() {
      return this.sessionName;
   }

   public long sessionMillis() {
      return System.currentTimeMillis() - this.sessionStart;
   }

   public int accuracy() {
      return this.swings == 0 ? 0 : Math.min(100, Math.round(this.landed * 100.0F / this.swings));
   }

   public String kd() {
      return String.format(Locale.ROOT, "%.2f", this.deaths == 0 ? this.kills : (double)this.kills / this.deaths);
   }

   public int fightsWon() {
      int n = 0;

      for (SessionRecap.Fight f : this.fights) {
         if (f.result == SessionRecap.Result.WON) {
            n++;
         }
      }

      return n;
   }

   public List<SessionRecap.Fight> fights() {
      return Collections.unmodifiableList(this.fights);
   }

   public void endFightForTest() {
      this.endFight(SessionRecap.Result.ENDED, true);
   }

   public SessionRecap.Fight currentForTest() {
      return this.current;
   }

   public boolean pendingOpenForTest() {
      return this.pendingOpen;
   }

   public void leaveForTest() {
      this.onLeave();
   }

   public void cancelPendingForTest() {
      this.pendingOpen = false;
   }

   public void addFightForTest(String opponent, SessionRecap.Result result, int landed, int taken, int swings, int crits, int combo, int seconds) {
      SessionRecap.Fight f = new SessionRecap.Fight();
      f.opponent = opponent;
      f.result = result;
      f.landed = landed;
      f.taken = taken;
      f.swings = swings;
      f.crits = crits;
      f.bestCombo = combo;
      f.end = System.currentTimeMillis();
      f.start = f.end - seconds * 1000L;
      this.fights.add(0, f);
      this.landed += landed;
      this.taken += taken;
      this.swings += swings;
      this.crits += crits;
      this.bestCombo = Math.max(this.bestCombo, combo);
      if (result == SessionRecap.Result.WON) {
         this.kills++;
      } else if (result == SessionRecap.Result.LOST) {
         this.deaths++;
      }
   }

   public static final class Fight {
      public String opponent = "?";
      public SessionRecap.Result result = SessionRecap.Result.ENDED;
      public int landed;
      public int taken;
      public int swings;
      public int crits;
      public int bestCombo;
      public long start;
      public long end;
      private final Map<String, Integer> hitsOn = new HashMap<>();

      public int accuracy() {
         return this.swings == 0 ? 0 : Math.min(100, Math.round(this.landed * 100.0F / this.swings));
      }

      public long seconds() {
         return Math.max(1L, (this.end - this.start) / 1000L);
      }
   }

   public static enum Result {
      WON,
      LOST,
      ENDED;
   }
}
