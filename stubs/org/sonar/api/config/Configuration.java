package org.sonar.api.config;
/** Minimal stand-in for Sonar's Configuration; a dynamic proxy answers every call with an empty value. */
public interface Configuration {
  java.util.Optional<String> get(String key);
  boolean hasKey(String key);
  String[] getStringArray(String key);
}
