package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class Catalog {
   private static volatile List<Catalog.Item> remoteItems = List.of();
   private static final List<Catalog.Item> ITEMS = new ArrayList<>();

   public static Catalog.Item remoteItem(String id, String name, Catalog.Category category, Catalog.Tier tier, int price, String description) {
      Catalog.Item i = new Catalog.Item(id, name, category, tier, price, description, null);
      i.remote = true;
      return i;
   }

   static void setRemote(List<Catalog.Item> items) {
      remoteItems = List.copyOf(items);
   }

   public static List<Catalog.Item> remote() {
      return remoteItems;
   }

   public static List<Catalog.Item> everything() {
      List<Catalog.Item> out = new ArrayList<>(ITEMS);
      out.addAll(remoteItems);
      return out;
   }

   public static List<Catalog.Item> listed(Catalog.Category c) {
      List<Catalog.Item> out = in(c);

      for (Catalog.Item i : remoteItems) {
         if (i.category == c) {
            out.add(i);
         }
      }

      return out;
   }

   private static void wing(String id, String name, Catalog.Tier tier, int price, String desc) {
      ITEMS.add(new Catalog.Item(id, name, Catalog.Category.WINGS, tier, price, desc, null));
   }

   private static void cape(String id, String name, Catalog.Tier tier, int price, String desc) {
      ITEMS.add(new Catalog.Item(id, name, Catalog.Category.CAPES, tier, price, desc, null));
   }

   private static void hat(String id, String name, Catalog.Tier tier, int price, String desc) {
      ITEMS.add(new Catalog.Item(id, name, Catalog.Category.HATS, tier, price, desc, null));
   }

   private static void aura(String id, String name, Catalog.Tier tier, int price, String desc) {
      ITEMS.add(new Catalog.Item(id, name, Catalog.Category.AURAS, tier, price, desc, null));
   }

   private static void companion(String id, String name, Catalog.Tier tier, int price, String desc) {
      ITEMS.add(new Catalog.Item(id, name, Catalog.Category.COMPANIONS, tier, price, desc, null));
   }

   private Catalog() {
   }

   public static List<Catalog.Item> all() {
      return Collections.unmodifiableList(ITEMS);
   }

   public static List<Catalog.Item> in(Catalog.Category c) {
      List<Catalog.Item> out = new ArrayList<>();

      for (Catalog.Item i : ITEMS) {
         if (i.category == c) {
            out.add(i);
         }
      }

      return out;
   }

   public static Catalog.Item byIdBuiltIn(String id) {
      for (Catalog.Item i : ITEMS) {
         if (i.id.equals(id)) {
            return i;
         }
      }

      return null;
   }

   public static Catalog.Item byId(String id) {
      if (id == null) {
         return null;
      } else {
         for (Catalog.Item i : ITEMS) {
            if (i.id.equals(id)) {
               return i;
            }
         }

         for (Catalog.Item ix : remoteItems) {
            if (ix.id.equals(id)) {
               return ix;
            }
         }

         return null;
      }
   }

   static {
      wing("moonlit", "Moonlit Wings", Catalog.Tier.COMMON, 300, "Violet feathers with glowing specks");
      wing("frost", "Frost Wings", Catalog.Tier.COMMON, 300, "Ice-blue feathers tipped with snow");
      wing("raven", "Raven Wings", Catalog.Tier.COMMON, 300, "Sleek black feathers with a blue sheen");
      wing("dusk", "Dusk Wings", Catalog.Tier.COMMON, 300, "Feathers fading from violet to sunset");
      wing("owl", "Owl Wings", Catalog.Tier.COMMON, 300, "Soft brown feathers with pale tips");
      wing("angel", "Angel Wings", Catalog.Tier.RARE, 900, "Soft white feathers with a gold edge");
      wing("phoenix", "Phoenix Wings", Catalog.Tier.RARE, 900, "Fiery feathers with glowing tips");
      wing("bee", "Bee Wings", Catalog.Tier.RARE, 900, "See-through amber wings with dark veins");
      wing("fairy", "Fairy Wings", Catalog.Tier.RARE, 900, "Long glassy wings with a glowing rim");
      wing("monarch", "Monarch Wings", Catalog.Tier.RARE, 900, "Orange butterfly wings with white spots");
      wing("morpho", "Morpho Wings", Catalog.Tier.RARE, 900, "Bright blue butterfly wings that shimmer");
      wing("luna", "Luna Wings", Catalog.Tier.RARE, 900, "Pale green moth wings with long tails");
      wing("sakura", "Sakura Wings", Catalog.Tier.RARE, 900, "Wings made of cherry blossom petals");
      wing("crystal", "Crystal Wings", Catalog.Tier.RARE, 900, "Faceted shards that catch the light");
      wing("circuit", "Circuit Wings", Catalog.Tier.RARE, 900, "Armoured plates with glowing lines");
      wing("origami", "Origami Wings", Catalog.Tier.RARE, 900, "Folded paper flaps with real creases");
      wing("biolume", "Biolume Wings", Catalog.Tier.LEGENDARY, 2500, "Dark deep-sea fins with a glowing rim and trailing tendrils");
      wing("prism", "Prism Wings", Catalog.Tier.MYTHIC, 6000, "Glass blades in every colour of the rainbow");
      wing("void", "Void Wings", Catalog.Tier.LEGENDARY, 2500, "Dark membrane wings with a violet glow");
      wing("dragon", "Dragon Wings", Catalog.Tier.LEGENDARY, 2500, "Green dragon wings with golden claws");
      wing("demon", "Demon Wings", Catalog.Tier.LEGENDARY, 2500, "Blood-red membrane wings with burning edges");
      wing("fallen", "Fallen Wings", Catalog.Tier.LEGENDARY, 2500, "Black feathers with crimson tips");
      wing("storm", "Storm Wings", Catalog.Tier.LEGENDARY, 2500, "Thundercloud membranes with crackling edges");
      wing("mech", "Mech Wings", Catalog.Tier.MYTHIC, 6000, "Five steel blades per wing hanging from armoured shoulders");
      wing("seraph", "Seraph Wings", Catalog.Tier.MYTHIC, 6000, "Two pairs of gold-tipped white wings");
      wing("starlight", "Starlight Wings", Catalog.Tier.MYTHIC, 6000, "Two pairs of night-sky feathers full of stars");
      wing("nebula", "Nebula Wings", Catalog.Tier.MYTHIC, 6000, "Butterfly wings swirling with a galaxy");
      wing("butterfly", "Butterfly Wings", Catalog.Tier.RARE, 900, "Teal butterfly wings with glowing eyespots");
      wing("archangel", "Archangel Wings", Catalog.Tier.LEGENDARY, 2500, "Huge layered wings of soft white feathers");
      wing("devil", "Devil Wings", Catalog.Tier.LEGENDARY, 2500, "Ragged crimson bat wings on black bones");
      wing("elder_dragon", "Elder Dragon Wings", Catalog.Tier.MYTHIC, 6000, "Weathered stone-grey dragon wings with clawed tips");
      cape("cape_moon", "Nightshade Cape", Catalog.Tier.FREE, 0, "The Nightshade moon, raised in 3D");
      cape("cape_stars", "Starfall Cape", Catalog.Tier.COMMON, 300, "Glowing stars on a midnight cape");
      cape("cape_dusk", "Dusk Cape", Catalog.Tier.COMMON, 300, "Violet fading into sunset orange");
      cape("cape_tattered", "Tattered Cape", Catalog.Tier.RARE, 900, "A worn cape with a ragged edge");
      cape("cape_royal", "Royal Cape", Catalog.Tier.RARE, 900, "Crimson and gold with a fur collar");
      cape("cape_checker", "Checker Cape", Catalog.Tier.COMMON, 300, "A bold checkerboard with a violet trim");
      cape("cape_aurora", "Aurora Cape", Catalog.Tier.RARE, 900, "Glowing northern lights over a dark sky");
      cape("cape_ember", "Ember Cape", Catalog.Tier.LEGENDARY, 2500, "Glowing flames licking up from the hem");
      cape("cape_galaxy", "Galaxy Cape", Catalog.Tier.LEGENDARY, 2500, "A swirling galaxy with glowing stars");
      cape("cape_sakura", "Sakura Cape", Catalog.Tier.RARE, 900, "Cherry blossoms drifting over pale pink");
      cape("cape_storm", "Storm Cape", Catalog.Tier.RARE, 900, "Dark clouds split by a glowing bolt");

      for (String c : new String[]{"Nightshade", "Aurora", "Galaxy", "Crimson", "Ocean", "Mono"}) {
         ITEMS.add(
            new Catalog.Item(
               "classic_" + c.toLowerCase(Locale.ROOT),
               c + " Classic",
               Catalog.Category.CAPES,
               Catalog.Tier.FREE,
               0,
               "A flat classic cape (also skins your elytra)",
               c
            )
         );
      }

      hat("cat_ears", "Cat Ears", Catalog.Tier.COMMON, 300, "Soft ears with pink insides");
      hat("fox_ears", "Fox Ears", Catalog.Tier.COMMON, 300, "Orange ears with pale tips");
      hat("bunny_ears", "Bunny Ears", Catalog.Tier.COMMON, 300, "One up, one flopped over");
      hat("beanie", "Beanie", Catalog.Tier.COMMON, 300, "Striped knit beanie with a pom-pom");
      hat("party_hat", "Party Hat", Catalog.Tier.COMMON, 300, "Striped cone with a glowing pom");
      hat("headphones", "Headphones", Catalog.Tier.COMMON, 300, "Over-ear headphones with lit cups");
      hat("flower_crown", "Flower Crown", Catalog.Tier.COMMON, 300, "A vine ring of little flowers");
      hat("top_hat", "Top Hat", Catalog.Tier.COMMON, 300, "Tall black hat with a red band");
      hat("cowboy", "Cowboy Hat", Catalog.Tier.COMMON, 300, "Leather hat with a curled brim");
      hat("chef", "Chef Hat", Catalog.Tier.COMMON, 300, "A tall, puffy toque");
      hat("halo", "Halo", Catalog.Tier.RARE, 900, "A glowing ring floating above you");
      hat("wizard", "Wizard Hat", Catalog.Tier.RARE, 900, "Bent pointed hat with glowing stars");
      hat("witch", "Witch Hat", Catalog.Tier.RARE, 900, "Wide brim, crooked tip, gold buckle");
      hat("devil_horns", "Devil Horns", Catalog.Tier.RARE, 900, "Glossy red horns that curl forward");
      hat("ram_horns", "Ram Horns", Catalog.Tier.RARE, 900, "Ridged horns that spiral round your ears");
      hat("antlers", "Antlers", Catalog.Tier.RARE, 900, "Branching antlers");
      hat("mushroom", "Mushroom Cap", Catalog.Tier.RARE, 900, "A spotted red toadstool cap");
      hat("santa", "Santa Hat", Catalog.Tier.RARE, 900, "Floppy red hat with a fur trim");
      hat("propeller", "Propeller Cap", Catalog.Tier.RARE, 900, "Its propeller really spins");
      hat("viking", "Viking Helmet", Catalog.Tier.RARE, 900, "Steel helmet with horns and rivets");
      hat("grad_cap", "Graduation Cap", Catalog.Tier.RARE, 900, "Square cap with a swinging gold tassel");
      hat("frog", "Frog Hat", Catalog.Tier.RARE, 900, "A cheerful frog with big eyes");
      hat("crown", "Crown", Catalog.Tier.LEGENDARY, 2500, "Gold crown with glowing gems");
      hat("planet", "Little Planet", Catalog.Tier.MYTHIC, 6000, "A ringed planet orbiting your head");
      hat("star_crown", "Crown of Stars", Catalog.Tier.MYTHIC, 6000, "A glowing circlet with stars circling it");
      hat("pirate", "Pirate Hat", Catalog.Tier.RARE, 900, "A black tricorn with a skull badge");
      hat("bow", "Ribbon Bow", Catalog.Tier.COMMON, 300, "A big pink bow on the side of your head");
      hat("headband", "Ninja Headband", Catalog.Tier.COMMON, 300, "A red band with long trailing ties");
      aura("fireflies", "Fireflies", Catalog.Tier.COMMON, 300, "Little lights blinking around you");
      aura("stardust", "Stardust", Catalog.Tier.RARE, 900, "Twinkling stars circling you");
      aura("hearts", "Hearts", Catalog.Tier.RARE, 900, "Pink hearts floating up around you");
      aura("petals", "Petals", Catalog.Tier.RARE, 900, "Pink petals drifting down around you");
      aura("frost_motes", "Frost Motes", Catalog.Tier.RARE, 900, "Slow, glowing flakes of ice");
      aura("embers", "Embers", Catalog.Tier.LEGENDARY, 2500, "Sparks rising from your feet");
      aura("rainbow", "Rainbow Spiral", Catalog.Tier.LEGENDARY, 2500, "A spiral of colours climbing round you");
      aura("void_rift", "Void Rift", Catalog.Tier.MYTHIC, 6000, "Violet sparks pulled into you from all around");
      aura("bubbles", "Bubbles", Catalog.Tier.COMMON, 300, "Soap bubbles bobbing up around you");
      aura("notes", "Music Notes", Catalog.Tier.RARE, 900, "Colourful notes bouncing round your head");
      companion("pet_wisp", "Wisp", Catalog.Tier.COMMON, 300, "A glowing orb with circling sparks");
      companion("pet_slime", "Slime", Catalog.Tier.COMMON, 300, "A happy little cube that bounces beside you");
      companion("pet_ghost", "Ghost", Catalog.Tier.RARE, 900, "A friendly ghost that floats along");
      companion("pet_bee", "Bee", Catalog.Tier.RARE, 900, "A fuzzy bee with buzzing wings");
      companion("pet_bat", "Bat", Catalog.Tier.RARE, 900, "A bat with flapping wings and glowing eyes");
      companion("pet_book", "Spell Book", Catalog.Tier.LEGENDARY, 2500, "An open book with runes circling it");
      companion("pet_crystal", "Floating Crystal", Catalog.Tier.LEGENDARY, 2500, "A spinning crystal with orbiting shards");
      companion("pet_dragon", "Baby Dragon", Catalog.Tier.MYTHIC, 6000, "A little dragon that flaps along beside you");
      // 1.49 (kept at the end: the shop rotation follows this order, and the server has the same list)
      wing("copper", "Copper Wings", Catalog.Tier.COMMON, 300, "Burnished copper feathers turning green at the tips");
      wing("spectral", "Spectral Wings", Catalog.Tier.LEGENDARY, 2500, "Pale ghostly feathers with glowing tips");
      cape("cape_tide", "Tidal Cape", Catalog.Tier.RARE, 900, "Deep blue water with glowing waves rolling down");
      cape("cape_runes", "Rune Cape", Catalog.Tier.LEGENDARY, 2500, "Dark stone carved with glowing violet runes");
      hat("beret", "Beret", Catalog.Tier.COMMON, 300, "A soft red beret worn at an angle");
      hat("jester", "Jester Hat", Catalog.Tier.RARE, 900, "Two floppy points with jingling gold bells");
   }

   public static enum Category {
      WINGS("Wings"),
      CAPES("Capes"),
      HATS("Hats"),
      AURAS("Auras"),
      COMPANIONS("Pets");

      public final String title;

      private Category(String title) {
         this.title = title;
      }
   }

   public static final class Item {
      public final String id;
      public final String name;
      public final Catalog.Category category;
      public final Catalog.Tier tier;
      public final int price;
      public final String description;
      public final String classicCape;
      public boolean remote;
      public long limitedFrom;
      public long limitedUntil;
      public String limitedTag;
      public long added;

      Item(String id, String name, Catalog.Category category, Catalog.Tier tier, int price, String description, String classicCape) {
         this.id = id;
         this.name = name;
         this.category = category;
         this.tier = tier;
         this.price = price;
         this.description = description;
         this.classicCape = classicCape;
      }

      public boolean free() {
         return this.price == 0;
      }

      public boolean limited() {
         return this.limitedUntil > 0L;
      }

      public boolean limitedOn(long now) {
         return this.limited() && now >= this.limitedFrom && now < this.limitedUntil;
      }
   }

   public static enum Tier {
      FREE("Free", -4739882),
      COMMON("Common", -6301520),
      RARE("Rare", -7420417),
      LEGENDARY("Legendary", -14249),
      MYTHIC("Mythic", -41054);

      public final String title;
      public final int color;

      private Tier(String title, int color) {
         this.title = title;
         this.color = color;
      }
   }
}
