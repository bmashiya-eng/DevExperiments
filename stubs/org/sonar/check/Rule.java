package org.sonar.check;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
public @interface Rule {
  String key() default "";
  String name() default "";
  String description() default "";
  Priority priority() default Priority.MAJOR;
  String[] tags() default {};
}
