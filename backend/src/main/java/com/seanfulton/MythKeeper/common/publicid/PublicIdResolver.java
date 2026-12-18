package com.seanfulton.MythKeeper.common.publicid;

import org.springframework.stereotype.Component;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/** Finds the database id behind a public id. It doesn't check access: the services do. */
@Component
@RequiredArgsConstructor
public class PublicIdResolver {

    /** No row has this id. */
    public static final long UNKNOWN = -1;

    private final EntityManager entityManager;

    public long resolve(Class<? extends PublicEntity> entity, String publicId) {
        if (!PublicIds.isValid(publicId)) {
            return UNKNOWN;
        }
        return entityManager
                .createQuery("select e.id from " + entity.getSimpleName() + " e where e.publicId = :publicId", Long.class)
                .setParameter("publicId", publicId)
                .getResultList() // not a stream: that needs a transaction, and there is none yet
                .stream()
                .findFirst()
                .orElse(UNKNOWN);
    }
}
