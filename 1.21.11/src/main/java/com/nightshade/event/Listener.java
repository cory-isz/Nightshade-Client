package com.nightshade.event;

@FunctionalInterface
public interface Listener<E> {
   void handle(E var1);
}
