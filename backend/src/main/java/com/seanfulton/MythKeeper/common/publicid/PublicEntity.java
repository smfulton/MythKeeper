package com.seanfulton.MythKeeper.common.publicid;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import lombok.Getter;
import lombok.Setter;

/** An entity users can see. It is known to them by its public id, which never changes. */
@MappedSuperclass
@Getter
@Setter
public abstract class PublicEntity {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "public_id", nullable = false, updatable = false, unique = true, length = PublicIds.LENGTH)
    private String publicId;

    // Not called onCreate: the entities' own onCreate would override it.
    @PrePersist
    void assignPublicId() {
        if (publicId == null) {
            publicId = PublicIds.newId();
        }
    }
}
