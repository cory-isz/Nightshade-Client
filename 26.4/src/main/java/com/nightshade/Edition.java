package com.nightshade;

import java.io.InputStream;
import java.util.Properties;

public final class Edition {
   private static final Properties PROPS = new Properties();

   private Edition() {
   }

   public static String name() {
      return PROPS.getProperty("edition", "noauto");
   }

   public static String microsoftClientId() {
      return PROPS.getProperty("microsoftClientId", "").trim();
   }

   public static boolean microsoftSignIn() {
      return !microsoftClientId().isEmpty();
   }

   static {
      try (InputStream in = Edition.class.getResourceAsStream("/assets/nightshade/edition.properties")) {
         if (in != null) {
            PROPS.load(in);
         }
      } catch (Exception var5) {
      }
   }
}
