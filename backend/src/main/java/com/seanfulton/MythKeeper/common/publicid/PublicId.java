package com.seanfulton.MythKeeper.common.publicid;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@code Long} path variable, request parameter or request body field that clients send as
 * a public id. It arrives as the database id of that entity, or as {@link PublicIdResolver#UNKNOWN}
 * when there is none, so the service answers as for any missing item (and checks access first).
 */
@Target({ElementType.PARAMETER, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicId {

    Class<? extends PublicEntity> value();
}
