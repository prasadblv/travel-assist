package com.travelassistant;

import java.util.Properties;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 * Test credentials. The values live in {@code src/test/resources/application-test.yml}, never in
 * test source (review R-05; unit-test-instructions.md, Test data). Unit and integration tests read
 * them through this helper so each value has one home.
 */
public final class TestSecrets {

  private static final Properties PROPERTIES = load();

  private TestSecrets() {}

  /**
   * Returns a test property by its dotted name.
   *
   * @param key the dotted property name, for example {@code app.fixtures.traveller-password}
   * @return the value
   * @throws IllegalStateException when the property is not defined in application-test.yml
   */
  public static String get(String key) {
    String value = PROPERTIES.getProperty(key);
    if (value == null) {
      throw new IllegalStateException("Test property is not defined: " + key);
    }
    return value;
  }

  private static Properties load() {
    YamlPropertiesFactoryBean factory = new YamlPropertiesFactoryBean();
    factory.setResources(new ClassPathResource("application-test.yml"));
    Properties loaded = factory.getObject();
    if (loaded == null) {
      throw new IllegalStateException("application-test.yml could not be read.");
    }
    return loaded;
  }
}
