package com.nightshade.event;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

public final class EventManager {
   private final Map<Class<?>, CopyOnWriteArrayList<EventManager.Subscription<?>>> listeners = new ConcurrentHashMap<>();
   private final BiConsumer<Object, Throwable> errorHandler;

   public EventManager(BiConsumer<Object, Throwable> errorHandler) {
      this.errorHandler = errorHandler;
   }

   public <E> EventManager.Subscription<E> subscribe(Class<E> type, Listener<E> listener, Object owner) {
      EventManager.Subscription<E> subscription = new EventManager.Subscription<>(type, listener, owner);
      this.listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add(subscription);
      return subscription;
   }

   public void unsubscribe(EventManager.Subscription<?> subscription) {
      List<EventManager.Subscription<?>> list = this.listeners.get(subscription.type());
      if (list != null) {
         list.remove(subscription);
      }
   }

   public int subscriptionCount(Object owner) {
      int count = 0;

      for (List<EventManager.Subscription<?>> list : this.listeners.values()) {
         for (EventManager.Subscription<?> subscription : list) {
            if (subscription.owner() == owner) {
               count++;
            }
         }
      }

      return count;
   }

   public boolean hasListeners(Class<?> type) {
      List<EventManager.Subscription<?>> list = this.listeners.get(type);
      return list != null && !list.isEmpty();
   }

   public <E> E post(E event) {
      List<EventManager.Subscription<?>> list = this.listeners.get(event.getClass());
      if (list != null && !list.isEmpty()) {
         for (EventManager.Subscription<?> raw : list) {
            EventManager.Subscription<E> subscription = (EventManager.Subscription<E>)raw;

            try {
               subscription.listener().handle(event);
            } catch (Throwable var7) {
               this.errorHandler.accept(raw.owner(), var7);
            }
         }

         return event;
      } else {
         return event;
      }
   }

   public record Subscription<E>(Class<E> type, Listener<E> listener, Object owner) {
   }
}
