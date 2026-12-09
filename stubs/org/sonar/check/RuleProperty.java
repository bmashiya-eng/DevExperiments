package org.sonar.check;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.FIELD)
public @interface RuleProperty {
  String key() default "";
  String description() default "";
  String defaultValue() default "";
  String type() default "";
  boolean global() default true;
}
