package com.travelassistant.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/**
 * Verifies the HTTP/HTTPS toggle switch (CR5): HTTP is enabled by default with no certificate, and
 * setting {@code server.ssl.enabled=true} (via {@code SERVER_SSL_ENABLED}) switches the Tomcat
 * connector to HTTPS using the certificate configured under {@code server.ssl.*}.
 */
class TlsToggleConfigurationTest {

  private static final String STORE_PASSWORD = "test-store-password-12";

  @TempDir static Path tempDir;

  private static Path keyStorePath;

  @BeforeAll
  static void generateKeyStore() throws Exception {
    keyStorePath = tempDir.resolve("test-keystore.p12");
    String keytool =
        Path.of(System.getProperty("java.home"), "bin", isWindows() ? "keytool.exe" : "keytool")
            .toString();
    Process process =
        new ProcessBuilder(
                keytool,
                "-genkeypair",
                "-keystore",
                keyStorePath.toString(),
                "-storetype",
                "PKCS12",
                "-storepass",
                STORE_PASSWORD,
                "-keypass",
                STORE_PASSWORD,
                "-alias",
                "travel-tls",
                "-keyalg",
                "RSA",
                "-keysize",
                "2048",
                "-dname",
                "CN=localhost",
                "-ext",
                "SAN=dns:localhost,ip:127.0.0.1",
                "-validity",
                "2")
            .redirectErrorStream(true)
            .start();
    process.getInputStream().readAllBytes();
    assertThat(process.waitFor(30, TimeUnit.SECONDS)).as("keytool finished").isTrue();
    assertThat(process.exitValue()).as("keytool exit code").isZero();
  }

