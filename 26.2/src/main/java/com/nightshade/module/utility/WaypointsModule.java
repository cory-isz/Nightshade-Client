package com.nightshade.module.utility;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.menu.WaypointsScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.waypoint.Waypoint;

public final class WaypointsModule extends Module {
   private final ModeSetting action = this.add(new ModeSetting("Key Action", "What the keybind does", "Add Here", "Add Here", "Open List"));

   public WaypointsModule() {
      super("Waypoint Manager", "Add waypoints and manage the waypoint list", ModuleCategory.UTILITY);
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      if (!this.action.is("Open List") && mc.gui.screen() == null) {
         Waypoint waypoint = NightshadeClient.client().waypoints().addHere(null);
         if (waypoint != null) {
            NightshadeClient.client()
               .notifications()
               .success("Waypoints", "Added " + waypoint.name() + " at " + waypoint.x() + ", " + waypoint.y() + ", " + waypoint.z());
         } else {
            NightshadeClient.client().notifications().warn("Waypoints", "Join a world to add waypoints");
         }
      } else {
         mc.gui.setScreen(new WaypointsScreen(mc.gui.screen()));
      }
   }
}
