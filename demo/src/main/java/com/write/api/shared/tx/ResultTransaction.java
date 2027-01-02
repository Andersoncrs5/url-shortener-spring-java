package com.write.api.shared.tx;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ResultTransaction {

    boolean readOnly() default false;

    /**
     * When false, what was written is kept even when the result is a failure.
     */
    boolean rollbackOnFailure() default true;

    int timeout() default TransactionDefinition.TIMEOUT_DEFAULT;

    Propagation propagation() default Propagation.REQUIRED;

    Isolation isolation() default Isolation.DEFAULT;

}