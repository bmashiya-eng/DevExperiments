package org.sonar.api.utils.log;
public final class Loggers {
  private Loggers() {}
  public static Logger get(Class<?> cls) {
    return new Logger() {
      public void debug(String m) {}
      public void info(String m) {}
      public void warn(String m) { System.err.println("WARN  " + m); }
      public void error(String m) { System.err.println("ERROR " + m); }
      public void error(String m, Throwable t) { System.err.println("ERROR " + m + ": " + t); }
    };
  }
}
