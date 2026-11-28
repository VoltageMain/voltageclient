package org.jetbrains.annotations;

import java.lang.annotation.*;

/** Minimal stand-in for the org.jetbrains:annotations artifact. */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.ANNOTATION_TYPE, ElementType.RECORD_COMPONENT})
public @interface Nullable {
}
