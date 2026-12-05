package com.nightshade.mixin.accessor;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({Minecraft.class})
public interface MinecraftClientSessionAccessor {
   @Mutable
   @Accessor("field_1726")
   void nightshade$setSession(User var1);

   @Mutable
   @Accessor("field_26902")
   void nightshade$setUserApiService(UserApiService var1);

   @Mutable
   @Accessor("field_39068")
   void nightshade$setProfileKeys(ProfileKeyPairManager var1);

   @Mutable
   @Accessor("field_45899")
   void nightshade$setGameProfileFuture(CompletableFuture<ProfileResult> var1);

   @Mutable
   @Accessor("field_47680")
   void nightshade$setUserPropertiesFuture(CompletableFuture<UserProperties> var1);
}
