package org.sonar.api.utils.log;
public interface Logger {
  void debug(String msg);
  void info(String msg);
  void warn(String msg);
  void error(String msg);
  void error(String msg, Throwable t);
}
