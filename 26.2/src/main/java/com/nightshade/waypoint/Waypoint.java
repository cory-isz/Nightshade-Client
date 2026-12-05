package com.nightshade.waypoint;

public final class Waypoint {
   private final String name;
   private final int x;
   private final int y;
   private final int z;
   private final String dimension;
   private final int color;
   private boolean visible = true;

   public Waypoint(String name, int x, int y, int z, String dimension, int color) {
      this.name = name;
      this.x = x;
      this.y = y;
      this.z = z;
      this.dimension = dimension;
      this.color = color;
   }

   public String name() {
      return this.name;
   }

   public int x() {
      return this.x;
   }

   public int y() {
      return this.y;
   }

   public int z() {
      return this.z;
   }

   public String dimension() {
      return this.dimension;
   }

   public int color() {
      return this.color;
   }

   public boolean visible() {
      return this.visible;
   }

   public void setVisible(boolean visible) {
      this.visible = visible;
   }
}
