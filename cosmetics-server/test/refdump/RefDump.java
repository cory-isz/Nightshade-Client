package com.nightshade.cosmetic;
import java.util.*;
// Prints the client's offline shop rotation for a range of days as JSON (cosmetics-server/test/shop_ref.json).
public final class RefDump {
   public static void main(String[] a) {
      long from = Long.parseLong(a[0]), days = Long.parseLong(a[1]), step = Long.parseLong(a[2]);
      StringBuilder sb = new StringBuilder("[");
      for (long d = from; d < from + days; d += step) {
         Shop.dayOverride = d;
         Shop.flashSlotOverride = 0;
         if (sb.length() > 1) sb.append(",\n");
         sb.append("{\"day\":").append(d).append(",\"daily\":").append(ids(Shop.daily())).append(",\"weekly\":").append(ids(Shop.weekly()))
           .append(",\"bundle\":").append(ids(Shop.bundle())).append(",\"flash\":[");
         for (int s = 0; s < 6; s++) { Shop.flashSlotOverride = s; sb.append(s > 0 ? "," : "").append('"').append(Shop.flash().id).append('"'); }
         Shop.flashSlotOverride = 0;
         sb.append("],\"prices\":{");
         boolean first = true;
         for (Catalog.Item i : Catalog.all()) { sb.append(first ? "" : ",").append('"').append(i.id).append("\":").append(Shop.price(i)); first = false; }
         sb.append("}}");
      }
      System.out.println(sb.append("]"));
   }
   static String ids(List<Catalog.Item> l) { StringBuilder s = new StringBuilder("["); for (Catalog.Item i : l) s.append(s.length() > 1 ? "," : "").append('"').append(i.id).append('"'); return s.append("]").toString(); }
}
