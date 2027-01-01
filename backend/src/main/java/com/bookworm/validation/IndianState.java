package com.bookworm.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The value must be one of the 36 Indian states and union territories in {@link IndianStateValidator#STATES}. */
@Documented
@Constraint(validatedBy = IndianStateValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface IndianState {

    String message() default "state must be one of the listed Indian states or union territories";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
