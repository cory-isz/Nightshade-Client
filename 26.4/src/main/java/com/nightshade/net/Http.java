package com.nightshade.net;

import com.nightshade.util.Log;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpClient.Builder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertPathBuilderException;
import java.security.cert.CertPathValidatorException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;

public final class Http {
   private static volatile SSLContext context;
   private static volatile int trustSources;

   private Http() {
   }

   public static Builder client(Duration connectTimeout) {
      Builder builder = HttpClient.newBuilder().connectTimeout(connectTimeout);
      SSLContext ssl = sslContext();
      if (ssl != null) {
         builder.sslContext(ssl);
      }

      return builder;
   }

   public static int trustSources() {
      sslContext();
      return trustSources;
   }

   private static SSLContext sslContext() {
      SSLContext ssl = context;
      if (ssl != null) {
         return ssl;
      } else {
         synchronized (Http.class) {
            if (context == null) {
               try {
                  List<X509ExtendedTrustManager> managers = new ArrayList<>();
                  addManager(managers, null);

                  for (KeyStore store : osStores()) {
                     addManager(managers, store);
                  }

                  trustSources = managers.size();
                  SSLContext created = SSLContext.getInstance("TLS");
                  created.init(null, new TrustManager[]{new Http.CompositeTrustManager(managers)}, null);
                  context = created;
                  Log.LOGGER.info("HTTPS trust: {} certificate store(s) in use", managers.size());
               } catch (Exception var6) {
                  Log.LOGGER.warn("Could not set up OS certificate trust; using Java defaults", var6);
                  return null;
               }
            }

            return context;
         }
      }
   }

   private static void addManager(List<X509ExtendedTrustManager> out, KeyStore store) {
      try {
         TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
         factory.init(store);

         for (TrustManager manager : factory.getTrustManagers()) {
            if (manager instanceof X509ExtendedTrustManager extended && extended.getAcceptedIssuers().length > 0) {
               out.add(extended);
            }
         }
      } catch (Exception var8) {
         Log.LOGGER.debug("Skipping certificate store {}", store == null ? "default" : store.getType(), var8);
      }
   }

   private static List<KeyStore> osStores() {
      List<KeyStore> stores = new ArrayList<>();
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("win")) {
         loadNamed(stores, "Windows-ROOT");
      } else if (os.contains("mac")) {
         loadNamed(stores, "KeychainStore-ROOT");
         loadNamed(stores, "KeychainStore");
      } else {
         KeyStore pem = loadPemBundles();
         if (pem != null) {
            stores.add(pem);
         }
      }

      return stores;
   }

   private static void loadNamed(List<KeyStore> out, String type) {
      try {
         KeyStore store = KeyStore.getInstance(type);
         store.load(null, null);
         if (store.size() > 0) {
            out.add(store);
         }
      } catch (Exception var3) {
         Log.LOGGER.debug("Certificate store {} unavailable", type, var3);
      }
   }

   private static KeyStore loadPemBundles() {
      String[] bundles = new String[]{
         "/etc/ssl/certs/ca-certificates.crt",
         "/etc/pki/tls/certs/ca-bundle.crt",
         "/etc/ssl/ca-bundle.pem",
         "/etc/pki/ca-trust/extracted/pem/tls-ca-bundle.pem",
         "/etc/ssl/cert.pem"
      };

      for (String bundle : bundles) {
         Path path = Path.of(bundle);
         if (Files.isRegularFile(path)) {
            try {
               KeyStore var14;
               try (InputStream in = Files.newInputStream(path)) {
                  KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
                  store.load(null, null);
                  int i = 0;

                  for (Certificate cert : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                     store.setCertificateEntry("os-" + i++, cert);
                  }

                  if (i <= 0) {
                     continue;
                  }

                  var14 = store;
               }

               return var14;
            } catch (Exception var13) {
               Log.LOGGER.debug("Could not read {}", bundle, var13);
            }
         }
      }

      return null;
   }

   public static String describe(Throwable error) {
      Set<Throwable> seen = new LinkedHashSet<>();

      for (Throwable t = error; t != null && seen.add(t); t = t.getCause()) {
         if (t instanceof CertPathBuilderException
            || t instanceof CertPathValidatorException
            || t instanceof SSLHandshakeException && String.valueOf(t.getMessage()).contains("PKIX")) {
            return "Secure connection blocked: the certificate is not trusted. Antivirus HTTPS scanning, a company network or an outdated Java runtime is usually the cause.";
         }

         if (t instanceof UnknownHostException) {
            return "No internet connection (could not resolve " + t.getMessage() + ")";
         }

         if (t instanceof HttpTimeoutException) {
            return "The server took too long to respond. Try again.";
         }

         if (t instanceof ConnectException) {
            return "Could not connect. Check your internet connection or firewall.";
         }
      }

      String message = error.getMessage();
      return message != null && !message.isBlank() ? message : error.getClass().getSimpleName();
   }

   private static final class CompositeTrustManager extends X509ExtendedTrustManager {
      private final List<X509ExtendedTrustManager> delegates;

      CompositeTrustManager(List<X509ExtendedTrustManager> delegates) {
         this.delegates = List.copyOf(delegates);
      }

      private void any(Http.CompositeTrustManager.Check check) throws CertificateException {
         CertificateException first = null;

         for (X509ExtendedTrustManager manager : this.delegates) {
            try {
               check.run(manager);
               return;
            } catch (CertificateException var6) {
               if (first == null) {
                  first = var6;
               }
            } catch (RuntimeException var7) {
               if (first == null) {
                  first = new CertificateException(var7.getMessage(), var7);
               }
            }
         }

         throw first != null ? first : new CertificateException("No trust managers available");
      }

      @Override
      public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
         this.any(m -> m.checkServerTrusted(chain, authType, socket));
      }

      @Override
      public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
         this.any(m -> m.checkServerTrusted(chain, authType, engine));
      }

      @Override
      public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
         this.any(m -> m.checkServerTrusted(chain, authType));
      }

      @Override
      public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
         this.any(m -> m.checkClientTrusted(chain, authType, socket));
      }

      @Override
      public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
         this.any(m -> m.checkClientTrusted(chain, authType, engine));
      }

      @Override
      public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
         this.any(m -> m.checkClientTrusted(chain, authType));
      }

      @Override
      public X509Certificate[] getAcceptedIssuers() {
         List<X509Certificate> all = new ArrayList<>();

         for (X509TrustManager manager : this.delegates) {
            all.addAll(List.of(manager.getAcceptedIssuers()));
         }

         return all.toArray(new X509Certificate[0]);
      }

      private interface Check {
         void run(X509ExtendedTrustManager var1) throws CertificateException;
      }
   }
}
