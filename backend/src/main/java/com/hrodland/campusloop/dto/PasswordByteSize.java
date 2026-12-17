package com.hrodland.campusloop.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordByteSizeValidator.class)
public @interface PasswordByteSize {
    String message() default "must be 72 UTF-8 bytes or fewer";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
