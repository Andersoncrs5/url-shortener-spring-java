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

    int timeout() default TransactionDefinition.TIMEOUT_DEFAULT;

    Propagation propagation() default Propagation.REQUIRED;

    /** false grava mesmo quando o Result é de falha. Exceções continuam desfazendo tudo. */
    boolean rollbackOnFailure() default true;

    Isolation isolation() default Isolation.DEFAULT;

}