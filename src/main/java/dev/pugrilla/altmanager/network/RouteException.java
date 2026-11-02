package dev.pugrilla.altmanager.network;

import java.io.IOException;

/**
 * A connection the router stopped or could not open. Vanilla shows {@code exception.toString()} on the
 * "Failed to connect" screen, so this prints only the message, without the class name.
 */
public final class RouteException extends IOException {
   public RouteException(String message) {
      super(message);
   }

   public RouteException(String message, Throwable cause) {
      super(message, cause);
   }

   @Override
   public String toString() {
      return this.getMessage();
   }
}