  private static boolean isWindows() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
  }

  @Test
  void applicationYamlDefinesSslCertSettingsAndHttpDefault() throws Exception {
    List<PropertySource<?>> sources =
        new YamlPropertySourceLoader()
            .load("application.yml", new ClassPathResource("application.yml"));
    MockEnvironment environment = new MockEnvironment();
    sources.forEach(source -> environment.getPropertySources().addLast(source));

    assertThat(environment.getProperty("server.ssl.enabled", Boolean.class)).isFalse();
    environment
        .getPropertySources()
        .addFirst(
            new org.springframework.core.env.MapPropertySource(
                "test-env", java.util.Map.of("SERVER_SSL_ENABLED", "true")));
    assertThat(environment.getProperty("server.ssl.enabled", Boolean.class)).isTrue();
    assertThat(environment.getProperty("server.ssl.key-store-type")).isEqualTo("PKCS12");
    assertThat(environment.containsProperty("server.ssl.key-store")).isTrue();
    assertThat(environment.containsProperty("server.ssl.key-store-password")).isTrue();
    assertThat(environment.containsProperty("server.ssl.key-alias")).isTrue();
    assertThat(environment.getProperty("server.ssl.client-auth")).isEqualTo("none");
    assertThat(environment.getProperty("server.http2.enabled", Boolean.class)).isTrue();
  }

  @Test
  void defaultConfigurationServesPlainHttpWithSslDisabled() {
    try (ConfigurableApplicationContext context = startApp("--server.port=0")) {
      ServerProperties properties = context.getBean(ServerProperties.class);
      assertThat(properties.getSsl().isEnabled()).isFalse();
      assertThat(context).isInstanceOf(WebServerApplicationContext.class);

      WebServerApplicationContext webContext = (WebServerApplicationContext) context;
      var connector =
          ((org.springframework.boot.tomcat.TomcatWebServer) webContext.getWebServer())
              .getTomcat()
              .getConnector();
      assertThat(connector.getSecure()).isFalse();

      HttpResponse<String> response =
          sendPlain("http://127.0.0.1:" + webContext.getWebServer().getPort() + "/ping");
      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(response.body()).isEqualTo("pong");
    }
  }

  @Test
  void envToggleStartsHttpsWithConfiguredCertificate() throws Exception {
    SSLContext clientSsl = trustingClientSsl();
    try (ConfigurableApplicationContext context =
        startApp(
            "--server.port=0",
            "--SERVER_SSL_ENABLED=true",
            "--SERVER_SSL_KEY_STORE=file:" + keyStorePath,
            "--SERVER_SSL_KEY_STORE_TYPE=PKCS12",
            "--SERVER_SSL_KEY_STORE_PASSWORD=" + STORE_PASSWORD,
            "--SERVER_SSL_KEY_ALIAS=travel-tls")) {
      WebServerApplicationContext webContext = (WebServerApplicationContext) context;
      var connector =
          ((org.springframework.boot.tomcat.TomcatWebServer) webContext.getWebServer())
              .getTomcat()
              .getConnector();
      assertThat(connector.getSecure()).isTrue();

      HttpClient httpsClient =
          HttpClient.newBuilder()
              .sslContext(clientSsl)
              .connectTimeout(Duration.ofSeconds(5))
              .build();
      HttpResponse<String> response =
          httpsClient.send(
              HttpRequest.newBuilder(
                      URI.create(
                          "https://localhost:" + webContext.getWebServer().getPort() + "/ping"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(response.body()).isEqualTo("pong");
    }
  }

  @Test
  void togglingSslEnabledWithoutKeystoreFailsStartup() {
    assertThatThrownBy(
            () ->
                startApp(
                    "--server.port=0",
                    "--server.ssl.enabled=true",
                    "--server.ssl.key-store=file:/nonexistent/keystore.p12",
                    "--server.ssl.key-store-password=" + STORE_PASSWORD))
        .isInstanceOf(RuntimeException.class);
  }

  private static HttpResponse<String> sendPlain(String url) {
    try {
      return HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .build()
          .send(
              HttpRequest.newBuilder(URI.create(url)).GET().build(),
              HttpResponse.BodyHandlers.ofString());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static SSLContext trustingClientSsl() throws Exception {
    KeyStore store = KeyStore.getInstance("PKCS12");
    try (FileInputStream in = new FileInputStream(keyStorePath.toFile())) {
      store.load(in, STORE_PASSWORD.toCharArray());
    }
    X509Certificate certificate = (X509Certificate) store.getCertificate("travel-tls");
    assertThat(certificate).isNotNull();
    KeyStore trustStore = KeyStore.getInstance("PKCS12");
    trustStore.load(null, STORE_PASSWORD.toCharArray());
    trustStore.setCertificateEntry("server-cert", certificate);
    TrustManagerFactory tmf =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tmf.init(trustStore);
    SSLContext sslContext = SSLContext.getInstance("TLSv1.2");
    sslContext.init(null, tmf.getTrustManagers(), new SecureRandom());
    return sslContext;
  }

  private static ConfigurableApplicationContext startApp(String... extraArgs) {
    SpringApplication app = new SpringApplication(TlsProbeApplication.class);
    app.setWebApplicationType(org.springframework.boot.WebApplicationType.SERVLET);
    app.setRegisterShutdownHook(false);
    String[] args = new String[extraArgs.length + 1];
    args[0] = "--management.endpoint.health.group.readiness.include=readinessState";
    System.arraycopy(extraArgs, 0, args, 1, extraArgs.length);
    return app.run(args);
  }

  @SpringBootConfiguration
  @EnableConfigurationProperties(ServerProperties.class)
  @EnableAutoConfiguration(
      exclude = {DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class})
  @Import(PingConfig.class)
  static class TlsProbeApplication {}

  @Configuration(proxyBeanMethods = false)
  static class PingConfig {
    @Bean
    org.springframework.security.web.SecurityFilterChain pingSecurity(
        org.springframework.security.config.annotation.web.builders.HttpSecurity http)
        throws Exception {
      http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll());
      return http.build();
    }

    @Bean
    ServletRegistrationBean<HttpServlet> pingServlet() {
      return new ServletRegistrationBean<>(
          new HttpServlet() {
            @Override
            protected void doGet(HttpServletRequest req, HttpServletResponse resp)
                throws IOException {
              resp.setStatus(200);
              resp.setContentType("text/plain");
              resp.getWriter().write("pong");
            }
          },
          "/ping");
    }
  }
}
