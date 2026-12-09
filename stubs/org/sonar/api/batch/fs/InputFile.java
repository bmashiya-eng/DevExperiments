package org.sonar.api.batch.fs;
/** Minimal stand-in for Sonar's InputFile: only the methods the ESQL plugin calls. */
public interface InputFile {
  String filename();
  String relativePath();
  java.net.URI uri();
  String contents() throws java.io.IOException;
}
